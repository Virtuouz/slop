package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** What belongs to a room: its windows, a balcony, a chimney; and the frame of the way in. */
final class Openings {
    static final String FIREPLACE = "slop_poi:fireplace";

    private static final Map<String, String> DEFAULTS =
            Map.of(
                    "treasure", "slop_poi:none",
                    "secret", "slop_poi:none",
                    "defense", "slop_poi:slit",
                    "prison", "slop_poi:grate");

    private static final List<String> BALCONIED = List.of("living", "ceremonial");

    /**
     * A side of a room that is an outer wall of a volume.
     *
     * @param from the first position of the room along the face, and {@code length} how many it has
     */
    record Side(Room room, Job.Face face, int from, int length) {}

    private final Job job;
    private final Roofs roofs;
    private final List<Marker> againstWalls;
    private final Style style;
    private final List<Side> sides = new ArrayList<>();
    private final Side balcony;
    private final Set<BlockPos> glazed = new HashSet<>();

    Openings(Job job, Roofs roofs, Style style) {
        this.job = job;
        this.roofs = roofs;
        this.againstWalls =
                job.plan().damage().map(Damage::againstWalls).orElse(job.plan().markers());
        this.style = style;
        for (Room room : job.plan().rooms()) {
            if (room.floor() >= 0) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    outer(room, side);
                }
            }
        }
        this.balcony = chooseBalcony();
    }

    /** Adds the side if the wall there is the wall of a volume. */
    private void outer(Room room, Direction side) {
        Box box = room.box();
        for (Volume volume : job.volumes()) {
            Job.Face face = new Job.Face(volume.box(), side);
            int from =
                    face.alongX()
                            ? box.from().x() - volume.box().from().x()
                            : box.from().z() - volume.box().from().z();
            int length = face.alongX() ? box.width() : box.length();
            boolean against =
                    switch (side) {
                        case NORTH -> box.from().z() - 1 == volume.box().from().z();
                        case WEST -> box.from().x() - 1 == volume.box().from().x();
                        case SOUTH -> box.from().z() + box.length() == face.z(0, 0);
                        default -> box.from().x() + box.width() == face.x(0, 0);
                    };
            if (against
                    && from > 0
                    && from + length < face.length()
                    && box.from().y() > volume.box().from().y()
                    && box.from().y() + box.height()
                            <= volume.box().from().y() + volume.box().height()) {
                sides.add(new Side(room, face, from, length));
                return;
            }
        }
    }

    /** Whether something of the inside stands against the wall here. */
    private boolean occupied(Job.Face face, int along, int low, int high) {
        int x = face.x(along, -1);
        int z = face.z(along, -1);
        for (Marker marker : againstWalls) {
            if (marker.pos().x() != x || marker.pos().z() != z || marker.pos().y() > high) {
                continue;
            }
            // Its chimney runs up the outside of the wall from here.
            if (marker.id().equals(FIREPLACE)) {
                return true;
            }
            boolean stands =
                    switch (marker.kind()) {
                        case FURNITURE, LOOT -> marker.pos().y() >= low - 1;
                        // A carpet under a window is in nobody's way.
                        case DECOR -> marker.pos().y() >= low;
                        case MOB, BOSS, POST, CAPTIVE, KEY -> false;
                    };
            if (stands) {
                return true;
            }
        }
        return false;
    }

    /** Whether there is open air beyond the wall at this height. */
    private boolean open(Job.Face face, int along, int y) {
        int x = face.x(along, 1);
        int z = face.z(along, 1);
        return !job.taken(x, y, z, null)
                && job.setting().groundAt(x, z) <= y
                && roofs.topOfOthers(x, z, face.box()) < y
                && !Walls.supported(job, x, z);
    }

    private String shape(Side side) {
        Map<String, String> rules = job.look().windows();
        int spot = side.room().spot();
        String id = job.plan().map().spots().get(spot).room().orElse("");
        String category = job.setting().category(spot);
        String rule = rules.getOrDefault(id, rules.getOrDefault(category, DEFAULTS.get(category)));
        if (rule != null) {
            return rule;
        }
        List<Weighted> shapes = style.windowShapes();
        double left =
                job.paint().share(spot, 0, 0, 41)
                        * shapes.stream().mapToInt(Weighted::weight).sum();
        for (Weighted shape : shapes) {
            left -= shape.weight();
            if (left < 0) {
                return shape.id();
            }
        }
        return "slop_poi:slit";
    }

    void windows() {
        for (Side side : sides) {
            String shape = shape(side);
            if (side.equals(balcony) || shape.equals("slop_poi:none")) {
                continue;
            }
            int length = side.length();
            if (length < 5) {
                window(side, side.from() + length / 2, shape);
            } else {
                window(side, side.from() + 1, shape);
                window(side, side.from() + length - 2, shape);
            }
        }
    }

    private void window(Side side, int wanted, String shape) {
        Job.Face face = side.face();
        // Not behind a support.
        List<Integer> posts =
                job.look().walls().support().equals("slop_poi:none")
                        ? List.of()
                        : Walls.supports(face.length(), job.look().walls().spacing());
        int along = -1;
        for (int at : new int[] {wanted, wanted + 1, wanted - 1}) {
            if (at >= side.from() && at < side.from() + side.length() && !posts.contains(at)) {
                along = at;
                break;
            }
        }
        if (along < 0) {
            return;
        }
        Box room = side.room().box();
        int sill = room.from().y() + 1;
        int high =
                switch (shape) {
                    case "slop_poi:lancet" -> 3;
                    case "slop_poi:slit" -> 2;
                    default -> 1;
                };
        high = Math.min(high, room.height() - 1);
        if (high < 1 || !open(face, along, sill) || occupied(face, along, sill, sill + high - 1)) {
            return;
        }
        Palette paint = job.paint();
        Pen pen = job.pen();
        int x = face.x(along, 0);
        int z = face.z(along, 0);
        for (int y = sill; y < sill + high; y++) {
            pen.set(x, y, z, paint.state(x, y, z, Palette.WINDOW));
            glazed.add(new BlockPos(x, y, z));
        }
        int outX = face.x(along, 1);
        int outZ = face.z(along, 1);
        if (shape.equals("slop_poi:lancet")) {
            // A hood above and a sill below.
            for (int y : new int[] {sill - 1, sill + high}) {
                if (job.free(outX, y, outZ) && job.setting().groundAt(outX, outZ) <= y) {
                    pen.set(
                            outX,
                            y,
                            outZ,
                            paint.stair(outX, y, outZ, Palette.STAIR, face.in(), y < sill + high));
                }
            }
        } else if (shape.equals("slop_poi:shutter")) {
            for (int beside : new int[] {along - 1, along + 1}) {
                int bx = face.x(beside, 1);
                int bz = face.z(beside, 1);
                // Some have fallen off.
                if (beside > 0
                        && beside < face.length() - 1
                        && !posts.contains(beside)
                        && job.free(bx, sill, bz)
                        && paint.share(bx, sill, bz, 42) >= paint.damage()) {
                    pen.set(bx, sill, bz, paint.shutter(bx, sill, bz, face.side()));
                }
            }
        }
    }

    /** Whether a window is in this cell, once the windows are in. */
    boolean glazed(int x, int y, int z) {
        return glazed.contains(new BlockPos(x, y, z));
    }

    private Side chooseBalcony() {
        List<Side> fit = new ArrayList<>();
        for (Side side : sides) {
            Room room = side.room();
            int y = room.box().from().y();
            int middle = side.from() + side.length() / 2;
            Job.Face face = side.face();
            boolean clear =
                    room.floor() >= 1
                            && BALCONIED.contains(job.setting().category(room.spot()))
                            && !occupied(face, middle, y, y + 1);
            for (int along = middle - 1; clear && along <= middle + 1; along++) {
                for (int out = 1; out <= 2; out++) {
                    int x = face.x(along, out);
                    int z = face.z(along, out);
                    clear &=
                            job.free(x, y, z)
                                    && job.free(x, y + 1, z)
                                    && job.setting().groundAt(x, z) <= y - 3
                                    && roofs.top(x, z, Job.top(face.box()) - 1) < y - 2;
                }
            }
            if (clear) {
                fit.add(side);
            }
        }
        double roll = job.paint().share(0, 0, 0, 43);
        return fit.isEmpty() || roll > 0.7
                ? null
                : fit.get((int) (roll / 0.7 * fit.size()) % fit.size());
    }

    /** A door out of an upper room onto a ledge with a rail. */
    void balcony() {
        if (balcony == null) {
            return;
        }
        Job.Face face = balcony.face();
        Palette paint = job.paint();
        Pen pen = job.pen();
        int y = balcony.room().box().from().y();
        int middle = balcony.from() + balcony.length() / 2;
        for (int up = 0; up < 2; up++) {
            pen.air(face.x(middle, 0), y + up, face.z(middle, 0));
        }
        pen.set(
                face.x(middle, 0),
                y + 2,
                face.z(middle, 0),
                paint.state(face.x(middle, 0), y + 2, face.z(middle, 0), Palette.ACCENT));
        for (int along = middle - 1; along <= middle + 1; along++) {
            for (int out = 1; out <= 2; out++) {
                int x = face.x(along, out);
                int z = face.z(along, out);
                pen.set(x, y - 1, z, paint.state(x, y - 1, z, Palette.FLOOR));
                pen.air(x, y, z);
                pen.air(x, y + 1, z);
                if (out == 2 || along != middle) {
                    pen.set(x, y, z, paint.state(x, y, z, Palette.RAIL));
                }
            }
            int x = face.x(along, 1);
            int z = face.z(along, 1);
            pen.set(x, y - 2, z, paint.stair(x, y - 2, z, Palette.STAIR, face.in(), true));
        }
        for (int along = middle - 1; along <= middle + 1; along += 2) {
            int x = face.x(along, 2);
            int z = face.z(along, 2);
            if (paint.glows(x, y + 1, z)) {
                pen.set(x, y + 1, z, paint.lantern(x, y + 1, z, false));
            }
        }
    }

    /** A chimney above every fireplace, outside the wall if the fire stands against one. */
    void chimneys() {
        for (Marker marker : job.plan().markers()) {
            if (marker.kind() == Marker.Kind.FURNITURE && marker.id().equals(FIREPLACE)) {
                chimney(marker);
            }
        }
    }

    private void chimney(Marker marker) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        int x = marker.pos().x();
        int z = marker.pos().z();
        int low = Integer.MIN_VALUE;
        for (Side side : sides) {
            Job.Face face = side.face();
            if (side.room().spot() == marker.spot()
                    && face.x(face.alongX() ? x - face.box().from().x() : 0, -1) == x
                    && face.z(face.alongX() ? 0 : z - face.box().from().z(), -1) == z) {
                int along = face.alongX() ? x - face.box().from().x() : z - face.box().from().z();
                int outX = face.x(along, 1);
                int outZ = face.z(along, 1);
                if (!job.taken(outX, marker.pos().y(), outZ, null)) {
                    x = outX;
                    z = outZ;
                    low = face.box().from().y() == 0 ? job.foot(x, z) : face.box().from().y() + 1;
                    break;
                }
            }
        }
        // Up to two blocks above the roof around it.
        int top = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                top = Math.max(top, roofs.top(x + dx, z + dz, Integer.MAX_VALUE));
            }
        }
        if (top == Integer.MIN_VALUE) {
            return;
        }
        if (low == Integer.MIN_VALUE) {
            // Through the loft, from the ceiling of the highest part here.
            for (Volume volume : job.volumes()) {
                if (Job.covers(volume.box(), x, z)) {
                    low = Math.max(low, Job.top(volume.box()) + 1);
                }
            }
            if (low == Integer.MIN_VALUE) {
                return;
            }
        }
        for (int y = low; y <= top + 2; y++) {
            if (!job.taken(x, y, z, null)) {
                pen.set(x, y, z, paint.state(x, y, z, Palette.CHIMNEY));
            }
        }
        if (paint.lit(x, top + 3, z)) {
            pen.set(x, top + 3, z, paint.state(x, top + 3, z, Palette.SMOKE));
        }
    }

    /** Jambs, a hood and lanterns around the way in. */
    void entrance() {
        Way way = job.way();
        if (way == null) {
            return;
        }
        Palette paint = job.paint();
        Pen pen = job.pen();
        int half = way.width() / 2;
        int lintel = way.y() + way.height();
        Direction in = way.front().getOpposite();
        for (int side = -half - 1; side <= half + 1; side++) {
            boolean jamb = Math.abs(side) > half;
            int x = way.x(0, side);
            int z = way.z(0, side);
            for (int y = jamb ? way.y() : lintel; y <= lintel; y++) {
                pen.set(x, y, z, paint.state(x, y, z, Palette.ACCENT));
            }
            int outX = way.x(1, side);
            int outZ = way.z(1, side);
            pen.set(outX, lintel, outZ, paint.stair(outX, lintel, outZ, Palette.STAIR, in, false));
            if (jamb) {
                for (int y = job.foot(outX, outZ); y < lintel; y++) {
                    pen.set(outX, y, outZ, paint.state(outX, y, outZ, Palette.SUPPORT));
                }
                if (paint.glows(outX, lintel + 1, outZ)) {
                    pen.set(outX, lintel + 1, outZ, paint.lantern(outX, lintel + 1, outZ, false));
                }
            }
        }
    }
}
