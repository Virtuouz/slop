package io.github.virtuouz.slop.combat.impl.pose;

import static io.github.virtuouz.slop.combat.impl.pose.Frame.direction;

import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Circle;
import io.github.virtuouz.slop.combat.api.Line;
import io.github.virtuouz.slop.combat.api.PoseHint;
import io.github.virtuouz.slop.combat.api.PoseHint.Style;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * One swing's movement, made from the attack's own numbers, so that a data pack's moveset looks
 * right without art. The blade is wound back, strikes, passes the enemy exactly at the hit moment,
 * stays there for a moment, follows through and returns.
 *
 * <p>The movement is told by one number, the way: -1 is wound back, 0 is the hit, 1 is the end.
 *
 * @param style which kind of movement
 * @param side 1 for a swing that starts on the main hand's side, -1 for the other
 * @param length how long the swing takes, in ticks
 * @param hit when it hits, in ticks
 * @param half how far a sweep goes to each side, in degrees
 * @param tilt how far a sweep falls, in degrees to each side of level
 * @param weight 0 quick and light, 1 slow to start and hard to stop
 * @param reach 0 for a short weapon held close, 1 for a long one
 */
public record SwingPose(
        Style style,
        int side,
        double length,
        double hit,
        double half,
        double tilt,
        double weight,
        double reach) {
    /** How far back a swing that wasn't held ready starts. */
    private static final double FROM_REST = 0.4;

    /**
     * @param step the attack's place in the light combo, from 0
     * @param length how long the swing takes, in ticks
     * @return empty for the game's own swing: a shape of another mod, or the data asks for it
     */
    public static Optional<SwingPose> of(
            Attack attack, int step, boolean heavy, double length, boolean twoHanded) {
        PoseHint hint = attack.pose();
        Optional<Style> style = hint.style().or(() -> style(attack, heavy));
        if (style.isEmpty() || style.get() == Style.VANILLA) {
            return Optional.empty();
        }
        // The light combo goes there and back. A heavy attack starts on the main hand's side.
        int side =
                hint.from()
                        .map(from -> from == PoseHint.Side.MAIN ? 1 : -1)
                        .orElse(heavy || step % 2 == 0 ? 1 : -1);
        // A swing at the weapon's attack speed: a dagger's 10 ticks, a sword's 12.5, a hammer's 25.
        double base = length / attack.duration();
        double weight =
                hint.weight()
                        .orElse(Math.clamp((base - 10) / 14 + (twoHanded ? 0.3 : 0), 0.0, 1.0));
        double reach = Math.clamp(attack.shape().range() - 2.5, 0.0, 1.0);
        double half =
                style.get() == Style.SPIN
                        ? 180
                        : attack.shape() instanceof Arc arc
                                ? Math.clamp(arc.angle() / 2 + 20, 55.0, 100.0)
                                : 75;
        double tilt = hint.tilt().map(t -> t / 2).orElse(side > 0 ? 20.0 : 12.0);
        return Optional.of(
                new SwingPose(
                        style.get(),
                        side,
                        length,
                        attack.hitAt() * length,
                        half,
                        tilt,
                        weight,
                        reach));
    }

    private static Optional<Style> style(Attack attack, boolean heavy) {
        if (attack.shape() instanceof Line) {
            return Optional.of(Style.THRUST);
        }
        if (attack.shape() instanceof Circle circle) {
            return Optional.of(circle.offset() > 0 ? Style.SLAM : Style.SPIN);
        }
        if (attack.shape() instanceof Arc arc) {
            if (arc.angle() >= 300) {
                return Optional.of(Style.SPIN);
            }
            // A narrow swing is a chop, and a heavy one needn't be quite as narrow to be.
            return Optional.of(arc.angle() <= (heavy ? 100 : 60) ? Style.OVERHEAD : Style.SWEEP);
        }
        return Optional.empty();
    }

    /** How long the strike itself takes: the heavier, the shorter its share of the time to it. */
    private double strike() {
        return Math.min(hit, Math.clamp(hit * (0.5 - 0.2 * weight), 1.5, 5.0));
    }

    /** How long the weapon stays at the hit, which changes nothing about when it hits. */
    private double hold() {
        return Math.min(0.8 + 2 * weight, (length - hit) * 0.35);
    }

    /**
     * The pose {@code t} ticks after the swing began.
     *
     * @param ready how far back the weapon was already held, 0 to 1
     */
    public Frame at(double t, double ready) {
        double windUp = hit - strike();
        double held = hit + hold();
        double followed = Math.min(length, held + Math.max(1.5, (length - held) * 0.35));
        double start = Math.max(FROM_REST, ready);
        double way;
        if (t < windUp) {
            double u = t / windUp;
            way = -(start + (1 - start) * (1 - (1 - u) * (1 - u)));
        } else if (t < hit) {
            // Faster and faster, until the hit.
            double u = strike() <= 0 ? 1 : (t - windUp) / strike();
            way = -1 + u * u;
        } else if (t < held) {
            way = 0.1 * (t - hit) / hold();
        } else if (t < followed) {
            double u = (t - held) / (followed - held);
            way = 0.1 + 0.9 * (1 - (1 - u) * (1 - u));
        } else {
            // A heavy weapon bounces where it stops.
            double u = Math.min(1, (t - followed) / 4);
            way = 1 - 0.12 * weight * Math.sin(Math.PI * u);
        }
        // Into the movement quickly, and back to rest late.
        double in = ready > 0 ? 1 : Math.clamp(t / Math.clamp(hit * 0.6, 0.25, 2.5), 0.0, 1.0);
        double back = followed + (length - followed) * 0.3;
        double out =
                t <= back && t < length
                        ? 1
                        : Math.clamp((length - t) / Math.max(0.5, length - back), 0.0, 1.0);
        return wound(way, Math.min(in, out));
    }

    /** The weapon held ready for this attack, {@code part} of the way back. */
    public Frame ready(double part) {
        return wound(-(FROM_REST + (1 - FROM_REST) * part), Math.clamp(part * 2.5, 0.0, 1.0));
    }

    private Frame wound(double way, double show) {
        return switch (style) {
            case OVERHEAD -> chop(way, show, 0);
            case SLAM -> chop(way, show, 30);
            case THRUST -> thrust(way, show);
            default -> sweep(way, show);
        };
    }

    private Frame sweep(double way, double show) {
        // Wound further back the heavier the weapon is.
        double wide = half + (way < 0 ? 20 * weight : 0);
        double azimuth = -side * way * wide;
        double up = -way * (tilt + 8 * weight);
        double seen = Math.clamp(azimuth, -80, 80);
        double turn = Math.toRadians(seen);
        Vec3 hand =
                new Vec3(
                        0.52 * Math.sin(turn),
                        -0.36 + 0.004 * up,
                        0.6 + 0.12 * reach + 0.14 * Math.cos(turn));
        Vec3 blade = direction(Math.clamp(azimuth * 0.85, -72, 72), up + 26 - 8 * Math.abs(way));
        // The flat side faces up and back at the player, so that the edge leads.
        Vec3 face = new Vec3(0, 0.75, -0.65);
        // Only a spin takes the arm all the way around.
        double reached = style == Style.SPIN ? azimuth : Math.clamp(azimuth * 0.85, -95, 105);
        Vec3 arm = direction(reached, -16 + up * 0.8);
        Vec3 tool = direction(azimuth * 1.1, up * 0.6 + 4);
        return new Frame(hand, blade, face, arm, tool, new Vec3(0, 1, 0), azimuth * 0.3, show);
    }

    private Frame chop(double way, double show, double further) {
        double back = Math.max(0, -way);
        double down = Math.max(0, way);
        double up = way < 0 ? back * (100 + 30 * weight) : -down * (45 + further);
        double azimuth = side * back * 14;
        // In view, the blade never goes back over the head: the wind-up has to stay visible.
        double seen = Math.clamp(up * 0.62 + 22, -48, 92);
        Vec3 hand =
                new Vec3(
                        side * 0.46 * back,
                        -0.34 + 0.24 * back - (0.16 + 0.003 * further) * down,
                        0.74 - 0.04 * back + 0.06 * down);
        Vec3 blade = direction(azimuth, seen);
        Vec3 face = new Vec3(side * 0.85, 0.15, -0.5);
        Vec3 arm = direction(azimuth, Math.clamp(up * 1.15 - 6, -68, 152));
        Vec3 tool = direction(azimuth, up + 24);
        return new Frame(hand, blade, face, arm, tool, new Vec3(1, 0, 0), side * back * 14, show);
    }

    private Frame thrust(double way, double show) {
        // Drawn back first, fully out at the hit, then a little back again.
        double out = way < 0 ? 1 + way * 1.5 : 1 - 0.3 * way;
        double forward = Math.max(0, out);
        double drawn = 1 - forward;
        Vec3 hand =
                new Vec3(
                        0.5 * drawn,
                        -0.34 + 0.08 * forward + 0.05 * Math.min(0, out),
                        0.55 + (0.42 + 0.1 * reach) * out);
        // Level and flat on to the enemy, turned a little up so that its length shows.
        Vec3 blade = direction(-8 * drawn * side, 16 + 8 * drawn);
        Vec3 face = new Vec3(0.55, 0.65, -0.5);
        Vec3 arm = direction(12 * drawn, -88 + 76 * out);
        Vec3 tool = direction(0, 2);
        return new Frame(
                hand, blade, face, arm, tool, new Vec3(0, 1, 0), 24 * drawn - 10 * forward, show);
    }
}
