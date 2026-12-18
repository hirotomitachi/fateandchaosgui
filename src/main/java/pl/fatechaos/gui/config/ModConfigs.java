package pl.fatechaos.gui.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import pl.fatechaos.gui.FateChaosGui;
import pl.fatechaos.gui.config.Merchant.BuyOffer; // NOWY IMPORT
import pl.fatechaos.gui.config.Merchant.CraftRecipe; // NOWY IMPORT
import pl.fatechaos.gui.logic.Money;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Wczytuje config/fatechaosgui/settings.json oraz merchants.json.
 * Błędne wpisy są pomijane i zgłaszane w logu / odpowiedzi komendy /fc reload.
 */
public final class ModConfigs {
    private ModConfigs() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile Settings settings = new Settings();
    private static volatile Map<String, Merchant> merchants = new LinkedHashMap<>();

    public static Settings settings() { return settings; }

    public static Merchant merchant(String name) {
        return name == null ? null : merchants.get(name.toLowerCase(Locale.ROOT));
    }

    public static Collection<String> merchantNames() {
        List<String> out = new ArrayList<>();
        for (Merchant m : merchants.values()) out.add(m.key);
        return out;
    }

    // ---------------------------------------------------------------- pliki JSON (POJO)

    static class MerchantCfg {
        String displayName;
        String type = "BLACKSMITH";
        int tier = 1;
        boolean repairEnabled = true;
        List<CraftCfg> craft = new ArrayList<>();
        List<BuyCfg> buy = new ArrayList<>();
    }

    static class ItemRef {
        String item;
        int count = 1;
        String nbt;
    }

    static class IngCfg {
        String item;
        String tag;
        int count = 1;
    }

    static class CraftCfg {
        ItemRef result;
        List<IngCfg> ingredients = new ArrayList<>();
        String schematicTag;
        double price = 0;
        int minTier = 1;
        IngCfg baseWeapon; // opcjonalna broń bazowa (item lub tag)
    }

    static class BuyCfg {
        String item;
        int count = 1;
        String nbt;
        double price = 0;
        int minTier = 1;
        List<Integer> packs;
    }

    // ---------------------------------------------------------------- ładowanie

    /** @return lista problemów (pusta = wszystko OK) */
    public static synchronized List<String> load() {
        List<String> problems = new ArrayList<>();
        Path dir = FMLPaths.CONFIGDIR.get().resolve(FateChaosGui.MOD_ID);
        try { Files.createDirectories(dir); }
        catch (IOException e) { problems.add("Nie można utworzyć katalogu configu: " + e.getMessage()); return problems; }

        Path settingsPath = dir.resolve("settings.json");
        Path merchantsPath = dir.resolve("merchants.json");
        writeIfMissing(settingsPath, DefaultConfigs.SETTINGS, problems);
        writeIfMissing(merchantsPath, DefaultConfigs.MERCHANTS, problems);

        try (Reader r = Files.newBufferedReader(settingsPath, StandardCharsets.UTF_8)) {
            Settings s = GSON.fromJson(r, Settings.class);
            if (s != null) {
                if (s.defaultBuyPacks == null || s.defaultBuyPacks.isEmpty()) s.defaultBuyPacks = new ArrayList<>(List.of(1));
                if (s.repair == null) s.repair = new Settings.Repair();
                if (s.tiers == null) s.tiers = new LinkedHashMap<>();
                if (s.currencySymbol == null) s.currencySymbol = "$";
                settings = s;
            }
        } catch (IOException | JsonParseException e) {
            problems.add("settings.json: " + e.getMessage() + " (zostają poprzednie ustawienia)");
        }

        try (Reader r = Files.newBufferedReader(merchantsPath, StandardCharsets.UTF_8)) {
            Map<String, MerchantCfg> raw = GSON.fromJson(r, new TypeToken<Map<String, MerchantCfg>>() {}.getType());
            Map<String, Merchant> built = new LinkedHashMap<>();
            if (raw != null) {
                for (Map.Entry<String, MerchantCfg> en : raw.entrySet()) {
                    if (en.getValue() == null) continue;
                    Merchant m = build(en.getKey(), en.getValue(), problems);
                    built.put(m.key, m);
                }
            }
            merchants = built;
        } catch (IOException | JsonParseException e) {
            problems.add("merchants.json: " + e.getMessage() + " (zostają poprzedni kupcy)");
        }

        for (String p : problems) FateChaosGui.LOGGER.warn("[config] {}", p);
        FateChaosGui.LOGGER.info("Załadowano {} kupców.", merchants.size());
        return problems;
    }

    private static void writeIfMissing(Path path, String content, List<String> problems) {
        if (Files.exists(path)) return;
        try { Files.writeString(path, content, StandardCharsets.UTF_8); }
        catch (IOException e) { problems.add("Nie można zapisać " + path.getFileName() + ": " + e.getMessage()); }
    }

