package pl.fatechaos.gui.logic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import pl.fatechaos.gui.config.Merchant;
import pl.fatechaos.gui.config.MerchantType;
import pl.fatechaos.gui.config.ModConfigs;
import pl.fatechaos.gui.config.Settings;

/** Wszystkie ceny liczone wyłącznie po stronie serwera. Kwoty w groszach. */
public final class PriceCalc {
    private PriceCalc() {}

    /** Mnożnik stopnia kupca - działa na wytwarzanie, kupowanie i naprawę. */
    public static long applyTier(long base, Merchant m) {
        return Math.round(base * ModConfigs.settings().tierMultiplier(m.tier));
    }

    public static boolean isArmor(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem;
    }

    /** Kowal + zbroja albo płatnerz + nie-zbroja => "zły typ" => dopłata. */
    public static boolean isWrongType(Merchant m, ItemStack stack) {
        boolean armor = isArmor(stack);
        return m.type == MerchantType.BLACKSMITH ? armor : !armor;
    }

    /**
     * cena = basePrice * (zużycie^wykładnik) * (1 + poziomGracza * bonus) * [mnożnik złego typu] * mnożnik stopnia kupca
     * (zużycie = 0..1, liczone z durability przedmiotu)
     */
    public static long repairPrice(ServerPlayer player, Merchant m, ItemStack stack) {
        Settings.Repair r = ModConfigs.settings().repair;
        int max = Math.max(1, stack.getMaxDamage());
        double wear = Math.max(0.0, Math.min(1.0, stack.getDamageValue() / (double) max));
        double price = r.basePrice * Math.pow(wear, Math.max(0.0, r.damageExponent));
        price *= Math.max(0.0, 1.0 + PlayerLevels.get(player) * r.perPlayerLevelBonus);
        if (isWrongType(m, stack)) price *= r.wrongTypeMultiplier;
        price *= ModConfigs.settings().tierMultiplier(m.tier);
        long cents = Math.round(price * 100.0);
        return Math.max(Money.fromDouble(r.minPrice), cents);
    }
}
