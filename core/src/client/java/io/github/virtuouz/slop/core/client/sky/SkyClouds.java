package io.github.virtuouz.slop.core.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * The clouds fade away while a break in the sky is there to be seen and come back once it is gone.
 * The game's clouds and Sodium's are both drawn through the shader colour, so only that is touched,
 * and only while they are drawn.
 */
public final class SkyClouds {
    // In ticks: as long as the cracks take, which is twice as long with flashes off.
    private static final float OUT = 30;
    private static final float BACK = 40;

    // 0 the clouds as ever, 1 none; now and a tick ago.
    private static float hidden;
    private static float before;
    // What the shader colour's opacity is multiplied by, other than 1 only while clouds are drawn.
    private static float opacity = 1;

    private SkyClouds() {}

    /** Once a tick. */
    public static void tick(boolean broken, boolean soft) {
        before = hidden;
        hidden = Mth.clamp(hidden + (broken ? 1 / (soft ? 2 * OUT : OUT) : -1 / BACK), 0, 1);
    }

    /** At once, for another world. */
    public static void reset() {
        hidden = 0;
        before = 0;
    }

    /** The game is about to draw its clouds. */
    public static void start() {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float share =
                Math.max(
                        SceneSkies.opacity(),
                        (float) Mth.smoothstep(Mth.lerp(partialTick, before, hidden)));
        if (share > 0) {
            opacity = 1 - share;
            // The game's own clouds don't set it, Sodium's do: either way it passes through below.
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /** They are drawn. */
    public static void end() {
        if (opacity < 1) {
            opacity = 1;
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /** The opacity the shader colour is to have. */
    public static float opacity(float asked) {
        return asked * opacity;
    }
}
