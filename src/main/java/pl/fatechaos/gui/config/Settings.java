package pl.fatechaos.gui.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mapowanie settings.json (Gson). */
public class Settings {
    public String currencySymbol = "$";

    /** Klucze: "1", "2", "3". */
    public Map<String, Tier> tiers = new LinkedHashMap<>();

    public Repair repair = new Repair();

    /** Domyślne paczki ilości w zakładce Kup (można nadpisać per oferta). */
    public List<Integer> defaultBuyPacks = new ArrayList<>(List.of(1, 2, 4, 8));

    /** FATE_AND_CHAOS = poziom z moda fate_and_chaos | NONE = poziom nie wpływa na cenę. Vanilla XP nie jest używany. */
    public String playerLevelSource = "FATE_AND_CHAOS";

    public static class Tier {
        public String name = "";
        public double priceMultiplier = 1.0;
    }

    public static class Repair {
        /** Cena naprawy przedmiotu zniszczonego w 100% (przed mnożnikami). */
        public double basePrice = 20.0;
        /** Cena rośnie z (procent zużycia ^ wykładnik). 1.0 = liniowo. */
        public double damageExponent = 1.0;
        /** Dopłata za każdy poziom gracza, np. 0.02 = +2% za poziom. Może być ujemna. */
        public double perPlayerLevelBonus = 0.02;
        public double minPrice = 0.10;
        /** Mnożnik, gdy kowal naprawia zbroję albo płatnerz naprawia nie-zbroję. */
        public double wrongTypeMultiplier = 2.0;
        /** Przedmioty, których nie da się naprawić u kupców, np. "minecraft:elytra". */
        public List<String> blacklist = new ArrayList<>();
    }

    public String tierName(int tier) {
        Tier t = tiers.get(Integer.toString(tier));
        if (t == null || t.name == null || t.name.isBlank()) return "Tier " + tier;
        return t.name;
    }

    public double tierMultiplier(int tier) {
        Tier t = tiers.get(Integer.toString(tier));
        return t == null ? 1.0 : Math.max(0.0, t.priceMultiplier);
    }
}
