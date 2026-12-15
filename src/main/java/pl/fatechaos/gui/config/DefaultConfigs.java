package pl.fatechaos.gui.config;

/** Domyślne pliki generowane przy pierwszym uruchomieniu. */
final class DefaultConfigs {
    private DefaultConfigs() {}

    static final String SETTINGS = """
            {
              "currencySymbol": "$",
              "tiers": {
                "1": { "name": "Rzemieślnik", "priceMultiplier": 1.2 },
                "2": { "name": "Mistrz",      "priceMultiplier": 1.0 },
                "3": { "name": "Arcymistrz",  "priceMultiplier": 0.9 }
              },
              "repair": {
                "basePrice": 20.0,
                "damageExponent": 1.0,
                "perPlayerLevelBonus": 0.02,
                "minPrice": 0.10,
                "wrongTypeMultiplier": 2.0,
                "blacklist": []
              },
              "defaultBuyPacks": [1, 2, 4, 8],
              "playerLevelSource": "FATE_AND_CHAOS"
            }
            """;

    static final String MERCHANTS = """
            {
              "John": {
                "displayName": "John",
                "type": "BLACKSMITH",
                "tier": 2,
                "repairEnabled": true,
                "craft": [
                  {
                    "result": { "item": "minecraft:iron_sword", "count": 1 },
                    "ingredients": [
                      { "tag": "forge:ingots/iron", "count": 2 },
                      { "item": "minecraft:stick", "count": 1 }
                    ],
                    "schematicTag": "iron_sword",
                    "price": 15.0,
                    "minTier": 1
                  },
                  {
                    "result": { "item": "minecraft:diamond_sword", "count": 1 },
                    "ingredients": [
                      { "item": "minecraft:diamond", "count": 2 },
                      { "item": "minecraft:stick", "count": 1 }
                    ],
                    "schematicTag": "diamond_sword",
                    "price": 120.0,
                    "minTier": 2
                  },
                  {
                    "result": { "item": "minecraft:netherite_sword", "count": 1 },
                    "ingredients": [
                      { "item": "minecraft:diamond_sword", "count": 1 },
                      { "item": "minecraft:netherite_ingot", "count": 1 }
                    ],
                    "schematicTag": "netherite_sword",
                    "price": 600.0,
                    "minTier": 3
                  }
                ],
                "buy": [
                  { "item": "minecraft:iron_ingot", "count": 1, "price": 1.0, "minTier": 1 },
                  { "item": "minecraft:coal", "count": 1, "price": 0.25, "minTier": 1, "packs": [1, 8, 16, 64] },
                  { "item": "minecraft:diamond", "count": 1, "price": 25.0, "minTier": 3 }
                ]
              },
              "Pablo": {
                "displayName": "Pablo",
                "type": "ARMORSMITH",
                "tier": 1,
                "repairEnabled": true,
                "craft": [
                  {
                    "result": { "item": "minecraft:iron_chestplate", "count": 1 },
                    "ingredients": [
                      { "tag": "forge:ingots/iron", "count": 8 }
                    ],
                    "schematicTag": "iron_chestplate",
                    "price": 40.0,
                    "minTier": 1
                  }
                ],
                "buy": [
                  { "item": "minecraft:leather", "count": 1, "price": 0.75, "minTier": 1 }
                ]
              }
            }
            """;
}
