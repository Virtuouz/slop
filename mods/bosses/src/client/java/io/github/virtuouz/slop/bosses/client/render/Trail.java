package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.Glide;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where hair, cloth and loose parts are when they come after the pose of an animation, each on a
 * damped spring. Everything is in the world, in blocks and seconds, so a turn or a stop of the body
 * moves them by itself. It goes in even steps, whatever the frame rate.
 */
final class Trail {
    static final double STEP = 1 / 60.0;

    /** Unseen for longer, in seconds, it begins anew from the animation. */
    private static final double MEMORY = 0.25;

    /** Farther in one frame, in blocks, is no movement but a teleport. */
    private static final double LEAP = 10;

    /** However strong the wind, a chain still tends to where the animation has it. */
    private static final double STRONGEST = 1.5;

    /** At this speed, in blocks a second, loose parts are drawn in half as far as they can be. */
    private static final double RACING = 8;

    /** How near to the ground a loose part may sink by trailing, in blocks. */
    private static final double GROUND = 0.5;

    private static final Glide<Quaterniond> TURNS = Glide.turning();

    /**
     * What the animation says at one moment.
     *
     * @param at for each part where its joint is; first the links of the chains, then what floats
     * @param way for each link where it points, as long as it is
     * @param turn for each floating part how it is turned
     * @param body from where to where each limb goes
     * @param ground the height of the ground, or negative infinity if there is none near
     */
    record Pose(
            Vector3d[] at, Vector3d[] way, Quaterniond[] turn, Vector3d[][] body, double ground) {
        Pose toward(Pose next, double share) {
            Quaterniond[] turned = new Quaterniond[turn.length];
            for (int i = 0; i < turn.length; i++) {
                turned[i] = turn[i].slerp(next.turn[i], share, new Quaterniond());
            }
            Vector3d[][] limbs = new Vector3d[body.length][];
            for (int i = 0; i < limbs.length; i++) {
                limbs[i] = between(body[i], next.body[i], share);
            }
            return new Pose(
                    between(at, next.at, share),
                    between(way, next.way, share),
                    turned,
                    limbs,
                    next.ground);
        }

        private static Vector3d[] between(Vector3d[] from, Vector3d[] to, double share) {
            Vector3d[] all = new Vector3d[from.length];
            for (int i = 0; i < all.length; i++) {
                all[i] = from[i].lerp(to[i], share, new Vector3d());
            }
            return all;
        }
    }

    /**
     * How far a part is off the animation: by a turn in the world, on top of what the links before
     * it turn by, and by a way.
     */
    record Off(Quaterniond turn, Vector3d way) {
        static final Off NONE = new Off(new Quaterniond(), new Vector3d());

        Off toward(Off next, double share) {
            return new Off(
                    turn.slerp(next.turn, share, new Quaterniond()),
                    way.lerp(next.way, share, new Vector3d()));
        }
    }

    private record Link(Trails.Swing swing, double most, boolean first) {}

    /** Of a link where it points and how fast that changes, of a loose part place and tilt. */
    private static final class Motion {
        final Vector3d is = new Vector3d();
        final Vector3d speed = new Vector3d();
        final Vector3d tilt = new Vector3d();
        final Vector3d tiltSpeed = new Vector3d();
    }

    private final List<Link> links = new ArrayList<>();
    private final List<Trails.Floating> loose = new ArrayList<>();
    private final double[] radii;
    private final Motion[] motions;

    private Off[] before = {};
    private Off[] now = {};
    private Pose last;
    private double lastTime;
    // The moment of the last step, and the pose of then.
    private double reached;
    private Pose stepped;

