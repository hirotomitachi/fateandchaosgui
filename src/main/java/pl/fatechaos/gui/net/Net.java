package pl.fatechaos.gui.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import pl.fatechaos.gui.FateChaosGui;
import pl.fatechaos.gui.client.ClientPackets;
import pl.fatechaos.gui.logic.MerchantMenu;
import pl.fatechaos.gui.logic.MerchantService;

import java.util.function.Supplier;

public final class Net {
    private Net() {}

    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FateChaosGui.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, RequestTabC2S.class, RequestTabC2S::encode, RequestTabC2S::decode, RequestTabC2S::handle);
        CHANNEL.registerMessage(id++, ConfirmC2S.class, ConfirmC2S::encode, ConfirmC2S::decode, ConfirmC2S::handle);
        CHANNEL.registerMessage(id++, SnapshotS2C.class, SnapshotS2C::encode, SnapshotS2C::decode, SnapshotS2C::handle);
    }

    // ---------------------------------------------------------------- klient -> serwer: otwarcie zakładki

    public static final class RequestTabC2S {
        final int containerId;
        final int tab;

        public RequestTabC2S(int containerId, int tab) {
            this.containerId = containerId;
            this.tab = tab;
        }

        void encode(FriendlyByteBuf b) {
            b.writeVarInt(containerId);
            b.writeVarInt(tab);
        }

        static RequestTabC2S decode(FriendlyByteBuf b) {
            return new RequestTabC2S(b.readVarInt(), b.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer p = ctx.getSender();
                if (p != null && p.containerMenu instanceof MerchantMenu menu && menu.containerId == containerId) {
                    // świeże dane przy każdym wejściu w zakładkę
                    MerchantService.sendSnapshot(p, menu, tab, null, false, -1);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    // ---------------------------------------------------------------- klient -> serwer: ZAPŁAĆ

    public static final class ConfirmC2S {
        final int containerId;
        final int tab;
        final int entryId;
        final int qty;
        final int expectDamage;
        final ResourceLocation expectItem;

        public ConfirmC2S(int containerId, int tab, int entryId, int qty, int expectDamage, ResourceLocation expectItem) {
            this.containerId = containerId;
            this.tab = tab;
            this.entryId = entryId;
            this.qty = qty;
            this.expectDamage = expectDamage;
            this.expectItem = expectItem;
        }

        void encode(FriendlyByteBuf b) {
            b.writeVarInt(containerId);
            b.writeVarInt(tab);
            b.writeVarInt(entryId);
            b.writeVarInt(qty);
            b.writeVarInt(expectDamage);
            b.writeResourceLocation(expectItem);
        }

        static ConfirmC2S decode(FriendlyByteBuf b) {
            return new ConfirmC2S(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readResourceLocation());
        }

        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer p = ctx.getSender();
                if (p != null && p.containerMenu instanceof MerchantMenu menu && menu.containerId == containerId) {
                    MerchantService.confirm(p, menu, tab, entryId, qty, expectDamage, expectItem);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    // ---------------------------------------------------------------- serwer -> klient: migawka

    public static final class SnapshotS2C {
        public final int containerId;
        public final Snapshot snapshot;

        public SnapshotS2C(int containerId, Snapshot snapshot) {
            this.containerId = containerId;
            this.snapshot = snapshot;
        }

        void encode(FriendlyByteBuf b) {
            b.writeVarInt(containerId);
            snapshot.write(b);
        }

        static SnapshotS2C decode(FriendlyByteBuf b) {
            return new SnapshotS2C(b.readVarInt(), Snapshot.read(b));
        }

        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.onSnapshot(this)));
            ctx.setPacketHandled(true);
        }
    }
}
