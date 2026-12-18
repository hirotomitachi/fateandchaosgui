package pl.fatechaos.gui.logic;

import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import pl.fatechaos.gui.config.ItemMatcher;
import pl.fatechaos.gui.config.Merchant;
import pl.fatechaos.gui.config.ModConfigs;
import pl.fatechaos.gui.config.Settings;
import pl.fatechaos.gui.net.Net;
import pl.fatechaos.gui.net.Snapshot;

import java.util.List;

/**
 * Cała logika po stronie serwera: otwieranie GUI, budowanie migawek (świeże dane przy każdej zakładce)
 * i wykonywanie transakcji. Klient nigdy nie decyduje o cenie ani o wyniku.
 */
public final class MerchantService {
    private MerchantService() {}

    public static final int TAB_CRAFT = 0;
    public static final int TAB_BUY = 1;
    public static final int TAB_REPAIR = 2;

    private static final int MAIN_SLOTS = 36;

    // ------------------------------------------------------------------ otwieranie

    public static void open(ServerPlayer player, Merchant m) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider(
                (id, inv, p) -> new MerchantMenu(id, inv, m.key),
                Component.literal(m.displayName)), buf -> buf.writeUtf(m.key));
        if (player.containerMenu instanceof MerchantMenu menu) {
            sendSnapshot(player, menu, TAB_CRAFT, null, false, -1);
        }
    }

    public static void sendSnapshot(ServerPlayer p, MerchantMenu menu, int tab, Component feedback, boolean ok, int selectId) {
        Merchant m = ModConfigs.merchant(menu.getMerchantKey());
        if (m == null) {
            p.closeContainer();
            p.sendSystemMessage(Component.translatable("fatechaosgui.msg.merchant_missing"));
            return;
        }
        Snapshot s = build(p, m, Math.max(0, Math.min(2, tab)));
        s.feedback = feedback;
        s.feedbackOk = ok;
        s.selectId = selectId;
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Net.SnapshotS2C(menu.containerId, s));
    }

    // ------------------------------------------------------------------ budowanie migawek

    private static Snapshot build(ServerPlayer p, Merchant m, int tab) {
        Settings st = ModConfigs.settings();
        Snapshot s = new Snapshot();
        s.tab = tab;
        s.balance = MoneyData.get(p.server).get(p.getUUID());
        s.currency = st.currencySymbol;
        s.merchantName = m.displayName;
        s.typeLabel = Component.literal(m.typeDisplay);   // NOWE: dokładny tekst z configu
        s.tierLabel = Component.literal(st.tierName(m.tier));
        s.craftEnabled = m.craftEnabled;                  // NOWE
        s.repairEnabled = m.repairEnabled;
        switch (tab) {
            case TAB_CRAFT -> buildCraft(p, m, s);
            case TAB_BUY -> buildBuy(m, s);
            default -> buildRepair(p, m, s);
        }
        return s;
    }

    private static void buildCraft(ServerPlayer p, Merchant m, Snapshot s) {
        Inventory inv = p.getInventory();
        for (Merchant.CraftRecipe r : m.craft) {
            Snapshot.Entry e = new Snapshot.Entry();
            e.id = r.id();
            e.stack = r.result().copy();
            e.price = PriceCalc.applyTier(r.basePrice(), m);
            fillLock(e, m, r.minTier());
            boolean ready = true;

            // Schemat (tag) - wyświetlany jako pierwszy
            if (r.schematicTag() != null) {
                boolean has = p.getTags().contains(r.schematicTag());
                e.reqs.add(new Snapshot.Req(
                        new ItemStack(Items.PAPER),
                        Component.translatable("fatechaosgui.gui.schematic", r.schematicTag()),
                        1, has ? 1 : 0, true, false));
                ready &= has;
            }

            // NOWE: broń bazowa - wyświetlana zaraz po schemacie
            if (r.baseWeapon() != null) {
                ItemMatcher bw = r.baseWeapon();
                int owned = count(inv.items, bw);
                ItemStack icon = bw.displayStack();
                icon.setCount(1);
                Component label = bw.isTag()
                        ? Component.translatable("fatechaosgui.gui.base_weapon_tag", bw.id().getPath())
                        : Component.translatable("fatechaosgui.gui.base_weapon_item", icon.getHoverName());
                e.reqs.add(new Snapshot.Req(icon, label, 1, Math.min(owned, 1), false, true));
                ready &= owned >= 1;
            }

            // Zwykłe składniki
            for (ItemMatcher im : r.ingredients()) {
                int owned = count(inv.items, im);
                ItemStack icon = im.displayStack();
                icon.setCount(1);
                Component label = im.isTag()
                        ? Component.translatable("fatechaosgui.gui.tag_any", im.id().getPath())
                        : icon.getHoverName();
                e.reqs.add(new Snapshot.Req(icon, label, im.count(), owned, false, false));
                ready &= owned >= im.count();
            }

            e.ready = ready;
            s.entries.add(e);
        }
    }

    private static void buildBuy(Merchant m, Snapshot s) {
        for (Merchant.BuyOffer o : m.buy) {
            Snapshot.Entry e = new Snapshot.Entry();
            e.id = o.id();
            e.stack = o.unit().copy();
            e.price = PriceCalc.applyTier(o.unitPrice(), m);
            e.packs = o.packs().clone();
            fillLock(e, m, o.minTier());
            s.entries.add(e);
        }
    }

    private static void buildRepair(ServerPlayer p, Merchant m, Snapshot s) {
        if (!m.repairEnabled) return;
        Inventory inv = p.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack stack = inv.getItem(slot);
            if (!isRepairable(stack)) continue;
            Snapshot.Entry e = new Snapshot.Entry();
            e.id = slot;
            e.stack = stack.copy();
            e.price = PriceCalc.repairPrice(p, m, stack);
            e.damage = stack.getDamageValue();
            e.maxDamage = stack.getMaxDamage();
            e.wrongType = PriceCalc.isWrongType(m, stack);
            e.wrongMult = (float) ModConfigs.settings().repair.wrongTypeMultiplier;
            if (slot >= MAIN_SLOTS && slot < MAIN_SLOTS + 4) {
                e.note = Component.translatable("fatechaosgui.gui.slot_worn");
            } else if (slot >= MAIN_SLOTS + 4) {
                e.note = Component.translatable("fatechaosgui.gui.slot_offhand");
            }
            s.entries.add(e);
        }
    }

    private static void fillLock(Snapshot.Entry e, Merchant m, int minTier) {
        e.locked = m.tier < minTier;
        if (e.locked) {
            e.lockNote = Component.translatable("fatechaosgui.gui.requires_tier",
                    ModConfigs.settings().tierName(minTier));
        }
    }

    private static boolean isRepairable(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem() || !stack.isDamaged()) return false;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key == null || !ModConfigs.settings().repair.blacklist.contains(key.toString());
    }

    // ------------------------------------------------------------------ transakcje

    public static void confirm(ServerPlayer p, MerchantMenu menu, int tab, int id, int qty,
                               int expectDamage, ResourceLocation expectItem) {
        Merchant m = ModConfigs.merchant(menu.getMerchantKey());
        if (m == null) {
            sendSnapshot(p, menu, tab, null, false, -1);
            return;
        }
        Component fail = switch (tab) {
            case TAB_CRAFT -> doCraft(p, m, id);
            case TAB_BUY -> doBuy(p, m, id, qty);
            case TAB_REPAIR -> doRepair(p, m, id, expectDamage, expectItem);
            default -> Component.translatable("fatechaosgui.msg.invalid");
        };
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        syncInventory(p);
        if (fail != null) {
            sendSnapshot(p, menu, tab, fail, false, tab == TAB_REPAIR ? -1 : id);
        } else {
            Component ok = Component.translatable(switch (tab) {
                case TAB_CRAFT -> "fatechaosgui.msg.crafted";
                case TAB_BUY -> "fatechaosgui.msg.bought";
                default -> "fatechaosgui.msg.repaired";
            });
            sendSnapshot(p, menu, tab, ok, true, tab == TAB_REPAIR ? -1 : id);
        }
    }

    /** @return null = sukces, inaczej komunikat błędu */
    private static Component doCraft(ServerPlayer p, Merchant m, int id) {
        Merchant.CraftRecipe r = m.craftById(id);
        if (r == null) return Component.translatable("fatechaosgui.msg.invalid");
        if (m.tier < r.minTier()) return Component.translatable("fatechaosgui.msg.locked");
        if (r.schematicTag() != null && !p.getTags().contains(r.schematicTag()))
            return Component.translatable("fatechaosgui.msg.no_schematic");

        long price = PriceCalc.applyTier(r.basePrice(), m);
        MoneyData money = MoneyData.get(p.server);
        if (money.get(p.getUUID()) < price) return Component.translatable("fatechaosgui.msg.no_money");

        // Symulacja na kopii ekwipunku
        Inventory inv = p.getInventory();
        NonNullList<ItemStack> sim = copyMain(inv);

        // NOWE: sprawdzenie i usunięcie broni bazowej w symulacji
        if (r.baseWeapon() != null) {
            if (!remove(sim, r.baseWeapon(), 1)) return Component.translatable("fatechaosgui.msg.missing_base_weapon");
        }

        for (ItemMatcher im : r.ingredients()) {
            if (!remove(sim, im, im.count())) return Component.translatable("fatechaosgui.msg.missing");
        }

        // Obliczenie wyniku z uwzględnieniem NBT broni bazowej
        ItemStack result = r.result().copy();
        if (r.baseWeapon() != null) {
            // Znajdź broń bazową w prawdziwym ekwipunku, aby pobrać NBT
            ItemStack baseStack = find(inv.items, r.baseWeapon());
            if (baseStack == null) return Component.translatable("fatechaosgui.msg.missing_base_weapon");
            // Przenieś NBT (zaklęcia, gemy, sockety itp.)
            if (baseStack.getTag() != null) {
                result.setTag(baseStack.getTag().copy());
            }
        }

        if (!canFit(sim, result, result.getCount())) return Component.translatable("fatechaosgui.msg.no_space");

        // Wykonanie: pieniądze -> broń bazowa -> składniki -> przedmiot
        if (!money.tryRemove(p.getUUID(), price)) return Component.translatable("fatechaosgui.msg.no_money");

        // NOWE: usunięcie broni bazowej z ekwipunku
        if (r.baseWeapon() != null) {
            remove(inv.items, r.baseWeapon(), 1);
        }

        for (ItemMatcher im : r.ingredients()) remove(inv.items, im, im.count());
        give(p, result, result.getCount());
        return null;
    }

    private static Component doBuy(ServerPlayer p, Merchant m, int id, int qty) {
        Merchant.BuyOffer o = m.buyById(id);
        if (o == null) return Component.translatable("fatechaosgui.msg.invalid");
        boolean allowed = false;
        for (int pk : o.packs()) allowed |= pk == qty;
        if (!allowed) return Component.translatable("fatechaosgui.msg.invalid");
        if (m.tier < o.minTier()) return Component.translatable("fatechaosgui.msg.locked");

        long price = PriceCalc.applyTier(o.unitPrice(), m) * qty;
        MoneyData money = MoneyData.get(p.server);
        if (money.get(p.getUUID()) < price) return Component.translatable("fatechaosgui.msg.no_money");

        int total = o.unit().getCount() * qty;
        if (!canFit(copyMain(p.getInventory()), o.unit(), total))
            return Component.translatable("fatechaosgui.msg.no_space");

        if (!money.tryRemove(p.getUUID(), price)) return Component.translatable("fatechaosgui.msg.no_money");
        give(p, o.unit(), total);
        return null;
    }

    private static Component doRepair(ServerPlayer p, Merchant m, int slot, int expectDamage, ResourceLocation expectItem) {
        if (!m.repairEnabled) return Component.translatable("fatechaosgui.msg.invalid");
        Inventory inv = p.getInventory();
        if (slot < 0 || slot >= inv.getContainerSize()) return Component.translatable("fatechaosgui.msg.invalid");
        ItemStack stack = inv.getItem(slot);
        if (!isRepairable(stack) || stack.getDamageValue() != expectDamage ||
                !ForgeRegistries.ITEMS.getKey(stack.getItem()).equals(expectItem)) {
            return Component.translatable("fatechaosgui.msg.changed");
        }
        long price = PriceCalc.repairPrice(p, m, stack);
        if (!MoneyData.get(p.server).tryRemove(p.getUUID(), price))
            return Component.translatable("fatechaosgui.msg.no_money");
        stack.setDamageValue(0);
        return null;
    }

    // ------------------------------------------------------------------ pomocnicze

    private static NonNullList<ItemStack> copyMain(Inventory inv) {
        NonNullList<ItemStack> list = NonNullList.withSize(inv.items.size(), ItemStack.EMPTY);
        for (int i = 0; i < inv.items.size(); i++) list.set(i, inv.items.get(i).copy());
        return list;
    }

    private static int count(List<ItemStack> items, ItemMatcher matcher) {
        int total = 0;
        for (ItemStack s : items) {
            if (!s.isEmpty() && matcher.matches(s)) total += s.getCount();
        }
        return total;
    }

    private static boolean remove(List<ItemStack> items, ItemMatcher matcher, int amount) {
        if (count(items, matcher) < amount) return false;
        int left = amount;
        for (int i = 0; i < items.size() && left > 0; i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty() || !matcher.matches(s)) continue;
            int take = Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
        return left == 0;
    }

    private static ItemStack find(List<ItemStack> items, ItemMatcher matcher) {
        for (ItemStack s : items) {
            if (!s.isEmpty() && matcher.matches(s)) return s;
        }
        return null;
    }

    private static boolean canFit(List<ItemStack> items, ItemStack result, int count) {
        int remaining = count;
        for (ItemStack s : items) {
            if (s.isEmpty()) {
                remaining -= Math.min(remaining, result.getMaxStackSize());
                if (remaining <= 0) return true;
            } else if (ItemStack.isSameItemSameTags(s, result)) {
                int space = s.getMaxStackSize() - s.getCount();
                if (space > 0) {
                    remaining -= Math.min(remaining, space);
                    if (remaining <= 0) return true;
                }
            }
        }
        return remaining <= 0;
    }

    private static void give(ServerPlayer p, ItemStack stack, int count) {
        int remaining = count;
        while (remaining > 0) {
            int give = Math.min(remaining, stack.getMaxStackSize());
            ItemStack copy = stack.copy();
            copy.setCount(give);
            if (!p.getInventory().add(copy)) {
                p.drop(copy, false);
            }
            remaining -= give;
        }
    }

    public static void syncInventory(ServerPlayer p) {
        if (p.connection == null) return;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, i, inv.getItem(i)));
        }
    }
}
