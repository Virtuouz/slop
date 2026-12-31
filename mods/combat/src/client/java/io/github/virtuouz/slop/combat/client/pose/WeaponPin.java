package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.pose.Leftover;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Keep the implement in the world while the shoulders and sliding grips keep moving. */
record WeaponPin(double at, double ticks, double release) {
    static WeaponPin parse(JsonObject json) {
        if (!Set.of("at", "ticks", "release").containsAll(json.keySet()))
            throw new IllegalArgumentException("expected at, ticks and release in pin");
        return new WeaponPin(
                json.has("at") ? number(json, "at") : -1,
                number(json, "ticks"),
                number(json, "release"));
    }

    private static double number(JsonObject json, String key) {
        var field = json.getAsJsonPrimitive(key);
        if (field != null && field.isNumber()) {
            double value = field.getAsDouble();
            if (Double.isFinite(value) && (value > 0 || key.equals("at") && value == 0))
                return value;
        }
        throw new IllegalArgumentException("bad pin " + key);
    }

    float weight(double elapsed, int impact, double stop) {
        double duration = ticks * impact * stop;
        if (elapsed < 0 || duration <= 0) return 0;
        return (float) Leftover.place(Math.clamp((elapsed - duration) / release, 0, 1));
    }

    // A clock correction can move the run's start during release. Keep the original anchor.
    static boolean same(@Nullable Visit was, @Nullable Visit now, double start, double corrected) {
        return was == null ? now == null && start == corrected : was.equals(now);
    }

    record Contact(Run run, double time, int impact, @Nullable Stand stand, @Nullable Visit visit) {
        boolean matches(Run current, @Nullable Visit latest) {
            return run.action() == current.action()
                    && run.node().equals(current.node())
                    && same(visit, latest, run.start(), current.start());
        }

        Stance.Hand anchor(
                Stance.Hand hand, Vec3 origin, Matrix4f back, float slide, float weight) {
            Vec3 grip = run.world("main", Vec3.ZERO, stand, time);
            Vec3 along = run.world("main", new Vec3(0, 0, 1), stand, time).subtract(grip);
            Vec3 edge = run.world("main", new Vec3(0, 1, 0), stand, time).subtract(grip);
            Vector3f fist =
                    back.transformPosition(
                            grip.add(along.scale(slide)).subtract(origin).toVector3f());
            Quaternionf turn =
                    Stance.turned(
                            back.transformDirection(along.toVector3f()),
                            back.transformDirection(edge.toVector3f()));
            return hand.holding(
                    fist.lerp(hand.fist(), 1 - weight), turn.slerp(hand.weapon(), 1 - weight));
        }
    }

    @Nullable
    Contact current(Player player, Seen seen, Run run, double time, @Nullable Contact last) {
        Visit visit = ClientRuns.visit(player);
        if (last != null && !last.matches(run, visit)) last = null;
        if (at >= 0 && last == null) {
            double phase = at - run.part().from();
            if (phase < run.tick(run.start()) || phase > run.part().ticks()) return null;
            double hit = run.time(phase);
            if (time < hit) return null;
            last =
                    new Contact(
                            run,
                            hit,
                            GroundContact.impact(player, run, Graph.Side.MAIN, false),
                            null,
                            visit);
        }
        // Save the stand once the contact is in the past, before Seen evicts it.
        if (last != null && last.stand == null && time >= last.time)
            return new Contact(last.run, last.time, last.impact, seen.stand(last.time), last.visit);
        return last;
    }

    float amount(Contact contact, double time) {
        return weight(time - contact.time, contact.impact, ClientSettings.get().stop());
    }

    // Rebuild the offset on the final shaft. Blending two fists independently cuts the corner.
    static Stance grip(Stance pose, Support support, double tick, boolean mirrored) {
        var sockets = support.art().sockets();
        var main = sockets.get(Graph.Side.MAIN);
        var off = sockets.get(Graph.Side.OFF);
        if (main == null || off == null || !off.track().equals("main")) return pose;
        var delta = new Vector3d(off.offset().at(tick).place()).sub(main.offset().at(tick).place());
        Vector3f local =
                new Vector3f(
                        (float) (mirrored ? -delta.x : delta.x), (float) delta.y, (float) delta.z);
        return grip(pose, local.mul(16 / .9375f));
    }

    static Stance grip(Stance pose, Vector3f local) {
        var main = pose.main();
        Vector3f fist = main.weapon().transform(new Vector3f(local)).add(main.fist());
        return pose.hands(main, pose.other().holding(fist, main.weapon()));
    }
}
