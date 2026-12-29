package io.github.virtuouz.slop.core.client.fx;

import io.github.virtuouz.slop.core.impl.fx.Lens;
import io.github.virtuouz.slop.core.impl.fx.Trail;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A place in the world and which way it is turned. Its own directions are left (x), up (y) and
 * forward (z).
 */
public record Frame(Vec3 at, Quaternionf turn) {
    public static Frame of(Vec3 at, float yaw) {
        return new Frame(at, new Quaternionf().rotationY(-yaw * ((float) Math.PI / 180)));
    }

    /** A point given in its own directions, in the world. */
    public Vec3 point(float left, float up, float forward) {
        Vector3f p = turn.transform(new Vector3f(left, up, forward));
        return at.add(p.x, p.y, p.z);
    }

    public Vec3 point(Vector3f own) {
        return point(own.x, own.y, own.z);
    }

    Lens lens(Vec3 eye, float depth, float radius) {
        Vector3f local = eye.subtract(at).toVector3f();
        return new Lens(turn.transformInverse(local), depth, radius);
    }

    /** Moved and turned in its own directions. Degrees. */
    public Frame moved(float[] offset, float[] turned, float scale) {
        Vec3 to = point(offset[0] * scale, offset[1] * scale, offset[2] * scale);
        if (turned[0] == 0 && turned[1] == 0 && turned[2] == 0) {
            return new Frame(to, turn);
        }
        float rad = (float) Math.PI / 180;
        return new Frame(
                to,
                new Quaternionf(turn)
                        .rotateY(-turned[1] * rad)
                        .rotateX(turned[0] * rad)
                        .rotateZ(turned[2] * rad));
    }

    /**
     * Between this and another, for what follows a moving thing a little late. A share below 0 goes
     * on past this one, away from the other.
     */
    public Frame towards(Frame other, float share) {
        return new Frame(
                at.lerp(other.at, share),
                new Quaternionf(turn).slerp(other.turn, share).normalize());
    }

    /** What remembers where a layer hung, for parts of it that follow late. */
    public static Trail<Frame> trail() {
        // Faster than this in one tick is no movement that anything could trail after.
        return new Trail<>(
                TRAIL_TICKS, Frame::towards, (one, other) -> one.at.distanceToSqr(other.at) > 36);
    }

    private static final int TRAIL_TICKS = 72;

    /**
     * Turned about the upright so that its flat side looks more at the eye: by this share of the
     * way. Whichever side is nearer turns.
     */
    public Frame facing(Vec3 eye, float share) {
        if (share <= 0) {
            return this;
        }
        Vector3f forward = turn.transform(new Vector3f(0, 0, 1));
        double own = Math.atan2(forward.x, forward.z);
        double wanted = Math.atan2(eye.x - at.x, eye.z - at.z);
        double by = wanted - own;
        by -= Math.PI * 2 * Math.floor((by + Math.PI) / (Math.PI * 2));
        if (by > Math.PI / 2) {
            by -= Math.PI;
        } else if (by < -Math.PI / 2) {
            by += Math.PI;
        }
        return new Frame(at, new Quaternionf().rotationY((float) by * share).mul(turn));
    }
}
