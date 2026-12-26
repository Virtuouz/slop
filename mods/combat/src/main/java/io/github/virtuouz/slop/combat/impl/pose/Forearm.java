package io.github.virtuouz.slop.combat.impl.pose;

import java.util.Map;
import java.util.Optional;
import java.util.function.DoubleFunction;
import org.joml.Vector3f;

/**
 * How an arm in one's own view holds a weapon. A fist is a closed block that can't open its fingers
 * to let a weapon tip forward, so the weapon stays across the forearm, give or take what a wrist
 * does. Where a movement needs it to point elsewhere, the whole arm turns with it.
 *
 * <p>On which side of the weapon the elbow then goes is chosen for the whole movement at once:
 * where the shoulder is, out of sight and away from the eyes, and without whirling around.
 */
final class Forearm {
    /** So far a weapon tilts in the fist from standing square to the forearm, in degrees. */
    static final double TILTS = 28;

    // The last part of that comes ever more slowly.
    private static final double SOFT = 14;
    // Where the shoulder is, as a pose counts.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.75F, 0.04F);
    // How much it counts that the arm comes from the shoulder.
    private static final double HOME = 2;
    // How much it counts that the arm stays out of the way of the eyes.
    private static final double SIGHT = 6;
    // How far behind the main hand the other one is on a shaft, about.
    private static final float BEHIND = 0.35F;
    // With the usual field of view, this is how far up, down and aside one sees.
    private static final double HIGH = 0.7;
    private static final double WIDE = 1.25;

    private final Holder holder;
    private final Around around;

    /**
     * An arm and what it holds.
     *
     * @param x 1 for the main hand's, -1 for the other's
     * @param shaft whether that is the main hand's weapon, further down
     */
    private record Holder(int x, boolean shaft) {
        static Holder of(int x, double[] pose) {
            return new Holder(x, x < 0 && pose[Channel.HOLD.at() + 2] > 0);
        }

        Channel arm() {
            return x > 0 ? Channel.VIEW_ARM : Channel.VIEW_OTHER_ARM;
        }

        Channel weapon() {
            return x > 0 || shaft ? Channel.VIEW_BLADE : Channel.VIEW_OTHER_BLADE;
        }

        Vector3f blade(double[] pose) {
            return Weapon.get(pose, weapon());
        }

        Vector3f hand(double[] pose) {
            int at = (x > 0 || shaft ? Channel.VIEW_HAND : Channel.VIEW_OTHER).at();
            Vector3f hand =
                    new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
            return shaft ? hand.fma(-BEHIND, blade(pose)) : hand;
        }

        void write(double[] pose, Vector3f side) {
            Vector3f along = along(natural(hand(pose), x), blade(pose), side);
            pose[arm().at()] = along.x;
            pose[arm().at() + 1] = along.y;
            pose[arm().at() + 2] = along.z;
        }

        double bad(Vector3f hand, Vector3f blade, Vector3f side) {
            return Forearm.bad(hand, blade, side, x);
        }
    }

    private Forearm(Holder holder, Around around) {
        this.holder = holder;
        this.around = around;
    }

    /**
     * @param x whose arm it is: 1 for the main hand's, -1 for the other's
     * @param curves how the weapons move
     * @param poses the whole pose at some time
     * @param stance the pose before
     * @return nothing if its weapon doesn't move
     */
    static Optional<Forearm> of(
            int x,
            Map<Channel, Curve> curves,
            DoubleFunction<double[]> poses,
            double[] stance) {
        Holder holder = Holder.of(x, stance);
        Curve weapon = curves.get(holder.weapon());
        if (weapon == null) {
            return Optional.empty();
        }
        Vector3f before = Weapon.get(stance, holder.arm());
        return Optional.of(
                new Forearm(
                        holder,
                        new Around(
                                weapon,
                                before,
                                (time, at, side, bad) -> {
                                    Vector3f hand = holder.hand(poses.apply(time));
                                    for (int k = 0; k < bad.length; k++) {
                                        Vector3f one = Around.turned(side, at, Around.angle(k));
                                        bad[k] = holder.bad(hand, at, one);
                                    }
                                    return 1;
                                })));
    }

