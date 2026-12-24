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
 * @param tilt how far a sweep falls, in degrees to each side of level; negative if it rises
 * @param heavy whether the whole body is behind it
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
        double reach,
        boolean heavy) {
    /** How far back a swing that wasn't held ready starts. */
    private static final double FROM_REST = 0.4;

    /** How far a sweep's tip trails in one's own view, in degrees. */
    private static final double LAG = 36;

    /** How far a chop's blade leans across one's own view, in degrees. */
    private static final double SLANT = 26;

    /** A heavy chop comes down further across. */
    private static final double HEAVY_SLANT = 44;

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
        // Each attack of a combo cuts its own way, so that they can be told apart: a heavy one
        // falls from high up, a backhand rises, a narrow one falls on the slant and the rest are
        // level.
        boolean narrow = attack.shape() instanceof Arc arc && arc.angle() <= 70;
        double tilt =
                hint.tilt()
                        .map(t -> t / 2)
                        .orElse(heavy ? 42.0 : side < 0 ? -24.0 : narrow ? 36.0 : 4.0);
        return Optional.of(
                new SwingPose(
                        style.get(),
                        side,
                        length,
                        attack.hitTick(length),
                        half,
                        tilt,
                        weight,
                        reach,
                        heavy));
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
        return Math.min(1 + 3 * weight, (length - hit) * 0.35);
    }

    /** The {@code ready} of a weapon held {@code part} of the way back. */
    public static double back(double part) {
        return FROM_REST + (1 - FROM_REST) * part;
    }

    /**
     * The pose {@code t} ticks after the swing began.
     *
     * @param ready how far back the weapon was already held, 0 to 1
     */
    public Frame at(double t, double ready) {
        if (heavy && t < hit) {
            return heave(Math.max(0, t), ready);
        }
        double windUp = hit - strike();
        double held = hit + hold();
        // The hit comes early, so the weight is in what follows it.
        double followed =
                Math.min(length, held + Math.max(1.5, (length - held) * (0.4 + 0.2 * weight)));
        double start = Math.max(FROM_REST, ready);
        double way;
        if (ready > 0 && t < hit) {
            // Held back already: nothing but the strike, faster and faster.
            double u = hit <= 0 ? 1 : t / hit;
            way = -start * (1 - u * u);
        } else if (t < windUp) {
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

    /** How far back a held key draws a heavy attack: the rest is its last heave. */
    private double drawn() {
        return 0.75 - 0.2 * weight;
    }

    /** As far back as a heavy attack goes, the further the heavier the weapon is. */
    private double peak() {
        return 1.05 + 0.15 * weight;
    }

    /**
     * A heavy attack up to its hit: on from where it was held into a last heave, higher than it
     * could be held, and straight out of it into the strike. Nothing stands still on the way.
     */
    private Frame heave(double t, double ready) {
        double strike = Math.min(hit, Math.clamp(hit * 0.35, 1.5, 3.0));
        double rise = hit - strike;
        double start = ready > 0 ? drawn() : FROM_REST;
        double way;
        double lifted;
        if (t < rise) {
            double u = t / rise;
            // Slower towards the top, but still going when it turns.
            lifted = u * (1.3 - 0.3 * u);
            way = -(start + (peak() - start) * lifted);
        } else {
            double u = (t - rise) / strike;
            // Already moving as it turns, and fastest at the hit.
            double left = 1 - 0.5 * u - 0.5 * u * u;
            lifted = left;
            way = -peak() * left;
        }
        double in = ready > 0 ? 1 : Math.clamp(t / Math.clamp(hit * 0.6, 0.25, 2.5), 0.0, 1.0);
        return lift(wound(way, in), lifted * (0.5 + 0.5 * weight));
    }

    /** The whole of a heave raises the weapon, the arm and the chest, by {@code how} much. */
    private Frame lift(Frame frame, double how) {
        return new Frame(
                frame.hand().add(side * 0.05 * how, 0.13 * how, -0.04 * how),
                raised(frame.blade(), 12 * how),
                frame.face(),
                raised(frame.arm(), 30 * how),
                raised(frame.tool(), 24 * how),
                frame.toolFace(),
                frame.twist(),
                frame.lean() - 9 * how,
                frame.weight());
    }

    /** The direction turned {@code degrees} further up, but never over the head and back. */
    private static Vec3 raised(Vec3 direction, double degrees) {
        double up = Math.toDegrees(Math.asin(Math.clamp(direction.y, -1.0, 1.0)));
        double azimuth = Math.toDegrees(Math.atan2(direction.x, direction.z));
        return direction(azimuth, Math.min(Math.max(up, 88), up + degrees));
    }

    /** The weapon held ready for this attack, {@code part} of the way back. */
    public Frame ready(double part) {
        double way = heavy ? FROM_REST + (drawn() - FROM_REST) * part : back(part);
        return wound(-way, Math.clamp(part * 2.5, 0.0, 1.0));
    }

    private Frame wound(double way, double show) {
        return switch (style) {
            case OVERHEAD -> chop(way, show, 0);
            case SLAM -> chop(way, show, 30);
            case THRUST -> thrust(way, show);
            default -> sweep(way, show);
        };
    }

    /** How far the body bends in: fully from the hit on, and a little back before it. */
    private static double lean(double most, double way) {
        return most * (way < 0 ? 1 + 1.35 * way : 1);
    }

    private Frame sweep(double way, double show) {
        // Wound further back the heavier the weapon is.
        double wide = half + (way < 0 ? 20 * weight + (tilt > 30 ? 10 : 0) : 0);
        double azimuth = -side * way * wide;
        Vec3 tool = swept(way, azimuth);
        double up = height(way);
        double seen = Math.clamp(azimuth, -80, 80);
        double turn = Math.toRadians(seen);
        // At the hit a falling cut's blade stands steeper in one's own view than a level one's,
        // and a rising one's lies flat.
        double back = Math.max(0, -way);
        // It starts no lower than can be seen above the hotbar, and a heavy one stands more upright
        // as it cuts.
        double rise =
                Math.clamp(up * 0.9 + 16 + 0.9 * tilt + (heavy ? 18 * (1 - back) : 0), -12, 88);
        // In one's own view the tip trails the hand, so that the blade lies across the view as it
        // cuts, and at the hit its tip is in the middle.
        // Held back, it stays far enough in front to be seen.
        double most = way < 0 ? 58 : 78;
        Vec3 blade = direction(Math.clamp(azimuth * 0.55 + side * LAG, -most, most), rise);
        double trail = direction(side * LAG, rise).x * Frame.BLADE;
        Vec3 hand =
                new Vec3(
                        0.5 * Math.sin(turn) - trail,
                        Math.max(-0.38, -0.34 + 0.005 * up - 0.0022 * tilt)
                                - (heavy ? 0.05 * (1 - back) : 0),
                        0.6
                                + 0.12 * reach
                                + 0.12 * Math.cos(turn)
                                + 0.14 * back
                                + (heavy ? 0.1 * (1 - back) : 0));
        // The flat side faces up and back at the player, so that the edge leads.
        Vec3 face = new Vec3(0, 0.75, -0.65);
        // Only a spin takes the arm all the way around.
        double reached =
                style == Style.SPIN
                        ? azimuth
                        : Math.clamp(azimuth * (0.72 + 0.25 * reach), -100, 110);
        Vec3 arm = direction(reached, -4 + up * 1.3 - Math.clamp(0.8 * tilt, -22, 28));
        // The edge leads: the flat side is square to the way the blade is moving.
        Vec3 moving =
                swept(way + 0.05, -side * (way + 0.05) * wide)
                        .subtract(swept(way - 0.05, -side * (way - 0.05) * wide));
        // The wrist rolls it a little past that, so that others don't see it as a line.
        Vec3 square = tool.cross(moving).normalize();
        Vec3 flat = square.scale(Math.signum(square.y)).add(0.7, 0, 0).normalize();
        // A heavy swing takes the shoulders through with it.
        double twist = azimuth * 0.45 - (heavy ? side * 20 * (1 + Math.min(0, way)) : 0);
        double bend = heavy ? 26 : tilt < 0 ? -9 : Math.clamp(tilt * 0.4, 2, 14);
        return new Frame(hand, blade, face, arm, tool, flat, twist, lean(bend, way), show);
    }

    /** How high a sweep's path is, in degrees from where it hits. */
    private double height(double way) {
        double up = -way * (tilt + Math.copySign(8 * weight, tilt));
        // A heavy weapon ends low.
        return heavy ? up - 22 * Math.max(0, way) : up;
    }

    /** Where others see a sweep's blade point. */
    private Vec3 swept(double way, double azimuth) {
        return direction(azimuth * 1.1, height(way) + 4 - 0.8 * tilt);
    }

    private Frame chop(double way, double show, double further) {
        double back = Math.max(0, -way);
        double down = Math.max(0, way);
        double up = way < 0 ? back * (100 + 30 * weight) : -down * (45 + further);
        double azimuth = side * back * 14;
        // In view, the blade never goes back over the head: the wind-up has to stay visible.
        double seen = Math.clamp(up * 0.55 + 22, -48, 82);
        // Slanted across the view, or a blade that comes down ahead would be seen end-on. At the
        // hit the hand is beside the middle and the tip in it.
        double slant = heavy ? HEAVY_SLANT : SLANT;
        Vec3 blade = direction(side * (-slant + (slant + 12) * back), seen);
        double beside = -direction(-slant, 22).x * Frame.BLADE;
        Vec3 hand =
                new Vec3(
                        side * (beside + 0.2 * back),
                        -0.36
                                + 0.16 * back
                                - (0.14 + 0.003 * further) * down
                                - (heavy ? 0.07 * (1 - back) : 0),
                        0.74 + 0.08 * back + 0.06 * down);
        Vec3 face = new Vec3(side * 0.45, 0.2, -0.87);
        // A heavy chop ends with the arm low, the body over it.
        double low = heavy ? 24 * (1 - back) : 0;
        Vec3 arm = direction(azimuth, Math.clamp(up * 1.15 - 6 - low, -68, 152));
        Vec3 tool = direction(azimuth, up + 24);
        double twist = side * back * 14 - (heavy ? side * 14 * (1 - back) : 0);
        return new Frame(
                hand,
                blade,
                face,
                arm,
                tool,
                new Vec3(1, 0, 0),
                twist,
                lean(heavy ? 32 : 13, way),
                show);
    }

    private Frame thrust(double way, double show) {
        // Drawn back first, fully out at the hit, then a little back again.
        double out = way < 0 ? 1 + Math.max(way, -1.05) * 1.5 : 1 - 0.3 * way;
        double forward = Math.max(0, out);
        double drawn = 1 - forward;
        Vec3 hand =
                new Vec3(
                        0.5 * drawn,
                        -0.34 + (heavy ? -0.02 : 0.08) * forward + 0.05 * Math.min(0, out),
                        0.55 + (0.42 + 0.1 * reach + (heavy ? 0.14 : 0)) * out);
        // Level and flat on to the enemy, turned a little up so that its length shows.
        Vec3 blade = direction(-8 * drawn * side, 24 + 4 * drawn);
        Vec3 face = new Vec3(0.55, 0.65, -0.5);
        // Pulled back past the hip, then level from the shoulder; a heavy one goes in low.
        Vec3 arm =
                direction(
                        20 * drawn * side,
                        -88 + 88 * forward + 110 * Math.min(0, out) - (heavy ? 22 * forward : 0));
        Vec3 tool = direction(0, heavy ? -8 : 2);
        return new Frame(
                hand,
                blade,
                face,
                arm,
                tool,
                new Vec3(1, 0.4, 0),
                45 * drawn - (heavy ? 34 : 18) * forward,
                lean(heavy ? 26 : 8, way),
                show);
    }
}
