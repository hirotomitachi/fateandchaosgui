package pl.fatechaos.gui.config;

import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Zwalidowany, gotowy do użycia kupiec (runtime). */
public final class Merchant {
    public final String key;          // klucz małymi literami (do komendy)
    public final String displayName;
    public final MerchantType type;
    public final String typeDisplay;  // NOWE: dokładny tekst z configu (np. "Kowal", "Mistrz Miecza")
    public final int tier;
    public final boolean craftEnabled;  // NOWE
    public final boolean repairEnabled;
    public final List<CraftRecipe> craft;
    public final List<BuyOffer> buy;

    public Merchant(String key, String displayName, MerchantType type, String typeDisplay,
                    int tier, boolean craftEnabled, boolean repairEnabled,
                    List<CraftRecipe> craft, List<BuyOffer> buy) {
        this.key = key;
        this.displayName = displayName;
        this.type = type;
        this.typeDisplay = typeDisplay;
        this.tier = tier;
        this.craftEnabled = craftEnabled;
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

    public record CraftRecipe(int id, ItemStack result, List<ItemMatcher> ingredients,
                              String schematicTag, long basePrice, int minTier,
                              ItemMatcher baseWeapon) {}
    public record BuyOffer(int id, ItemStack unit, long unitPrice, int minTier, int[] packs) {}
}