    /** Turns the arm of a pose whose weapon is there already as it is at that time. */
    void write(double time, double[] pose) {
        holder.write(pose, around.at(time, holder.blade(pose)));
    }

    /** The same for a still pose. */
    static void hold(double[] pose) {
        for (int x = 1; x >= -1; x -= 2) {
            Holder holder = Holder.of(x, pose);
            Vector3f blade = holder.blade(pose);
            Vector3f hand = holder.hand(pose);
            Vector3f side = Weapon.square(natural(hand, x), blade);
            double least = Double.POSITIVE_INFINITY;
            Vector3f best = side;
            for (int k = 0; k < Around.SIDES; k++) {
                Vector3f one = Around.turned(side, blade, Around.angle(k));
                double bad = holder.bad(hand, blade, one);
                if (bad < least) {
                    least = bad;
                    best = one;
                }
            }
            holder.write(pose, best);
        }
    }

    /** From the shoulder to the hand. */
    private static Vector3f natural(Vector3f hand, int side) {
        return new Vector3f(hand)
                .sub(SHOULDER.x * side, SHOULDER.y, SHOULDER.z)
                .normalize();
    }

    /**
     * Where the forearm points.
     *
     * @param natural where it would, were there no weapon
     * @param side on which side of the weapon, across from it
     */
    private static Vector3f along(Vector3f natural, Vector3f blade, Vector3f side) {
        double tilt = tilt(Math.toDegrees(Math.asin(Math.clamp(natural.dot(blade), -1, 1))));
        double angle = Math.toRadians(tilt);
        return new Vector3f(side)
                .mul((float) Math.cos(angle))
                .fma((float) Math.sin(angle), blade);
    }

    /** What is left of a tilt that a fist can't do as far. */
    private static double tilt(double wanted) {
        double free = TILTS - SOFT;
        double over = Math.abs(wanted) - free;
        return over <= 0
                ? wanted
                : Math.signum(wanted) * (free + SOFT * (1 - Math.exp(-over / SOFT)));
    }

    /**
     * An arm as near to a wanted one as the fist allows. Whatever is added to a movement, such as
     * the sway of walking, comes through here.
     */
    static Vector3f held(Vector3f wanted, Vector3f blade) {
        double tilt = Math.toDegrees(Math.asin(Math.clamp(wanted.dot(blade), -1, 1)));
        if (Math.abs(tilt) <= TILTS) {
            return wanted;
        }
        double angle = Math.toRadians(Math.copySign(TILTS, tilt));
        return Weapon.square(wanted, blade)
                .mul((float) Math.cos(angle))
                .fma((float) Math.sin(angle), blade);
    }

    private static double bad(Vector3f hand, Vector3f blade, Vector3f side, int x) {
        Vector3f natural = natural(hand, x);
        Vector3f arm = along(natural, blade, side);
        double bad = HOME * (1 - arm.dot(natural));
        double sight = 0;
        for (int i = 1; i <= 6; i++) {
            Vector3f at = new Vector3f(hand).fma(-0.15F * i, arm);
            // Higher than the hand it is in the way, and near the eyes it is huge.
            double up = Math.max(0, at.y - hand.y);
            double near = Math.max(0, 0.6 - at.length());
            sight += 4 * up * up + 6 * near * near;
        }
        // The far end must be out of sight.
        Vector3f end = new Vector3f(hand).fma(-0.9F, arm);
        if (end.z > 0) {
            double in = Math.min(HIGH * end.z - Math.abs(end.y), WIDE * end.z - Math.abs(end.x));
            sight += 4 * Math.max(0, in + 0.1);
        }
        return bad + SIGHT * sight;
    }
}