    Trail(Trails trails) {
        for (Trails.Chains kind : trails.chains()) {
            for (List<String> chain : kind.bones()) {
                for (int i = 0; i < chain.size(); i++) {
                    double share = chain.size() == 1 ? 1 : i / (chain.size() - 1.0);
                    double most = kind.first() + (kind.last() - kind.first()) * share;
                    links.add(new Link(kind.swing(), Math.toRadians(most), i == 0));
                }
            }
        }
        for (Trails.Floating kind : trails.floating()) {
            kind.bones().forEach(bone -> loose.add(kind));
        }
        radii = trails.body().stream().mapToDouble(Trails.Limb::radius).toArray();
        motions = new Motion[links.size() + loose.size()];
    }

    /** How far each part is off the animation at this moment. */
    Off[] show(double time, Pose pose) {
        if (last == null
                || time < lastTime
                || time - lastTime > MEMORY
                || leapt(last.at, pose.at)) {
            begin(time, pose);
        }
        while (reached + STEP <= time) {
            reached += STEP;
            Pose next = last.toward(pose, (reached - lastTime) / (time - lastTime));
            before = now;
            now = step(stepped, next);
            stepped = next;
        }
        last = pose;
        lastTime = time;
        // Always one step behind, or it would have to guess ahead.
        double share = (time - reached) / STEP;
        Off[] shown = new Off[now.length];
        for (int i = 0; i < shown.length; i++) {
            shown[i] = before[i].toward(now[i], share);
        }
        return shown;
    }

    private static boolean leapt(Vector3d[] from, Vector3d[] to) {
        return from.length > 0 && from[0].distanceSquared(to[0]) > LEAP * LEAP;
    }

    private void begin(double time, Pose pose) {
        now = new Off[motions.length];
        for (int i = 0; i < motions.length; i++) {
            motions[i] = new Motion();
            motions[i].is.set(i < links.size() ? pose.way[i] : pose.at[i]);
            if (i < links.size()) {
                motions[i].is.normalize();
            }
            now[i] = Off.NONE;
        }
        before = now;
        last = pose;
        stepped = pose;
        lastTime = time;
        reached = time;
    }

    private Off[] step(Pose from, Pose to) {
        Off[] off = new Off[motions.length];
        // How the links before turn the next one, and where that puts its joint.
        Quaterniond carried = new Quaterniond();
        Vector3d joint = new Vector3d();
        for (int i = 0; i < links.size(); i++) {
            if (links.get(i).first) {
                carried.identity();
                joint.set(to.at[i]);
            }
            Quaterniond turn = swing(i, from, to, carried, joint);
            carried.premul(turn);
            joint.add(carried.transform(new Vector3d(to.way[i])));
            off[i] = new Off(turn, new Vector3d());
        }
        for (int i = 0; i < loose.size(); i++) {
            off[links.size() + i] = drift(i, from, to);
        }
        return off;
    }

    /** One link: how far it turns off where the link before it carries it. */
    private Quaterniond swing(int i, Pose from, Pose to, Quaterniond carried, Vector3d joint) {
        Link link = links.get(i);
        Motion motion = motions[i];
        double length = to.way[i].length();
        Vector3d made = carried.transform(new Vector3d(to.way[i])).normalize();
        Vector3d wind = new Vector3d(from.at[i]).sub(to.at[i]).mul(link.swing.air() / STEP);
        wind.div(1 + wind.length() / STRONGEST);
        pull(motion.is, motion.speed, wind.add(made).normalize(), new Vector3d(), link.swing);
        motion.is.normalize();
        // Only what turns it, not what would make it longer.
        motion.speed.fma(-motion.speed.dot(motion.is), motion.is);

        Vector3d turn = turned(new Quaterniond().rotationTo(made, motion.is));
        if (turn.length() > 2 * link.most) {
            turn.normalize(2 * link.most);
            motion.is.set(quaternion(turn).transform(new Vector3d(made)));
            motion.speed.mul(0.5);
        }
        Vector3d shown = quaternion(eased(turn, link.most)).transform(new Vector3d(made));
        Vector3d tip = new Vector3d(joint).fma(length, shown);
        if (keepOut(to, tip, new Vector3d(to.at[i]).add(to.way[i]))) {
            shown.set(tip.sub(joint)).normalize();
            motion.is.set(shown);
            motion.speed.mul(0.8);
        }
        return new Quaterniond().rotationTo(made, shown);
    }

