package pl.fatechaos.gui.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import pl.fatechaos.gui.FateChaosGui;
import pl.fatechaos.gui.config.ModConfigs;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Źródło "poziomu gracza" używanego we wzorze ceny naprawy.
 * <p>
 * Poziom pochodzi z moda fate_and_chaos ({@code pl.fate_and_chaos.PlayerData#level}) albo jest zawsze 0.
 * Vanilla XP nie jest brany pod uwagę. Wybór w settings.json:
 * <ul>
 *   <li>{@code "playerLevelSource": "FATE_AND_CHAOS"} - poziom z moda fate_and_chaos (domyślnie)</li>
 *   <li>{@code "playerLevelSource": "NONE"} - poziom gracza nie ma wpływu na cenę (zawsze 0)</li>
 * </ul>
 * Każda inna wartość (np. stare "VANILLA_XP" z wcześniejszych configów) działa jak FATE_AND_CHAOS.
 */
public final class PlayerLevels {
    private PlayerLevels() {}

    private static final String FC_CLASS = "pl.fate_and_chaos.PlayerData";
    // te same klucze, których używa fate_and_chaos do zapisu poziomu w danych gracza
    private static final String FC_PERSISTED = "PlayerPersisted";
    private static final String FC_LEVEL = "FateAndChaosLevel";

    private static boolean resolved = false;
    private static MethodHandle fcLevel = null;

    public static int get(ServerPlayer player) {
        String src = ModConfigs.settings().playerLevelSource;
        if (src != null && src.trim().equalsIgnoreCase("NONE")) return 0;
        return Math.max(0, fateAndChaosLevel(player));
    }

    private static int fateAndChaosLevel(ServerPlayer player) {
        MethodHandle h = handle();
        if (h != null) {
            try {
                return (int) h.invoke(player);
            } catch (Throwable t) {
                FateChaosGui.LOGGER.warn("[fatechaosgui] Nie udało się odczytać poziomu z fate_and_chaos, używam danych gracza.", t);
                fcLevel = null;
            }
        }
        // zapasowo: ten sam zapis, który czyta fate_and_chaos (0, gdy moda/danych brak)
        CompoundTag persisted = player.getPersistentData().getCompound(FC_PERSISTED);
        return persisted.getInt(FC_LEVEL);
    }

    private static synchronized MethodHandle handle() {
        if (resolved) return fcLevel;
        resolved = true;
        try {
            Class<?> c = Class.forName(FC_CLASS);
            fcLevel = MethodHandles.publicLookup().findStatic(c, "level",
                    MethodType.methodType(int.class, ServerPlayer.class));
        } catch (ClassNotFoundException e) {
            FateChaosGui.LOGGER.warn("[fatechaosgui] Nie znaleziono moda fate_and_chaos - poziom gracza będzie wynosił 0.");
        } catch (ReflectiveOperationException e) {
            FateChaosGui.LOGGER.warn("[fatechaosgui] Nie znaleziono metody poziomu w fate_and_chaos - używam danych gracza.", e);
        }
        return fcLevel;
    }
}
