package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;
import java.util.Random;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One throw. A piece's path depends only on its launch and the age of the effect. */
public record BurstPlan(
        String texture,
        int count,
        float cone,
        float[] direction,
        float speed,
        float gravity,
        float vertical,
        Curve size,
        int lifetime,
        float spin,
        float aspect,
        float depth,
        Curve color,
        Curve alpha)
        implements FxKinds.Plan {
    public static final int LIMIT = 48;

    @Override
    public boolean covers() {
        // Debris disappears at a distance and cannot carry a warning.
        return false;
    }

    static BurstPlan read(FxParams p) throws FxMistake {
        String texture = p.text("texture", "surface");
        if (!texture.equals("splash")
                && !texture.equals("surface")
                && !texture.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw p.mistake("texture", "surface, splash or a picture like my_pack:effect/dust");
        }
        float[] direction = p.numbers("direction", 0, 1, 0);
        float length = new Vector3f(direction).length();
        if (!Float.isFinite(length) || length == 0) {
            throw p.mistake("direction", "a nonzero direction");
        }
        return new BurstPlan(
                texture,
                p.whole("count", 12, 1, LIMIT),
                p.number("cone", 60, 0, 180),
                direction,
                p.number("speed", .3F, 0, 4),
                p.number("gravity", .04F, -1, 1),
                p.number("vertical", 1, 0, 2),
                p.curve("size", .14F),
                p.whole("lifetime", 16, 1, 200),
                p.number("spin", 18, -360, 360),
                p.number("aspect", 1, .05F, 8),
                p.number("depth", texture.equals("surface") ? .6F : 0, 0, 4),
                p.color("color", 0xffffff),
                p.curve("alpha", 1));
    }

    public int pieces(int level) {
        return level >= 2 ? 0 : (count + level) >> level;
    }

    public record Piece(Vector3f velocity, float scale, float angle, float spin, float u, float v) {
        public Vector3f position(float age, float gravity, Vector3f result) {
            return result.set(velocity).mul(age).add(0, -.5F * gravity * age * age, 0);
        }
    }

    public Piece[] launch(long seed, Quaternionf turn, float strength) {
        Random random = new Random(seed);
        Quaternionf aim =
                new Quaternionf(turn)
                        .mul(
                                new Quaternionf()
                                        .rotationTo(
                                                new Vector3f(0, 1, 0),
                                                new Vector3f(direction).normalize()));
        Piece[] pieces = new Piece[count];
        double spread = 1 - Math.cos(Math.toRadians(cone));
        for (int i = 0; i < count; i++) {
            double y = 1 - random.nextDouble() * spread;
            double r = Math.sqrt(1 - y * y);
            double angle = random.nextDouble() * Math.PI * 2;
            Vector3f velocity =
                    aim.transform(
                            new Vector3f(
                                    (float) (r * Math.cos(angle)),
                                    (float) y,
                                    (float) (r * Math.sin(angle))));
            velocity.y *= vertical;
            velocity.mul(speed * (.55F + .45F * random.nextFloat()) * Math.clamp(strength, 0, 4));
            pieces[i] =
                    new Piece(
                            velocity,
                            .45F + .55F * random.nextFloat(),
                            360 * random.nextFloat(),
                            spin * (.5F + .5F * random.nextFloat()),
                            .75F * random.nextFloat(),
                            .75F * random.nextFloat());
        }
        return pieces;
    }
}
