package io.github.nicolasgoyon.nightwork;

import com.mojang.logging.LogUtils;
import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import io.github.nicolasgoyon.nightwork.night.FastNights;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** The Nightwork mod: sleep makes the night pass fast, and the furnaces and the crops get the time of the night. */
@Mod(Nightwork.MOD_ID)
public final class Nightwork {
    /** The id of the mod. */
    public static final String MOD_ID = "nightwork";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Nightwork(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, NightworkConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(FastNights::onServerTick);
        NeoForge.EVENT_BUS.addListener(FastNights::onServerStarted);
        NeoForge.EVENT_BUS.addListener(FastNights::onServerStopping);
        NeoForge.EVENT_BUS.addListener(FastNights::onContinueSleeping);
    }

    /** An id in the namespace of the mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
