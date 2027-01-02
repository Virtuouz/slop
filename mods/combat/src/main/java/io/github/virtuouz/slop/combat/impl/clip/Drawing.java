package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Spine;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * One moment of a move as the player model stands in it: the body from the {@link Clip}, fists and
 * weapons from the blade path.
 */
public final class Drawing {
    private static final double SIZE = 0.9375 / 16;

    private Drawing() {}

    /** A place in blocks from the feet, x to the left, y up, z forward, in the model's pixels. */
    public static Vector3f place(Vector3d p, boolean mirrored) {
        double x = mirrored ? -p.x : p.x;
        return new Vector3f((float) (x / SIZE), (float) (24 - p.y / SIZE), (float) (-p.z / SIZE));
    }

    /** One world contact per drawn foot. Never integrate requested travel. */
    public static final class Plant {
        private Support.Span loaded;
        private Vec3 anchor;
        private final Vector3f correction = new Vector3f();
        @Nullable private Vector3f centre;

        /** A late pickup can release from a different knee bend than the authored one. */
        public void solved(Limb leg) {
            if (loaded != null) centre = Stance.foot(leg).sole();
        }

        public int edge() {
            return loaded == null ? 0 : loaded.point().endsWith("_toe") ? -2 : 2;
        }

        /** Step onto a distant pivot and unload it before it can pull the torso off the hands. */
        public Stance.Foot approach(Stance.Foot free, Stance.Foot planted, double tick) {
            if (loaded == null) return planted;
            double margin = Math.min(tick - loaded.from(), loaded.to() - tick);
            return pivot(free, planted, margin);
        }

        static Stance.Foot pivot(Stance.Foot free, Stance.Foot planted, double margin) {
            float end = (float) Math.clamp(1 - margin / .75, 0, 1);
            float excess = Math.clamp((free.sole().distance(planted.sole()) - 3) / 4, 0, 1);
            return planted.mix(free, excess * end * end * (3 - 2 * end));
        }

        public void clear() {
            loaded = null;
            anchor = null;
            correction.zero();
            centre = null;
        }

        /** A brief return to rest between clicks must not unplant a loaded foot. */
        public Stance.Foot keep(
                Vec3 origin, Matrix4f back, Predicate<Vec3> floor, Stance.Foot free) {
            if (anchor == null || anchor.distanceToSqr(origin) > 4 || !floor.test(anchor)) {
                clear();
                return free;
            }
            return new Stance.Foot(
                    back.transformPosition(anchor.subtract(origin).toVector3f()), free.knee());
        }

        public Stance.Foot place(
                Support support,
                String side,
                double tick,
                boolean mirror,
                Stand accepted,
                Vec3 origin,
                Matrix4f back,
                Predicate<Vec3> floor,
                Stance.Foot free) {
            for (var span : support.art().spans()) {
                if (!span.point().startsWith(side) || tick < span.from() || tick >= span.to())
                    continue;
                if (span.mode() == Support.Mode.RELEASE) {
                    if (loaded != null && centre != null) {
                        correction.set(centre).sub(free.sole());
                    }
                    loaded = null;
                    anchor = null;
                    centre = null;
                    double length = Math.min(2, span.to() - span.from());
                    float left = (float) Math.clamp(1 - (tick - span.from()) / length, 0, 1);
                    // Ease out any remaining correction of a free leg before touchdown.
                    double until = span.to() - tick;
                    if (until < 1.5 && span.to() < support.art().root().ticks()) {
                        Vector3d midpoint =
                                support.feet()
                                        .get(side + "_toe")
                                        .at(tick)
                                        .place()
                                        .lerp(
                                                support.feet().get(side + "_heel").at(tick).place(),
                                                .5);
                        if (mirror) midpoint.x = -midpoint.x;
                        var local =
                                back.transformPosition(
                                        accepted.world(midpoint, 0, 0)
                                                .subtract(origin)
                                                .toVector3f());
                        free =
                                new Stance.Foot(
                                        new Vector3f(free.sole())
                                                .lerp(local, (float) (1 - until / 1.5)),
                                        free.knee());
                    }
                    // A shortened stride can leave the released toe grazing the floor
                    // as the foot comes off its old world anchor. Clear the edge first.
                    float lift =
                            support.art().strike().containsKey("haft")
                                    ? (float) Math.min(.65, Math.min(tick - span.from(), until))
                                    : 0;
                    return free.moved(
                            correction.x * left, correction.y * left - lift, correction.z * left);
                }
                var point = support.feet().get(span.point()).at(tick);
                Vector3d p = point.place();
                if (mirror) p.x = -p.x;
                Vec3 at = accepted.world(p, 0, 0);
                // A new step direction can replace the clip underneath a loaded toe.
                boolean continuing =
                        loaded != null
                                && (support.art().strike().containsKey("haft")
                                        || loaded.to() == span.from()
                                                && span.mode() == Support.Mode.PIVOT)
                                && loaded.mode() == Support.Mode.PIVOT
                                && loaded.point().equals(span.point());
                if ((!continuing && loaded != span) || span.mode() == Support.Mode.SLIDE) {
                    anchor = new Vec3(at.x, accepted.feet().y, at.z);
                }
                boolean drawn = support.art().cosmetic().containsKey("world_feet");
                if ((!drawn && anchor.distanceToSqr(accepted.feet()) > 4) || !floor.test(anchor))
                    break;
                loaded = span;
                Vector3f target = back.transformPosition(anchor.subtract(origin).toVector3f());
                correction
                        .set(target)
                        .sub(back.transformPosition(at.subtract(origin).toVector3f()));
                return new Stance.Foot(target, free.knee());
            }
            clear();
            return free;
        }
    }

