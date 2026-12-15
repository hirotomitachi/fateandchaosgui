package pl.fatechaos.gui.config;

/**
 * Typ kupca. Kowal naprawia normalnie przedmioty niebędące zbrojami, płatnerz - zbroje.
 * Naprawa "nie swojego" typu kosztuje więcej (mnożnik w settings.json).
 */
public enum MerchantType {
    BLACKSMITH,
    ARMORSMITH
}
