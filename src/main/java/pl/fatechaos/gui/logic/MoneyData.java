package pl.fatechaos.gui.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Konta graczy zapisane w danych świata (overworld). Niezależne od śmierci gracza.
 * Każdy gracz zaczyna z 0.
 */
public class MoneyData extends SavedData {
    private static final String NAME = "fatechaosgui_money";

    private final Map<UUID, Long> balances = new HashMap<>();

    public static MoneyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(MoneyData::load, MoneyData::new, NAME);
    }

    public static MoneyData load(CompoundTag tag) {
        MoneyData data = new MoneyData();
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            data.balances.put(e.getUUID("id"), Math.max(0L, e.getLong("cents")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Long> en : balances.entrySet()) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", en.getKey());
            e.putLong("cents", en.getValue());
            list.add(e);
        }
        tag.put("players", list);
        return tag;
    }

    public long get(UUID id) {
        return balances.getOrDefault(id, 0L);
    }

    public void set(UUID id, long cents) {
        balances.put(id, Math.max(0L, cents));
        setDirty();
    }

    public void add(UUID id, long cents) {
        set(id, get(id) + cents);
    }

    /** Zdejmuje dokładnie tyle, ile podano. Zwraca false (bez zmian) jeśli gracz nie ma tyle. */
    public boolean tryRemove(UUID id, long cents) {
        long have = get(id);
        if (have < cents) return false;
        set(id, have - cents);
        return true;
    }

    /** Zdejmuje do podanej kwoty (nie schodzi poniżej 0). Zwraca faktycznie zdjętą kwotę. */
    public long removeUpTo(UUID id, long cents) {
        long taken = Math.min(get(id), cents);
        set(id, get(id) - taken);
        return taken;
    }
}