    /** The packed pelvis is already in blocks. Keep the look and crouch offsets. */
    public static Vector3f place(Support support, Clip clip, double tick, boolean mirrored) {
        return place(support.pelvis().at(tick).place(), mirrored).sub(hips(clip, tick, mirrored));
    }

    private static Vector3f hips(Clip clip, double tick, boolean mirrored) {
        Vector3d at = clip.body().get("hips").at(tick).place();
        // Rig counts sixteen pixels per unit before the player scale. Older clips
        // used block units here and rely on the support correction above.
        if (clip.body().containsKey("waist")) at.mul(16 * SIZE);
        return place(at, mirrored);
    }

    /** The study declares two interchangeable faces in its visual support data. */
    public static boolean halfTurn(@Nullable Support support) {
        return support != null && support.art().cosmetic().containsKey("main_half_turn");
    }

    /** A correction may ease the elbow, never the socket on the implement. */
    public static Stance.Hand place(
            Seen seen,
            Playing.Now now,
            double time,
            @Nullable Support.Socket socket,
            Stance.Hand hand,
            Vec3 origin,
            Matrix4f back) {
        if (socket == null) return hand;
        var at = socket.offset().at(now.tick());
        double sample = now.sample(time);
        Vec3 grip = seen.at(now.run(), socket.track(), vector(at.place()), time, sample);
        Vec3 blade =
                seen.at(
                        now.run(),
                        socket.track(),
                        vector(at.point(new Vec3(0, 0, 1))),
                        time,
                        sample);
        Vec3 flat =
                seen.at(
                        now.run(),
                        socket.track(),
                        vector(at.point(new Vec3(0, 1, 0))),
                        time,
                        sample);
        if (grip == null || blade == null || flat == null) return hand;
        return hand.holding(
                back.transformPosition(grip.subtract(origin).toVector3f()),
                Stance.turned(
                        back.transformDirection(blade.subtract(grip).toVector3f()),
                        back.transformDirection(flat.subtract(grip).toVector3f())));
    }

    private static Vec3 vector(org.joml.Vector3d at) {
        return new Vec3(at.x, at.y, at.z);
    }

    private static Vector3f way(Vector3d v, boolean mirrored) {
        return new Vector3f((float) (mirrored ? -v.x : v.x), (float) -v.y, (float) -v.z);
    }

    /** Signed distance from the painted grip to the main fist, in blocks. */
    public static float slide(@Nullable Track grip, double tick) {
        return grip == null ? 0 : (float) grip.at(tick).place().z;
    }

    // Apply twist after interpolation. Rolling the path keys themselves bends the sweep.
    public static double roll(@Nullable Track roll, double tick) {
        if (roll == null) return 0;
        var turn = roll.at(tick).turn();
        return 2 * Math.atan2(turn.z, turn.w);
    }

    /** How a weapon on a path is turned in the model. */
    public static Quaternionf weapon(Track.Pose at, boolean mirrored) {
        return Stance.turned(
                way(at.turn().transform(new Vector3d(0, 0, 1)), mirrored),
                way(at.turn().transform(new Vector3d(0, 1, 0)), mirrored));
    }

