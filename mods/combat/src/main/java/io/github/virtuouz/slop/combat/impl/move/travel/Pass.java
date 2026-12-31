package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Looks, as a node with a {@code pass} begins, whether its step can go past whoever stands ahead
 * and end behind them. The server and the player's own game both ask here, so nothing has to be
 * said about it unless they come to see it differently. Ordinary steps need room around the target.
 * A perfect dodge may cross bodies but still stops at terrain.
 */
public final class Pass {
    /** So much room is left to whoever is passed. More than a step leaves before it stops. */
    static final double GAP = 0.15;

    /**
     * A tick's step cuts the corners of the way a little, so a passing body stops only this near to
     * anybody: it never goes into them, and what they were left is still most of {@link #GAP}.
     */
    static final double NEAR = 0.02;

    /** The way is looked at every so many blocks. */
    private static final double PART = 0.1;

    private Pass() {}

    /**
     * The way past the first one ahead, or {@link Run.Passed#NONE} if the step is the node's own:
     * with nobody ahead, somebody one may not hurt or who is too wide, a wall, a drop, water or
     * lava on the way, or no room to stand behind them.
     *
     * @param stand where the body stands, with the facing of the move
     */
    public static Run.Passed find(Run run, Stand stand, LivingEntity body, Crowd crowd, Room room) {
        // A granted pass ignores bodies along the route, including on the approach.
        if (run.perfectDodge()
                && run.part().pass().flatMap(Graph.Pass::beside).isPresent()
                && room instanceof WorldRoom)
            room = new WorldRoom(body, (area, landing) -> List.of());
        return find(run, stand, body.getBoundingBox(), body.maxUpStep(), crowd, room);
    }

    /**
     * The same for any body.
     *
     * @param own its box, where it stands
     * @param up how high a step it climbs, and comes down
     */
    static Run.Passed find(Run run, Stand stand, AABB own, double up, Crowd crowd, Room room) {
        Graph.Pass pass = run.part().pass().orElse(null);
        if (pass == null) {
            return Run.Passed.NONE;
        }
        double half = own.getXsize() / 2;
        Vec3 ahead = Travel.level(new Vec3(0, 0, 1), stand.yaw());
        Vec3 left = Travel.level(new Vec3(1, 0, 0), stand.yaw());
        var beside = run.perfectDodge() ? pass.beside().orElse(null) : null;
        double lane = beside == null ? 0 : beside.lane();
        Crowd.Body first = target(pass, stand, own, crowd, ahead, left, lane);
        if (first == null) return Run.Passed.NONE;
        if (run.perfectDodge()) {
            // Freeze the route at launch. Only the turn after crossing may follow a body.
            Vec3 to = first.box().getCenter().subtract(stand.feet());
            double radius = reach(first.box(), ahead);
            double nearest = to.dot(ahead) - radius;
            double end = nearest + 2 * radius + pass.behind();
            double limit = run.step().getLast().at().horizontalDistance();
            if (end > limit) return Run.Passed.NONE;
            if (beside == null)
                return new Run.Passed(first.id(), List.of(Vec3.ZERO, ahead.scale(end)));
            double side = pass.right() != run.ask().mirrored() ? -1 : 1;
            Vec3 across = left.scale(to.dot(left) + side * beside.offset());
            Vec3 middle = ahead.scale(to.dot(ahead)).add(across);
            Vec3 finish = ahead.scale(end).add(across);
            List<Vec3> way = List.of(Vec3.ZERO, middle, finish);
            if (middle.length() + finish.distanceTo(middle) > limit
                    || !free(way, stand.feet(), up, room)) return Run.Passed.NONE;
            return new Run.Passed(first.id(), way);
        }
        boolean right = pass.right() != run.ask().mirrored();
        for (int side : right ? new int[] {-1, 1} : new int[] {1, -1}) {
            List<Vec3> way = around(first.box(), stand.feet(), ahead, left, half, pass, side);
            if (free(way, stand.feet(), up, room)) {
                return new Run.Passed(first.id(), way);
            }
        }
        return Run.Passed.NONE;
    }

