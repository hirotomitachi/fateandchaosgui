package pl.fatechaos.gui.config;

import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Zwalidowany, gotowy do użycia kupiec (runtime). */
public final class Merchant {
    public final String key; // klucz małymi literami (do komendy)
    public final String displayName;
    public final MerchantType type;
    public final int tier;
    public final boolean repairEnabled;
    public final List<CraftRecipe> craft;
    public final List<BuyOffer> buy;

    public Merchant(String key, String displayName, MerchantType type, int tier, boolean repairEnabled,
                    List<CraftRecipe> craft, List<BuyOffer> buy) {
        this.key = key;
        this.displayName = displayName;
        this.type = type;
        this.tier = tier;
        this.repairEnabled = repairEnabled;
        this.craft = craft;
        this.buy = buy;
    }

    public CraftRecipe craftById(int id) {
        return id >= 0 && id < craft.size() ? craft.get(id) : null;
    }

    public BuyOffer buyById(int id) {
        return id >= 0 && id < buy.size() ? buy.get(id) : null;
    }

    /** id = indeks na liście. baseWeapon = opcjonalna broń bazowa, z której przenoszone jest NBT. */
    public record CraftRecipe(int id, ItemStack result, List<ItemMatcher> ingredients,
                              String schematicTag, long basePrice, int minTier,
                              ItemMatcher baseWeapon) { // NOWE
    }

    /** unit = ile sztuk dostaje gracz za "1 sztukę" oferty, unitPrice = cena za tę jednostkę. */
    public record BuyOffer(int id, ItemStack unit, long unitPrice, int minTier, int[] packs) {
    }
}
