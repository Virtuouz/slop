package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;
import java.util.Random;

/**
 * A shower of glowing sparks, shed along a line for a while. The whole flight follows from the seed
 * and the age, so every viewer and every frame rate sees the same shower.
 */
public record SparksPlan(
        float length,
        int count,
        int seed,
        float emit,
        float lifetime,
        float speed,
        float drag,
        float gravity,
        float size,
        Curve color,
        Curve ember,
        Curve alpha)
        implements FxKinds.Plan {
    /** Sparks of one layer at level 0. */
    public static final int MOST = 4096;

    /**
     * One spark, in the axes of the attachment.
     *
     * @param birth ticks after the effect began
     * @param along blocks along the line where it is shed
     * @param size half its width in blocks
     */
    public record Spark(
            float birth,
            float life,
            float along,
            float vx,
            float vy,
            float vz,
            float size,
            float phase,
            float spin) {}

    @Override
    public boolean covers() {
        return false;
    }

    static SparksPlan read(FxParams p) throws FxMistake {
        return new SparksPlan(
                p.number("length", 0, 0, 128),
                p.whole("count", 64, 1, MOST),
                p.whole("seed", 71, 0, 65535),
                p.number("emit", 2, 0, 400),
                p.number("lifetime", 20, 1, 400),
                p.number("speed", .38F, 0, 4),
                p.number("drag", .14F, .001F, 1),
                p.number("gravity", .009F, 0, 1),
                p.number("size", 1, 0, 8),
                p.color("color", 0xfff7ed),
                p.color("ember", 0xffbc80),
                p.curve("alpha", 1));
    }

    /** Every spark of the shower. The same for the same file. */
    public Spark[] launch() {
        Random random = new Random(seed);
        Spark[] sparks = new Spark[count];
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            float fast = speed * (.35F + .8F * random.nextFloat());
            sparks[i] =
                    new Spark(
                            emit * random.nextFloat(),
                            lifetime * (.6F + .55F * random.nextFloat()),
                            length * random.nextFloat(),
                            (random.nextFloat() - .5F) * speed * .55F,
                            fast * (float) Math.sin(angle),
                            fast * (float) Math.cos(angle),
                            size * (.18F + .52F * random.nextFloat()),
                            random.nextFloat() * 6.28F,
                            random.nextFloat() * .4F - .2F);
        }
        return sparks;
    }

    /**
     * What a spark's launch speed is multiplied by to give its way after so many ticks. Drag is
     * worked out in one step, so skipped pictures never change the flight.
     */
    public float travel(float ticks) {
        return (float) -Math.expm1(-drag * ticks) / drag;
    }

    /** Blocks it has fallen by then. */
    public float fall(float ticks) {
        return gravity * (ticks - travel(ticks)) / drag;
    }
}