    /**
     * The body as drawn.
     *
     * @param mirrored for a left-handed player
     */
    public static Stance.Solved joints(Clip clip, double tick, boolean mirrored) {
        Vector3f hips = hips(clip, tick, mirrored);
        Quaternionf pelvis = turn(clip, "hips", tick, mirrored);
        Quaternionf chest = turn(clip, "chest", tick, mirrored);
        Bend curve =
                clip.body().containsKey("waist")
                        ? Bend.torso(pelvis, turn(clip, "waist", tick, mirrored), chest)
                        : Stance.waist(pelvis, chest);
        Vector3f neck = Stance.neck(hips, chest, curve);
        // Files have the main hand at the right.
        int side = mirrored ? -1 : 1;
        Limb main = limb(clip, "arm_r", "elbow_r", 4, tick, mirrored);
        if (clip.body().containsKey("wrist_r"))
            main = main.wrist(turn(clip, "wrist_r", tick, mirrored), -side);
        Limb other = balance(clip, tick, mirrored);
        main = at(main, chest.transform(new Vector3f(-5 * side, 2, 0)).add(neck));
        other = at(other, chest.transform(new Vector3f(5 * side, 2, 0)).add(neck));
        Limb mainLeg = limb(clip, "leg_r", "knee_r", 6, tick, mirrored);
        Limb otherLeg = limb(clip, "leg_l", "knee_l", 6, tick, mirrored);
        mainLeg = at(mainLeg, pelvis.transform(new Vector3f(-1.9F * side, 0, 0)).add(hips));
        otherLeg = at(otherLeg, pelvis.transform(new Vector3f(1.9F * side, 0, 0)).add(hips));
        // Legs keep the authored pivots and feet. Fit the intervening torso
        // within the reach of both unchanged hand targets.
        if (clip.turns().offsets() != null) {
            var middle =
                    clip.body().containsKey("waist")
                            ? turn(clip, "waist", tick, mirrored)
                            : new Quaternionf(chest).slerp(pelvis, .5f);
            clip.turns().apply(tick, mirrored, pelvis, middle);
            var angles = clip.turns().angles().at(tick).place();
            var inv = new Quaternionf(chest).conjugate();
            curve =
                    new Bend(
                            0,
                            6,
                            0,
                            null,
                            0,
                            new Spine(
                                    new Quaternionf(inv).mul(middle),
                                    inv.mul(pelvis),
                                    side * (float) angles.y,
                                    side * (float) angles.x));
            Vector3f shift = Stance.neck(hips, chest, curve).sub(neck);
            if (shift.lengthSquared() > 1e-9f) {
                for (int pass = 0; pass < 5; pass++) {
                    reachable(main, -side, shift);
                    reachable(other, side, shift);
                }
                neck.add(shift);
                main = redirect(main, -side, shift);
                other = redirect(other, side, shift);
                hips = chest.transform(curve.move(new Vector3f(0, 12, 0))).add(neck);
            }
        }
        return new Stance.Solved(
                neck,
                chest,
                curve,
                turn(clip, "head", tick, mirrored),
                main,
                other,
                mainLeg,
                otherLeg,
                hips,
                0);
    }

    private static Vector3f chord(float angle, int side) {
        return new Bend(angle, 4, 0).move(new Vector3f(side, 9, 0));
    }

    private static void reachable(Limb arm, int side, Vector3f shift) {
        var reach = arm.point(new Vector3f(side, 9, 0)).sub(arm.at()).sub(shift);
        float length = reach.length();
        if (length > 9.05f) shift.fma((length - 9.05f) / length, reach);
    }

    private static Limb redirect(Limb arm, int side, Vector3f shift) {
        var target = arm.point(new Vector3f(side, 9, 0)).sub(arm.at()).sub(shift);
        float low = 0, high = 3.14f;
        for (int i = 0; i < 15; i++) {
            float mid = (low + high) / 2;
            if (chord(mid, side).lengthSquared() > target.lengthSquared()) low = mid;
            else high = mid;
        }
        float angle = Math.copySign((low + high) / 2, arm.bend().angle());
        var turn =
                new Quaternionf()
                        .rotationTo(arm.turn().transform(chord(angle, side)), target)
                        .mul(arm.turn());
        var result = new Limb(new Vector3f(arm.at()).add(shift), turn, new Bend(angle, 4, 0));
        return arm.bend().wrist() == null
                ? result
                : result.wrist(result.end().conjugate().mul(arm.end()), side);
    }

    public static Stance body(Clip clip, Plan plan, String node, double tick, boolean mirrored) {
        return body(clip, plan.paths().get(node), tick, mirrored);
    }

