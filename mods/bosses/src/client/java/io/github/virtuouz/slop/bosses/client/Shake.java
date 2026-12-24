package io.github.virtuouz.slop.bosses.client;

import net.minecraft.client.Minecraft;

/** The shaking of the view that bosses ask for. */
public final class Shake {
    // In degrees, at full strength.
    private static final float MOST = 2.5F;

    private static float strength;
    private static int length = 1;
    private static long until;

    private Shake() {}

    public static void start(float from0To1, int ticks) {
        var level = Minecraft.getInstance().level;
        if (level == null || ticks <= 0 || !ClientSettings.get().cameraShake()) {
            return;
        }
        // A weaker shake doesn't cut a stronger one short.
        if (from0To1 >= left(0) / length * strength) {
            strength = Math.min(from0To1, 1);
            length = ticks;
            until = level.getGameTime() + ticks;
        }
    }

    private static float left(float partialTick) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return 0;
        }
        float left = until - level.getGameTime() - partialTick;
        return left <= 0 || left > length ? 0 : left;
    }

    /** How far the view is pitched now, in degrees. */
    public static float degrees(float partialTick) {
        float left = left(partialTick);
        return left == 0 ? 0 : MOST * strength * left / length * (float) Math.sin(left * 2.6F);
    }
}
