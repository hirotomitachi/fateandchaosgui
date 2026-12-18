package pl.fatechaos.gui.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/**
 * Migawka danych dla jednej zakładki. Budowana na serwerze za każdym razem,
 * gdy gracz otwiera zakładkę (i po każdej transakcji) - klient niczego sam nie liczy.
 */
public final class Snapshot {
    public int tab; // 0 = wytwórz, 1 = kup, 2 = napraw
    public long balance; // w groszach
    public String currency = "$";
    public String merchantName = "";
    public Component typeLabel = CommonComponents.EMPTY;
    public Component tierLabel = CommonComponents.EMPTY;
    public boolean repairEnabled = true;
    public List<Entry> entries = new ArrayList<>();
    public Component feedback; // komunikat po transakcji (może być null)
    public boolean feedbackOk;
    public int selectId = -1; // którą pozycję zaznaczyć po odświeżeniu (-1 = nie dotyczy)

    public static final class Entry {
        public int id; // craft/buy: indeks w configu, repair: slot ekwipunku
        public ItemStack stack = ItemStack.EMPTY;
        public long price; // craft/repair: cena całkowita, buy: cena za 1 jednostkę
        public boolean locked; // za niski stopień kupca
        public Component lockNote = CommonComponents.EMPTY;
        public boolean ready; // craft: gracz ma schemat + wszystkie składniki
        public List<Req> reqs = new ArrayList<>();
        public int[] packs = new int[]{1};
        public int damage;
        public int maxDamage;
        public boolean wrongType; // repair: naprawa nie-swojego typu (dopłata)
        public float wrongMult = 1f; // repair: mnożnik dopłaty (np. 2.0 => "x2")
        public Component note = CommonComponents.EMPTY;

        void write(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeItem(stack);
            b.writeVarLong(price);
            b.writeBoolean(locked);
            b.writeComponent(lockNote);
            b.writeBoolean(ready);
            b.writeVarInt(reqs.size());
            for (Req r : reqs) r.write(b);
            b.writeVarIntArray(packs);
            b.writeVarInt(damage);
            b.writeVarInt(maxDamage);
            b.writeBoolean(wrongType);
            b.writeFloat(wrongMult);
            b.writeComponent(note);
        }

        static Entry read(FriendlyByteBuf b) {
            Entry e = new Entry();
            e.id = b.readVarInt();
            e.stack = b.readItem();
            e.price = b.readVarLong();
            e.locked = b.readBoolean();
            e.lockNote = b.readComponent();
            e.ready = b.readBoolean();
            int n = b.readVarInt();
            for (int i = 0; i < n; i++) e.reqs.add(Req.read(b));
            e.packs = b.readVarIntArray();
            if (e.packs.length == 0) e.packs = new int[]{1};
            e.damage = b.readVarInt();
            e.maxDamage = b.readVarInt();
            e.wrongType = b.readBoolean();
            e.wrongMult = b.readFloat();
            e.note = b.readComponent();
            return e;
        }
    }

    /** Jeden wymagany składnik / schemat / broń bazowa na liście przepisu. */
    public static final class Req {
        public ItemStack icon = ItemStack.EMPTY;
        public Component label = CommonComponents.EMPTY;
        public int needed;
        public int owned;
        public boolean schematic;
        public boolean baseWeapon; // NOWE: czy to opcjonalna broń bazowa

        public Req() {}

        public Req(ItemStack icon, Component label, int needed, int owned, boolean schematic) {
            this(icon, label, needed, owned, schematic, false);
        }

        // NOWY konstruktor z baseWeapon
        public Req(ItemStack icon, Component label, int needed, int owned, boolean schematic, boolean baseWeapon) {
            this.icon = icon;
            this.label = label;
            this.needed = needed;
            this.owned = owned;
            this.schematic = schematic;
            this.baseWeapon = baseWeapon;
        }

        public boolean ok() { return owned >= needed; }

        void write(FriendlyByteBuf b) {
            b.writeItem(icon);
            b.writeComponent(label);
            b.writeVarInt(needed);
            b.writeVarInt(owned);
            b.writeBoolean(schematic);
            b.writeBoolean(baseWeapon);
        }

        static Req read(FriendlyByteBuf b) {
            Req r = new Req();
            r.icon = b.readItem();
            r.label = b.readComponent();
            r.needed = b.readVarInt();
            r.owned = b.readVarInt();
            r.schematic = b.readBoolean();
            r.baseWeapon = b.readBoolean();
            return r;
        }
    }

    public void write(FriendlyByteBuf b) {
        b.writeVarInt(tab);
        b.writeVarLong(balance);
        b.writeUtf(currency);
        b.writeUtf(merchantName);
        b.writeComponent(typeLabel);
        b.writeComponent(tierLabel);
        b.writeBoolean(repairEnabled);
        b.writeVarInt(entries.size());
        for (Entry e : entries) e.write(b);
        b.writeBoolean(feedback != null);
        if (feedback != null) {
            b.writeComponent(feedback);
            b.writeBoolean(feedbackOk);
        }
        b.writeVarInt(selectId + 1);
    }

    public static Snapshot read(FriendlyByteBuf b) {
        Snapshot s = new Snapshot();
        s.tab = b.readVarInt();
        s.balance = b.readVarLong();
        s.currency = b.readUtf();
        s.merchantName = b.readUtf();
        s.typeLabel = b.readComponent();
        s.tierLabel = b.readComponent();
        s.repairEnabled = b.readBoolean();
        int n = b.readVarInt();
        for (int i = 0; i < n; i++) s.entries.add(Entry.read(b));
        if (b.readBoolean()) {
            s.feedback = b.readComponent();
            s.feedbackOk = b.readBoolean();
        }
        s.selectId = b.readVarInt() - 1;
        return s;
    }
}