    /** The fighter is on the right of a target left of the line of sight. */
    public static StepWay nearer(Graph.Pass pass, LivingEntity body, Crowd crowd, StepWay last) {
        Stand stand = Travel.stand(body);
        Vec3 ahead = Travel.level(new Vec3(0, 0, 1), stand.yaw());
        Vec3 left = Travel.level(new Vec3(1, 0, 0), stand.yaw());
        double lane = pass.beside().orElseThrow().lane();
        var first = target(pass, stand, body.getBoundingBox(), crowd, ahead, left, lane);
        if (first == null) return StepWay.RIGHT;
        double offset = first.box().getCenter().subtract(stand.feet()).dot(left);
        if (Math.abs(offset) <= 1.0 / 16) return last;
        return offset > 0 ? StepWay.RIGHT : StepWay.LEFT;
    }

    private static @Nullable Crowd.Body target(
            Graph.Pass pass,
            Stand stand,
            AABB own,
            Crowd crowd,
            Vec3 ahead,
            Vec3 left,
            double lane) {
        double half = own.getXsize() / 2;
        double far = pass.reach() + pass.wide() + lane + 1;
        Crowd.Body first = null;
        double nearest = Double.MAX_VALUE;
        for (Crowd.Body other : crowd.bodies(own.inflate(far, 0, far))) {
            AABB box = other.box();
            Vec3 to = box.getCenter().subtract(stand.feet());
            double along = to.dot(ahead) - reach(box, ahead);
            boolean inLine = Math.abs(to.dot(left)) < reach(box, left) + half + lane;
            if (inLine && to.dot(ahead) > 0 && along <= pass.reach() && along < nearest) {
                first = other;
                nearest = along;
            }
        }
        if (first == null
                || !first.foe()
                || Math.max(first.box().getXsize(), first.box().getZsize()) > pass.wide()) {
            return null;
        }
        return first;
    }

    /** How far a box reaches from its middle in a direction, seen from above. */
    private static double reach(AABB box, Vec3 way) {
        return box.getXsize() / 2 * Math.abs(way.x) + box.getZsize() / 2 * Math.abs(way.z);
    }

    /**
     * Out to their side, along it, and back in behind them: around the room that the two bodies
     * need between their middles.
     *
     * @param side 1 for their left as the body sees it, -1 for their right
     * @return the corners, from where the body stands
     */
    private static List<Vec3> around(
            AABB box, Vec3 feet, Vec3 ahead, Vec3 left, double half, Graph.Pass pass, int side) {
        Vec3 to = box.getCenter().subtract(feet);
        double across = to.dot(left);
        double along = to.dot(ahead);
        AABB taken = box.inflate(half);
        double beside = across + side * (reach(taken, left) + GAP);
        double deep = reach(taken, ahead) + GAP;
        double end = along + Math.max(deep, reach(box, ahead) + pass.behind());
        List<Vec3> way = new ArrayList<>();
        way.add(Vec3.ZERO);
        for (double[] corner :
                new double[][] {
                    // Who stands too near for that steps aside first.
                    {beside, Math.max(0, along - deep)}, {beside, along + deep}, {across, end}
                }) {
            Vec3 next = left.scale(corner[0]).add(ahead.scale(corner[1]));
            if (next.distanceToSqr(way.getLast()) > 1.0E-6) {
                way.add(next);
            }
        }
        return way;
    }

    /** Whether the body can walk all of it: ground under every part, room for it, and nobody. */
    private static boolean free(List<Vec3> way, Vec3 feet, double up, Room room) {
        double height = feet.y;
        for (int i = 1; i < way.size(); i++) {
            Vec3 from = way.get(i - 1);
            Vec3 to = way.get(i);
            int parts = Math.max(1, (int) Math.ceil(to.distanceTo(from) / PART));
            for (int part = 1; part <= parts; part++) {
                Vec3 at = feet.add(from.lerp(to, (double) part / parts));
                Double ground = ground(new Vec3(at.x, height, at.z), up, room);
                if (ground == null || !room.dry(new Vec3(at.x, ground, at.z))) {
                    return false;
                }
                height = ground;
            }
        }
        return true;
    }

    /** The ground a step comes to from here, up or down as far as walking goes, or null. */
    @Nullable
    private static Double ground(Vec3 at, double up, Room room) {
        // Level or down first. Where the body doesn't fit, a step up may still do.
        for (double lift : new double[] {0, up}) {
            Vec3 from = at.add(0, lift, 0);
            if (room.fits(from)) {
                OptionalDouble ground = room.ground(from, up + lift);
                return ground.isPresent() ? (Double) ground.getAsDouble() : null;
            }
        }
        return null;
    }
}
