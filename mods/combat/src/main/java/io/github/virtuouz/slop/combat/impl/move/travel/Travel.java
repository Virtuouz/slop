package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Carries a body along its step and turns its blows toward its look. A creature goes as its step
 * says, through whoever stands there. A player's step also stops at ledges and before others, see
 * {@link Stride} and {@link Walk}.
 */
public final class Travel {
    /** So many blocks further in a tick than its speed explains, and a body was put there. */
    private static final double LEAP = 2;

    private Travel() {}

    public static Stand stand(LivingEntity body) {
        return new Stand(body.position(), body.getYRot(), body.getXRot());
    }

    /**
     * Where a body in a move is and which way its steps go: along the facing of the move, not where
     * the body looks by now.
     *
     * @param last as the last tick left it
     */
    public static Stand standing(LivingEntity body, Stand last) {
        return new Stand(body.position(), last.yaw(), last.pitch());
    }

    /**
     * Moves the body for one tick and says what came of it. If it was put somewhere else since the
     * last one, the tick begins there: a blade never passes over what lies in between.
     */
    public static Footing move(LivingEntity body, Run run, Stand last, long tick) {
        Stand before = leapt(body, last) ? standing(body, last) : last;
        if (body instanceof ServerPlayer player) {
            Walk.of(player).go(run, before, tick);
        } else {
            Vec3 wanted = wanted(run, before, tick);
            if (wanted.lengthSqr() > 0) {
                body.move(MoverType.SELF, wanted);
            }
        }
        Stand look =
                turned(
                        run,
                        before,
                        new Stand(body.position(), body.getYRot(), body.getXRot()),
                        tick);
        Footing footing = new Footing(tick, before, look, body.onGround());
        Sync.stood(body, run, footing);
        return footing;
    }

    /** Whether a body got further since the last tick than it can have moved. */
    public static boolean leapt(LivingEntity body, Stand last) {
        double speed = body.getRootVehicle().getKnownMovement().length();
        return body.position().distanceTo(last.feet()) > speed + LEAP;
    }

    /** Which way the step goes in this tick, in the world and before anything stops it. */
    public static Vec3 wanted(Run run, Stand before, long tick) {
        Vec3 part = run.stepped(tick).subtract(run.stepped(since(run, tick)));
        return level(part, before.yaw());
    }

    /**
     * From when on a tick moves the body. A node that began in the middle of the last tick has
     * moved nothing yet: that tick went by the node before. This one makes up for it, or a phrase
     * would lose a bit of each step.
     */
    static double since(Run run, long tick) {
        return run.start() > tick - 2 ? run.start() : tick - 1;
    }

    /** A step in the world. It doesn't follow the look up and down. */
    static Vec3 level(Vec3 step, double yaw) {
        return new Stand(Vec3.ZERO, yaw, 0).world(new Vector3d(step.x, step.y, step.z), 0, 0);
    }

    /** Toward where the body looks, as far as the move lets it turn in this tick. */
    public static Stand turned(Run run, Stand before, Stand wanted, long tick) {
        double at = run.tick(tick - 1);
        // The tick of a take-off still begins before it, but the way was looked at already.
        boolean leaps = Stride.leaps(run, tick);
        double most =
                run.part().turn().stream()
                        .filter(turn -> !leaps && at >= turn.first() && at < turn.end())
                        .mapToDouble(Graph.Turn::degrees)
                        .max()
                        .orElse(0);
        double yaw = Mth.wrapDegrees(wanted.yaw() - before.yaw());
        double pitch = wanted.pitch() - before.pitch();
        return new Stand(
                wanted.feet(),
                before.yaw() + Math.clamp(yaw, -most, most),
                before.pitch() + Math.clamp(pitch, -most, most));
    }
}
