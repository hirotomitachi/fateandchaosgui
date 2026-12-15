package pl.fatechaos.gui;

import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pl.fatechaos.gui.command.FcCommand;
import pl.fatechaos.gui.config.ModConfigs;

@Mod.EventBusSubscriber(modid = FateChaosGui.MOD_ID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        FcCommand.register(event.getDispatcher());
    }

    /** Rejestry (w tym przedmioty z innych modów) są już gotowe, więc można walidować config. */
    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ModConfigs.load();
    }
}
