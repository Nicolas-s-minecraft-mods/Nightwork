package io.github.nicolasgoyon.nightwork.client;

import io.github.nicolasgoyon.nightwork.night.NightMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.MoonPhase;
import net.neoforged.neoforge.client.gui.GuiLayer;

/**
 * The moon on the screen while the player is in bed. A half circle is the path of the moon: the left end is the start of
 * the night, and the right end is the morning. A text gives the real time to the morning.
 */
final class MoonLayer implements GuiLayer {
    private static final int DAY_TICKS = 24000;
    private static final int RADIUS = 50;
    private static final int TOP = 24;
    private static final int DOTS = 40;
    private static final int MOON_SIZE = 16;
    /** The moon is in the middle of its texture. The glow around it has a black background, thus the layer omits it. */
    private static final int TEXTURE_SIZE = 32;
    private static final int TEXTURE_MOON_SIZE = 8;
    private static final float TEXTURE_MOON_START = (TEXTURE_SIZE - TEXTURE_MOON_SIZE) / 2.0F;
    private static final int COLOR_PAST = 0xFFE8E4C8;
    private static final int COLOR_FUTURE = 0xFF5A6080;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    /** The clock is fast when it is faster than two times the normal speed, in clock ticks for each second. */
    private static final double FAST_CLOCK = 40.0;

    private final ClockSpeed speed = new ClockSpeed();

    @Override
    public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !player.isSleeping() || !NightworkClientConfig.SHOW_MOON.get()) {
            return;
        }
        long clock = player.level().getOverworldClockTime();
        double clockSpeed = speed.sample(System.nanoTime(), clock);
        long ticksToMorning = DAY_TICKS - Math.floorMod(clock, (long) DAY_TICKS);
        float progress = Mth.clamp(1.0F - (float) ticksToMorning / NightMath.FULL_NIGHT_TICKS, 0.0F, 1.0F);

        int centerX = graphics.guiWidth() / 2;
        int baseY = TOP + RADIUS;
        for (int i = 0; i <= DOTS; i++) {
            float part = (float) i / DOTS;
            int x = arcX(centerX, part);
            int y = arcY(baseY, part);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, part <= progress ? COLOR_PAST : COLOR_FUTURE);
        }
        graphics.fill(centerX - RADIUS - 4, baseY + 1, centerX + RADIUS + 5, baseY + 2, COLOR_FUTURE);

        MoonPhase phase = player.level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE,
                player.position());
        Identifier texture = Identifier.withDefaultNamespace(
                "textures/environment/celestial/moon/" + phase.getSerializedName() + ".png");
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, arcX(centerX, progress) - MOON_SIZE / 2,
                arcY(baseY, progress) - MOON_SIZE / 2, TEXTURE_MOON_START, TEXTURE_MOON_START, MOON_SIZE, MOON_SIZE,
                TEXTURE_MOON_SIZE, TEXTURE_MOON_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);

        Component text = clockSpeed > FAST_CLOCK
                ? Component.translatable("nightwork.moon.time", Mth.ceil(ticksToMorning / clockSpeed))
                : Component.translatable("nightwork.moon.waiting");
        graphics.centeredText(minecraft.font, text, centerX, baseY + 7, COLOR_TEXT);
    }

    private static int arcX(int centerX, float part) {
        return centerX - Math.round(Mth.cos(part * Mth.PI) * RADIUS);
    }

    private static int arcY(int baseY, float part) {
        return baseY - Math.round(Mth.sin(part * Mth.PI) * RADIUS);
    }
}