    public static Stance body(Clip clip, BladePath path, double tick, boolean mirrored) {
        var joints = joints(clip, tick, mirrored);
        int side = mirrored ? -1 : 1;
        Quaternionf none = new Quaternionf();
        Stance drawn =
                new Stance(
                        joints.hips(),
                        turn(clip, "hips", tick, mirrored),
                        joints.chest(),
                        joints.head(),
                        Stance.hand(joints.main(), -side, none),
                        Stance.hand(joints.other(), side, none),
                        Stance.foot(joints.mainLeg()),
                        Stance.foot(joints.otherLeg()),
                        joints.waist().spine() == null
                                ? joints.chest()
                                : turn(clip, "waist", tick, mirrored),
                        joints.waist().spine() == null ? 0 : 1);
        return held(drawn, path, tick, mirrored);
    }

    /** The same body with fists and weapons where the path has them. */
    public static Stance held(Stance body, Plan plan, String node, double tick, boolean mirrored) {
        return held(body, plan.paths().get(node), tick, mirrored);
    }

    private static Stance held(Stance body, BladePath path, double tick, boolean mirrored) {
        Stance.Hand main = onPath(body.main(), path, Graph.Side.MAIN, tick, mirrored);
        Stance.Hand other = onPath(body.other(), path, Graph.Side.OFF, tick, mirrored);
        return body.hands(main, other);
    }

    private static Stance.Hand onPath(
            Stance.Hand hand, BladePath path, Graph.Side side, double tick, boolean mirrored) {
        Track track = path.tracks().get(side.track());
        if (track == null) {
            return hand;
        }
        Track.Pose at = track.at(tick);
        if (side == Graph.Side.MAIN) {
            at.turn().rotateZ(roll(path.tracks().get("main_roll"), tick));
            float slide = slide(path.tracks().get("main_grip"), tick);
            if (slide != 0) at.place().add(at.turn().transform(new Vector3d(0, 0, slide)));
        }
        return hand.holding(place(at.place(), mirrored), weapon(at, mirrored));
    }

    /**
     * The own view as drawn.
     *
     * @return the main hand and the other one, or null if the clip has none
     */
    @Nullable
    public static OwnHold[] own(Clip clip, double tick, boolean mirrored) {
        if (clip.own().isEmpty()) {
            return null;
        }
        return new OwnHold[] {
            own(clip, "hand_r", "elbow_r", tick, mirrored),
            own(clip, "hand_l", "elbow_l", tick, mirrored)
        };
    }

    private static OwnHold own(
            Clip clip, String hand, String elbow, double tick, boolean mirrored) {
        Track.Pose at = clip.own().get(hand).at(tick);
        Vector3f fist = seen(at.place(), mirrored);
        Vector3f from = seen(clip.own().get(elbow).at(tick).place(), mirrored);
        return OwnHold.of(fist, from, seen(at, mirrored));
    }

    /** How a weapon is turned in the own view. */
    public static Quaternionf seen(Track.Pose at, boolean mirrored) {
        return Stance.turned(
                seen(at.turn().transform(new Vector3d(0, 0, 1)), mirrored),
                seen(at.turn().transform(new Vector3d(0, 1, 0)), mirrored));
    }

    /** From the file's axes to those of the own view: x to the right, y up and z back. */
    public static Vector3f seen(Vector3d v, boolean mirrored) {
        return new Vector3f((float) (mirrored ? v.x : -v.x), (float) v.y, (float) -v.z);
    }

    private static Quaternionf turn(Clip clip, String joint, double tick, boolean mirrored) {
        Quaternionf turn = Rig.turn(clip.body().get(joint).at(tick).turn());
        if (mirrored) {
            turn.set(turn.x, -turn.y, -turn.z, turn.w);
        }
        return turn;
    }

    /** A free arm follows its keyed fold, even when the trunk moves to reach the weapon. */
    public static Limb balance(Clip clip, double tick, boolean mirrored) {
        return balance(clip, tick, mirrored, 1);
    }

    public static Limb balance(Clip clip, double tick, boolean mirrored, float aside) {
        Limb arm = limb(clip, "arm_l", "elbow_l", 4, tick, mirrored);
        return clip.body().containsKey("wrist_l")
                ? arm.wrist(turn(clip, "wrist_l", tick, mirrored), mirrored ? -aside : aside)
                : arm;
    }

    private static Limb limb(
            Clip clip, String upper, String hinge, float joint, double tick, boolean mirrored) {
        Quaternionf fold = Rig.turn(clip.body().get(hinge).at(tick).turn());
        float angle = (float) Math.IEEEremainder(2 * Math.atan2(fold.x, fold.w), 2 * Math.PI);
        return new Limb(
                new Vector3f(), turn(clip, upper, tick, mirrored), new Bend(angle, joint, 0));
    }

    private static Limb at(Limb limb, Vector3f root) {
        return new Limb(root, limb.turn(), limb.bend());
    }
}
