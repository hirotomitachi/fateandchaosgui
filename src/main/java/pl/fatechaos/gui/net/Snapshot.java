package pl.fatechaos.gui.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class Snapshot {
    public int tab;
    public long balance;
    public String currency = "$";
    public String merchantName = "";
    public Component typeLabel = CommonComponents.EMPTY;
    public Component tierLabel = CommonComponents.EMPTY;
    public boolean craftEnabled = true;   // NOWE
    public boolean repairEnabled = true;
    public List<Entry> entries = new ArrayList<>();
    public Component feedback;
    public boolean feedbackOk;
    public int selectId = -1;

    // ... reszta bez zmian (Entry, Req, write/read) ...
    // Poniżej pełna treść dla pewności:

    public static final class Entry {
        public int id;
        public ItemStack stack = ItemStack.EMPTY;
        public long price;
        public boolean locked;
        public Component lockNote = CommonComponents.EMPTY;
        public boolean ready;
        public List<Req> reqs = new ArrayList<>();
        public int[] packs = new int[]{1};
        public int damage;
        public int maxDamage;
        public boolean wrongType;
        public float wrongMult = 1f;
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

    public static final class Req {
        public ItemStack icon = ItemStack.EMPTY;
        public Component label = CommonComponents.EMPTY;
        public int needed;
        public int owned;
        public boolean schematic;
        public boolean baseWeapon;

        public Req() {}

        public Req(ItemStack icon, Component label, int needed, int owned, boolean schematic) {
            this(icon, label, needed, owned, schematic, false);
        }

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
        b.writeBoolean(craftEnabled);   // NOWE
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
        s.craftEnabled = b.readBoolean();   // NOWE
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
