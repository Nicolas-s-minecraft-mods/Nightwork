package io.github.nicolasgoyon.nightwork.client;

import io.github.nicolasgoyon.nightwork.night.NightMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.MoonPhase;
import net.neoforged.neoforge.client.gui.GuiLayer;

/**
 * The moon on the screen while the player is in bed. A half oval near the middle of the screen is the path of the moon:
 * the left end is the start of the night, and the right end is the morning.
 */
final class MoonLayer implements GuiLayer {
    private static final int DAY_TICKS = 24000;
    /** The half width of the oval is a quarter of the screen, between these two limits. */
    private static final int MIN_RADIUS_X = 60;
    private static final int MAX_RADIUS_X = 130;
    /** The height of the oval, as a part of its half width. */
    private static final float FLATNESS = 0.55F;
    private static final int DOTS = 60;
    private static final int MOON_SIZE = 24;
    /** The moon is in the middle of its texture. The glow around it has a black background, thus the layer omits it. */
    private static final int TEXTURE_SIZE = 32;
    private static final int TEXTURE_MOON_SIZE = 8;
    private static final float TEXTURE_MOON_START = (TEXTURE_SIZE - TEXTURE_MOON_SIZE) / 2.0F;
    private static final int COLOR_PAST = 0xFFE8E4C8;
    private static final int COLOR_FUTURE = 0xFF5A6080;

    @Override
    public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !player.isSleeping() || !NightworkClientConfig.SHOW_MOON.get()) {
            return;
        }
        long clock = player.level().getOverworldClockTime();
        long ticksToMorning = DAY_TICKS - Math.floorMod(clock, (long) DAY_TICKS);
        float progress = Mth.clamp(1.0F - (float) ticksToMorning / NightMath.FULL_NIGHT_TICKS, 0.0F, 1.0F);

        int centerX = graphics.guiWidth() / 2;
        int radiusX = Mth.clamp(graphics.guiWidth() / 4, MIN_RADIUS_X, MAX_RADIUS_X);
        int radiusY = Math.round(radiusX * FLATNESS);
        int baseY = (graphics.guiHeight() + radiusY) / 2;
        for (int i = 0; i <= DOTS; i++) {
            float part = (float) i / DOTS;
            int x = arcX(centerX, radiusX, part);
            int y = arcY(baseY, radiusY, part);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, part <= progress ? COLOR_PAST : COLOR_FUTURE);
        }
        graphics.fill(centerX - radiusX - 4, baseY + 1, centerX + radiusX + 5, baseY + 2, COLOR_FUTURE);

        MoonPhase phase = player.level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE,
                player.position());
        Identifier texture = Identifier.withDefaultNamespace(
                "textures/environment/celestial/moon/" + phase.getSerializedName() + ".png");
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, arcX(centerX, radiusX, progress) - MOON_SIZE / 2,
                arcY(baseY, radiusY, progress) - MOON_SIZE / 2, TEXTURE_MOON_START, TEXTURE_MOON_START, MOON_SIZE, MOON_SIZE,
                TEXTURE_MOON_SIZE, TEXTURE_MOON_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static int arcX(int centerX, int radiusX, float part) {
        return centerX - Math.round(Mth.cos(part * Mth.PI) * radiusX);
    }

    private static int arcY(int baseY, int radiusY, float part) {
        return baseY - Math.round(Mth.sin(part * Mth.PI) * radiusY);
    }
}
