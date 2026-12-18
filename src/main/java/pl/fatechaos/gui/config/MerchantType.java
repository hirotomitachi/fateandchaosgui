package pl.fatechaos.gui.config;

/**
 * Typ kupca. BLACKSMITH i ARMORSMITH mają specjalne zachowanie przy naprawie.
 * Każdy inny typ (CUSTOM) jest tylko etykietą wyświetlaną w GUI.
 */
public enum MerchantType {
    BLACKSMITH,
    ARMORSMITH,
    CUSTOM;

    public static MerchantType fromString(String s) {
        if (s == null) return CUSTOM;
        return switch (s.toUpperCase()) {
            case "BLACKSMITH" -> BLACKSMITH;
            case "ARMORSMITH" -> ARMORSMITH;
            default -> CUSTOM;
        };
    }
}
