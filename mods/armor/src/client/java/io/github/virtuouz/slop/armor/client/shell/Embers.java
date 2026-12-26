package io.github.virtuouz.slop.armor.client.shell;

import io.github.virtuouz.slop.core.api.look.Breath;
import io.github.virtuouz.slop.core.client.look.LookClock;
import net.minecraft.util.FastColor;

/** The tint of what glows like coal on armor. It cools to a dark red and never goes out. */
final class Embers {
    private static final float RED = 0.5F;
    private static final float OTHERS = 0.22F;
    // Two wearers don't breathe as one.
    private static final int APART = 977;

    private static double now;

    private Embers() {}

    /**
     * Before the armor of one wearer is drawn.
     *
     * @param wearer any number of its own
     */
    static void of(int wearer) {
        now = LookClock.millis() + (double) wearer * APART;
    }

    static int color(float later) {
        float hot = Breath.at(now, later);
        float others = OTHERS + (1 - OTHERS) * hot;
        return FastColor.ARGB32.colorFromFloat(1, RED + (1 - RED) * hot, others, others);
    }
}
