package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Carries a body along its step and turns its blows toward its look. Enough for a creature on the
 * server; players, their prediction and what holds a step up are still to come here.
 */
public final class Travel {
    private Travel() {}

    public static Stand stand(LivingEntity body) {
        return new Stand(body.position(), body.getYRot(), body.getXRot());
    }

    /** Moves the body for one tick and says what came of it. */
    public static Footing move(LivingEntity body, Run run, Stand before, long tick) {
        Vec3 wanted = wanted(run, before, tick);
        if (wanted.lengthSqr() > 0) {
            body.move(MoverType.SELF, wanted);
        }
        Stand look =
                turned(
                        run,
                        before,
                        new Stand(body.position(), body.getYRot(), body.getXRot()),
                        tick);
        return new Footing(tick, before, look, body.onGround());
    }

    /** Which way the step goes in this tick, in the world and before anything stops it. */
    public static Vec3 wanted(Run run, Stand before, long tick) {
        Vec3 part = run.stepped(tick).subtract(run.stepped(Math.max(tick - 1, run.start())));
        // Level: a step doesn't follow the look up and down.
        Vec3 level =
                new Stand(Vec3.ZERO, before.yaw(), 0)
                        .world(new Vector3d(part.x, part.y, part.z), 0);
        return level;
    }

    /** Toward where the body looks, as far as the move lets it turn in this tick. */
    public static Stand turned(Run run, Stand before, Stand wanted, long tick) {
        double at = run.tick(tick - 1);
        double most =
                run.part().turn().stream()
                        .filter(turn -> at >= turn.first() && at < turn.end())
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
