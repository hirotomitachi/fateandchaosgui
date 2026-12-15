package pl.fatechaos.gui.client;

import net.minecraft.client.Minecraft;
import pl.fatechaos.gui.logic.MerchantMenu;
import pl.fatechaos.gui.net.Net;

/** Wywoływane wyłącznie na kliencie (przez DistExecutor). */
public final class ClientPackets {
    private ClientPackets() {}

    public static void onSnapshot(Net.SnapshotS2C msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof MerchantMenu menu && menu.containerId == msg.containerId) {
            menu.setSnapshot(msg.snapshot);
        }
    }
}
