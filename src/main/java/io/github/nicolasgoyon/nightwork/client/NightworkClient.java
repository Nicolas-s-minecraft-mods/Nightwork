package io.github.nicolasgoyon.nightwork.client;

import io.github.nicolasgoyon.nightwork.Nightwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client entry point of Nightwork. The game loads this class only on the client. */
@Mod(value = Nightwork.MOD_ID, dist = Dist.CLIENT)
public final class NightworkClient {
    public NightworkClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, NightworkClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener((RegisterGuiLayersEvent event) -> event.registerAbove(VanillaGuiLayers.SLEEP_OVERLAY,
                Nightwork.id("moon"), new MoonLayer()));
    }
}
