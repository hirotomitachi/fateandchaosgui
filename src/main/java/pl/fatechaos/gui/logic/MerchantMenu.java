package pl.fatechaos.gui.logic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import pl.fatechaos.gui.ModMenus;
import pl.fatechaos.gui.net.Snapshot;

/**
 * Menu bez slotów - służy do powiązania okna z konkretnym graczem i kupcem
 * (każdy gracz ma własną instancję) oraz do autoryzacji pakietów po stronie serwera.
 */
public class MerchantMenu extends AbstractContainerMenu {
    private final String merchantKey;

    // tylko klient
    private Snapshot snapshot;
    private int version;

    public MerchantMenu(int id, Inventory inv, String merchantKey) {
        super(ModMenus.MERCHANT.get(), id);
        this.merchantKey = merchantKey;
    }

    public static MerchantMenu fromNetwork(int id, Inventory inv, FriendlyByteBuf buf) {
        return new MerchantMenu(id, inv, buf.readUtf());
    }

    public String getMerchantKey() {
        return merchantKey;
    }

    public Snapshot getSnapshot() {
        return snapshot;
    }

    public int getVersion() {
        return version;
    }

    public void setSnapshot(Snapshot s) {
        this.snapshot = s;
        this.version++;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