    /** One loose part. */
    private Off drift(int i, Pose from, Pose to) {
        Trails.Floating part = loose.get(i);
        Motion motion = motions[links.size() + i];
        Vector3d made = to.at[links.size() + i];
        Vector3d speed = new Vector3d(made).sub(from.at[links.size() + i]).div(STEP);
        Vector3d home = new Vector3d(made);
        if (radii.length > 0) {
            double race = speed.length() / (speed.length() + RACING);
            home.lerp(nearest(to.body[0], made), part.gather() * race);
        }
        pull(motion.is, motion.speed, home, speed.mul(1 - part.swing().air()), part.swing());
        Vector3d off = new Vector3d(motion.is).sub(made);
        if (off.length() > 2 * part.reach()) {
            off.normalize(2 * part.reach());
            motion.is.set(made).add(off);
        }
        off = eased(off, part.reach());
        off.y = Math.max(off.y, Math.min(0, to.ground + GROUND - made.y));
        Vector3d place = new Vector3d(made).add(off);
        if (keepOut(to, place, made)) {
            off = place.sub(made);
        }

        // It keeps its turn while the body turns under it, and its lower end is left behind.
        double most = Math.toRadians(part.tilt());
        Quaterniond back = from.turn[i].conjugate(new Quaterniond());
        motion.tilt.sub(turned(new Quaterniond(to.turn[i]).mul(back)));
        Vector3d goal = new Vector3d(-off.z, 0, off.x).mul(most / part.reach());
        pull(motion.tilt, motion.tiltSpeed, goal, new Vector3d(), part.swing());
        if (motion.tilt.length() > 2 * most) {
            motion.tilt.normalize(2 * most);
        }
        return new Off(quaternion(eased(motion.tilt, most)), off);
    }

    /** A damped spring, for one step. */
    private static void pull(
            Vector3d is, Vector3d speed, Vector3d to, Vector3d along, Trails.Swing swing) {
        double quick = swing.quick();
        Vector3d push = new Vector3d(to).sub(is).mul(quick * quick);
        push.fma(-2 * swing.damping() * quick, new Vector3d(speed).sub(along));
        speed.fma(STEP, push);
        is.fma(STEP, speed);
    }

    /** Pushes a place out of the body, but no farther out than the animation has it. */
    private boolean keepOut(Pose pose, Vector3d place, Vector3d made) {
        boolean pushed = false;
        for (int i = 0; i < radii.length; i++) {
            Vector3d inside = nearest(pose.body[i], place);
            double far = place.distance(inside);
            if (far < radii[i] && far > 1.0E-6) {
                double least = Math.min(radii[i], made.distance(nearest(pose.body[i], made)));
                if (far < least) {
                    place.sub(inside).mul(least / far).add(inside);
                    pushed = true;
                }
            }
        }
        return pushed;
    }

    private static Vector3d nearest(Vector3d[] line, Vector3d to) {
        Vector3d along = new Vector3d(line[1]).sub(line[0]);
        double length = Math.max(along.lengthSquared(), 1.0E-9);
        double share = Math.clamp(new Vector3d(to).sub(line[0]).dot(along) / length, 0, 1);
        return new Vector3d(line[0]).fma(share, along);
    }

    /** The same way, but the farther, the harder to get on, and never as far as {@code most}. */
    private static Vector3d eased(Vector3d off, double most) {
        double far = off.length();
        return far < 1.0E-9 || most <= 0
                ? new Vector3d()
                : new Vector3d(off).mul(most * Math.tanh(far / most) / far);
    }

    /** A turn as an axis that is as long as the angle. */
    private static Vector3d turned(Quaterniond turn) {
        return TURNS.step(new Quaterniond(), turn);
    }

    private static Quaterniond quaternion(Vector3d turned) {
        return TURNS.add(new Quaterniond(), turned);
    }
}
