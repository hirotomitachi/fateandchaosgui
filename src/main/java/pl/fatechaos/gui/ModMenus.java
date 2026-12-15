package pl.fatechaos.gui;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import pl.fatechaos.gui.logic.MerchantMenu;

public final class ModMenus {
    private ModMenus() {}

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, FateChaosGui.MOD_ID);

    public static final RegistryObject<MenuType<MerchantMenu>> MERCHANT =
            MENUS.register("merchant", () -> IForgeMenuType.create(MerchantMenu::fromNetwork));
}
