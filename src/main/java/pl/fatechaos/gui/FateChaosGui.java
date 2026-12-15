package pl.fatechaos.gui;

import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import pl.fatechaos.gui.net.Net;

@Mod(FateChaosGui.MOD_ID)
public class FateChaosGui {
    public static final String MOD_ID = "fatechaosgui";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FateChaosGui() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModMenus.MENUS.register(bus);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
    }
}
