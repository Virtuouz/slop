package io.github.virtuouz.slop.core.client.look;

import net.minecraft.client.Minecraft;

/**
 * The time for everything that moves by itself in a look: fire, embers, light. It is the game's
 * own, so it stands still while the game is paused or its ticks are frozen, and runs slower for
 * players who turned the game's flashes off.
 */
public final class LookClock {
    private static final double TICK = 50;
    private static final double CALM = 0.5;

    private LookClock() {}

    /** Milliseconds of the game, or 0 without a world. */
    public static double millis() {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) {
            return 0;
        }
        double ticks =
                game.level.getGameTime() + game.getTimer().getGameTimeDeltaPartialTick(false);
        return ticks * TICK * (game.options.hideLightningFlash().get() ? CALM : 1);
    }
}