    // ---------------------------------------------------------------- budowanie kupca

    private static Merchant build(String name, MerchantCfg c, List<String> problems) {
        MerchantType type;
        try { type = MerchantType.valueOf(c.type.toUpperCase(Locale.ROOT)); }
        catch (Exception e) {
            problems.add(name + ": nieznany typ '" + c.type + "' (dozwolone: BLACKSMITH, ARMORSMITH) - użyto BLACKSMITH");
            type = MerchantType.BLACKSMITH;
        }

        int tier = Math.max(1, Math.min(3, c.tier));
        if (tier != c.tier) problems.add(name + ": stopień kupca musi być 1-3 - użyto " + tier);

        List<CraftRecipe> craft = new ArrayList<>();
        int idx = 0;
        for (CraftCfg cc : c.craft) {
            String ctx = name + ".craft[" + (idx++) + "]";
            if (cc == null || cc.result == null) { problems.add(ctx + ": brak 'result'"); continue; }

            ItemStack result = parseStack(cc.result.item, cc.result.count, cc.result.nbt, ctx, problems);
            if (result == null) continue;

            List<ItemMatcher> ings = new ArrayList<>();
            boolean ok = true;
            for (IngCfg ic : cc.ingredients) {
                ItemMatcher im = parseIngredient(ic, ctx, problems);
                if (im == null) { ok = false; break; }
                ings.add(im);
            }
            if (!ok) continue;

            String schem = cc.schematicTag == null || cc.schematicTag.isBlank() ? null : cc.schematicTag.trim();

            ItemMatcher baseWeapon = null;
            if (cc.baseWeapon != null) {
                baseWeapon = parseIngredient(cc.baseWeapon, ctx + ".baseWeapon", problems);
                if (baseWeapon == null) {
                    problems.add(ctx + ": niepoprawna 'baseWeapon' - przepis pominięty");
                    continue;
                }
            }

            craft.add(new CraftRecipe(craft.size(), result, List.copyOf(ings),
                    schem, Money.fromDouble(cc.price), clampTier(cc.minTier), baseWeapon));
        }

        List<BuyOffer> buy = new ArrayList<>();
        idx = 0;
        for (BuyCfg bc : c.buy) {
            String ctx = name + ".buy[" + (idx++) + "]";
            if (bc == null) continue;

            ItemStack unit = parseStack(bc.item, bc.count, bc.nbt, ctx, problems);
            if (unit == null) continue;

            List<Integer> src = bc.packs == null || bc.packs.isEmpty() ? settings.defaultBuyPacks : bc.packs;
            int[] packs = src.stream().filter(i -> i != null && i > 0).distinct().sorted().mapToInt(Integer::intValue).toArray();
            if (packs.length == 0) packs = new int[]{1};

            buy.add(new BuyOffer(buy.size(), unit, Money.fromDouble(bc.price), clampTier(bc.minTier), packs));
        }

        String display = c.displayName == null || c.displayName.isBlank() ? name : c.displayName;
        return new Merchant(name.toLowerCase(Locale.ROOT), display, type, tier, c.repairEnabled, craft, buy);
    }

    private static int clampTier(int t) { return Math.max(1, Math.min(3, t)); }

    private static ItemMatcher parseIngredient(IngCfg ic, String ctx, List<String> problems) {
        if (ic == null) return null;
        int count = Math.max(1, ic.count);
        if (ic.tag != null && !ic.tag.isBlank()) {
            ResourceLocation rl = ResourceLocation.tryParse(ic.tag.startsWith("#") ? ic.tag.substring(1) : ic.tag);
            if (rl == null) { problems.add(ctx + ": niepoprawny tag '" + ic.tag + "' - przepis pominięty"); return null; }
            return new ItemMatcher(rl, true, count);
        }
        ResourceLocation rl = ic.item == null ? null : ResourceLocation.tryParse(ic.item);
        if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) {
            problems.add(ctx + ": nieznany składnik '" + ic.item + "' (brak moda?) - przepis pominięty");
            return null;
        }
        return new ItemMatcher(rl, false, count);
    }

    private static ItemStack parseStack(String itemId, int count, String nbt, String ctx, List<String> problems) {
        ResourceLocation rl = itemId == null ? null : ResourceLocation.tryParse(itemId);
        if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) {
            problems.add(ctx + ": nieznany przedmiot '" + itemId + "' (brak moda?) - wpis pominięty");
            return null;
        }
        ItemStack st = new ItemStack(ForgeRegistries.ITEMS.getValue(rl), Math.max(1, count));
        if (nbt != null && !nbt.isBlank()) {
            try { st.setTag(TagParser.parseTag(nbt)); }
            catch (CommandSyntaxException e) {
                problems.add(ctx + ": niepoprawne NBT '" + nbt + "' - zignorowano NBT");
            }
        }
        return st;
    }
}
