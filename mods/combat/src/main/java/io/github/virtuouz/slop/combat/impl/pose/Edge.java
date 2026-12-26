package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * Which side of a weapon leads. A weapon's picture runs from the grip at the lower left to the tip
 * at the upper right, and what strikes is on its lower right side: a hammer's face, a curved
 * blade's edge.
 *
 * <p>A drawn movement only says where the weapon points. The side that strikes goes ahead where the
 * weapon is fast. In between it is where the hand that holds it has it easy, and it gets from the
 * one to the other as slowly as there is time for. All that is weighed against each other for the
 * whole movement at once, so the hand turns for the next strike while the last one still slows.
 */
public final class Edge {
    // As fast as this, in radians a tick, the way alone says which side leads.
    private static final double FAST = 0.75;
    // Slower than this it says nothing.
    private static final double SLOW = 0.03;
    // A strike begins slowly, but with the right side ahead.
    private static final double BEGINS = 0.65;
    // After a hit it matters this much as during the strike.
    private static final double AFTER = 0.25;
    // How much it counts that the striking side leads, against a wrist at its limits.
    private static final double LEADS = 25;

    private final Weapon weapon;
    private final Around around;

    /**
     * Where the striking side is to point at some time.
     *
     * @param way where the weapon goes, or nothing while it rests
     * @param much how much that counts
     * @param pace how fast that is, 0 to 1
     */
    record Lead(Vector3f way, double much, double pace) {
        static Lead of(Curve blade, List<Way.Started> attacks, double time) {
            double strikes = attacks.getFirst().strike();
            double step = Around.STEP;
            Vector3f way =
                    Around.pointing(blade, time + step / 2)
                            .sub(Around.pointing(blade, time - step / 2))
                            .div((float) step);
            double pace = way.length();
            if (time <= strikes) {
                return pace < SLOW ? new Lead(new Vector3f(), 1, 0) : new Lead(way, 0, 0);
            }
            double much = Math.min(1, pace * pace / FAST / FAST);
            boolean strike = attacks.stream().anyMatch(attack -> attack.strikes(time));
            return new Lead(way, strike ? Math.max(much, BEGINS) : much * AFTER, much);
        }

        /** That as an angle around the blade, from {@code side}. */
        double around(Vector3f side, Vector3f blade) {
            Vector3f across = new Vector3f(blade).cross(side);
            return way.lengthSquared() == 0 ? 0 : Math.atan2(way.dot(across), way.dot(side));
        }
    }

    /** What holds a weapon at some time, see {@link Weapon#arm}. */
    interface Holds {
        Weapon.Arm at(double time);
    }

    /**
     * @param blade where the weapon points
     * @param holds the arm that has it
     * @param stance where its striking side points before
     * @param attacks what the weapon does. What it does before the first strike says nothing
     */
    Edge(Weapon weapon, Curve blade, Holds holds, Vector3f stance, List<Way.Started> attacks) {
        this.weapon = weapon;
        around =
                new Around(
                        blade,
                        stance,
                        (time, at, side, bad) -> {
                            Lead lead = Lead.of(blade, attacks, time);
                            double ahead = lead.around(side, at);
                            double much = lead.much();
                            Weapon.Arm arm = holds.at(time);
                            for (int k = 0; k < Around.SIDES; k++) {
                                double angle = Around.angle(k);
                                double off = Math.cos(angle - ahead);
                                bad[k] = LEADS * much * (1 - off);
                                double hard =
                                        arm.wrist(at, Around.turned(side, at, angle)).hard(90);
                                bad[k] += hard * hard;
                            }
                            return much;
                        });
    }

    /** Turns the weapon of a pose, whose blade is there already, as it is at that time. */
    void write(double time, double[] pose) {
        Vector3f blade = weapon.blade(pose);
        weapon.write(pose, blade, around.at(time, blade));
    }

    /**
     * Where the striking side points, for x to the right, y up and z back.
     *
     * @param flat where the picture's front faces
     */
    public static Vector3f of(Vector3f blade, Vector3f flat) {
        return new Vector3f(blade).cross(flat).normalize();
    }

    /**
     * Poses are mirrored for a left hand, but the picture in it isn't: to lead with the same side,
     * it shows its back.
     */
    static Vector3f inHand(Vector3f flat, int side) {
        return side < 0 ? flat.negate() : flat;
    }

    /**
     * A still pose whose blade points elsewhere than in the pose it comes from keeps the striking
     * side where it was.
     *
     * @param given what the pose says itself
     */
    static void keep(double[] pose, double[] from, Map<Channel, double[]> given) {
        for (Weapon weapon : Weapon.ALL) {
            if (given.containsKey(weapon.blade()) && !given.containsKey(weapon.flat())) {
                Vector3f blade = weapon.blade(pose);
                weapon.write(pose, blade, Weapon.square(weapon.edge(from), blade));
            }
        }
    }
}
