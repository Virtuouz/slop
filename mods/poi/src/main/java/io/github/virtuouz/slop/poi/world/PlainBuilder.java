package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.data.Doors;
import io.github.virtuouz.slop.poi.planner.data.Lock;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Plain stone: the volumes as shells, walls all around every room, corridor and flight of stairs,
 * the space inside them carved out, and one block for each marker. Enough to walk through and check
 * a plan until there is a better builder. Every door is an open doorway.
 *
 * <p>Legacy damage breaks only the upper parts of the outer walls and roofs, never what is the
 * floor of a room or corridor or what stands around stairs: the plan was walked without it.
 *
 * <p>What has no volume around it, below ground, is closed on every side, so that no water or lava
 * runs in. There the way in of the entrance ends in the rock.
 *
 * <p>Besides the style's roles it knows {@code window}, {@code fence}, {@code rail}, {@code stair},
 * {@code slab} (the steps of a spiral), {@code ladder} and {@code light}, which have a default.
 */
final class PlainBuilder implements Builder {
    /** Furniture that it knows, one block each. Other ids are left out. */
    static final String FENCE = "slop_poi:fence";

    static final String LIGHT = "slop_poi:light";
    static final String WATER = "slop_poi:water";

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    @Override
    public void build(Prepared place, Canvas canvas) {
        Plan plan = place.saved().plan();
        Draw draw = new Draw(place, canvas);
        // First all that is solid, then all that is open, so that no wall is carved by its
        // neighbor.
        for (Volume volume : plan.volumes()) {
            // What is left between the rooms of a large building is solid, not a dark cave.
            draw.fill(
                    inside(volume.box()),
                    plan.grounds().isPresent() ? "wall" : null,
                    plan.grounds().isPresent() ? Blocks.STONE_BRICKS : Blocks.AIR);
        }
        for (Room room : plan.rooms()) {
            draw.walls(room.box());
        }
        for (Door door : plan.doors()) {
            door.passage().forEach(draw::walls);
        }
        for (Stairs stairs : plan.stairs()) {
            draw.walls(stairs.box());
        }
        if (plan.volumes().isEmpty()) {
            plan.openings().forEach(opening -> draw.walls(opening.box()));
        }
        for (Volume volume : plan.volumes()) {
            draw.faces(plan, volume.box());
        }
        for (Room room : plan.rooms()) {
            draw.clear(room.box());
        }
        plan.rooms().stream().filter(room -> room.open().isPresent()).forEach(draw::cut);
        for (Grounds.Open open : plan.grounds().map(Grounds::open).orElse(List.of())) {
            if (!open.kind().equals(Grounds.YARD)) {
                draw.clear(open.box());
            }
        }
        for (Door door : plan.doors()) {
            draw.clear(door.box());
            door.passage().forEach(draw::clear);
        }
        for (Opening opening : plan.openings()) {
            if (plan.damage().isPresent() && opening.kind().equals("breach")) {
                // Weathering cuts through the finished roof too.
                continue;
            }
            if (opening.kind().equals("window")) {
                draw.fill(opening.box(), "window", Blocks.IRON_BARS);
            } else if (opening.kind().equals(Opening.WAY_OUT)) {
                draw.ladder(opening.box(), opening.facing());
            } else {
                draw.clear(opening.box());
            }
        }
        place.saved()
                .style()
                .doors()
                .ifPresent(doors ->
                        plan.doors().stream()
                                .filter(door -> door.mark() != RoomMap.Mark.OPEN)
                                .forEach(door -> draw.shut(door, doors)));
        draw.stairs(plan);
        Set<Pos> keys = new HashSet<>();
        for (Marker marker : plan.markers()) {
            if (marker.kind() == Marker.Kind.KEY) {
                keys.add(marker.pos());
            }
        }
        for (Marker marker : plan.markers()) {
            draw.marker(marker, keys.contains(marker.pos()));
        }
    }

    private static Box inside(Box box) {
        Pos from = box.from();
        return new Box(
                new Pos(from.x() + 1, from.y() + 1, from.z() + 1),
                box.width() - 2,
                box.height() - 2,
                box.length() - 2);
    }

    /** How many blocks the standing height of the upper room is above the lower one's. */
    static int climb(Stairs stairs) {
        return stairs.box().height() - (stairs.kind().equals(Stairs.LADDER) ? 2 : 3);
    }

    /** A roof that stairs lead up to, as if it were a room. */
    private static Room open(Plan plan, int spot) {
        return plan.grounds().orElseThrow().open().stream()
                .filter(open -> open.spot() == spot)
                .findFirst()
                .map(open -> new Room(spot, open.box(), 0, List.of()))
                .orElseThrow();
    }

    private static Room room(Plan plan, int spot) {
        return plan.rooms().stream()
                .filter(room -> room.spot() == spot)
                .findFirst()
                .orElseGet(() -> open(plan, spot));
    }

    /**
     * The winding of the spiral flights that stand on one ground plan. They are one helix that
     * rises half a block with each step, one turn in four blocks, so that flights on top of each
     * other never get into each other's way.
     *
     * <p>Step {@code n} has its top {@code n / 2} blocks above the {@code base}. A landing, the
     * floor of a room that the helix reaches, is left or entered beside step {@code n} at that
     * height or one of the two after it. From the second after it, which is a block high, a half
     * step in the room leads down.
     */
    record Spiral(
            int middleX,
            int middleZ,
            int base,
            int start,
            int turn,
            List<Stairs> flights,
            Plan plan) {
        /** Around the middle, clockwise from the north. */
        private static final int[][] RING = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
        };

        int x(int n) {
            return middleX + RING[Math.floorMod(start + turn * n, 8)][0];
        }

        int z(int n) {
            return middleZ + RING[Math.floorMod(start + turn * n, 8)][1];
        }

        /** Whether there is a step {@code n}. */
        boolean has(int n) {
            return flights.stream()
                    .anyMatch(flight -> {
                        int bottom = 2 * (flight.box().from().y() - base);
                        return n > bottom && n <= bottom + 2 * climb(flight);
                    });
        }

        /** Whether this is the floor's height of a room that a flight comes up into. */
        boolean landing(int y) {
            return flights.stream()
                    .anyMatch(flight -> flight.box().from().y() + climb(flight) == y);
        }

        /** The room of a flight that has its floor at y. */
        private Box room(Stairs flight, int y) {
            Room a = PlainBuilder.room(plan, flight.from());
            Room b = PlainBuilder.room(plan, flight.to());
            boolean upper = y != flight.box().from().y();
            return ((a.floor() > b.floor()) == upper ? a : b).box();
        }

        /** The cell of the room beside step n, outside the stairs, or null. */
        private Pos beside(int n, Box room, int y) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int x = x(n) + side.getStepX();
                int z = z(n) + side.getStepZ();
                if (Math.max(Math.abs(x - middleX), Math.abs(z - middleZ)) > 1
                        && x >= room.from().x()
                        && x < room.from().x() + room.width()
                        && z >= room.from().z()
                        && z < room.from().z() + room.length()) {
                    return new Pos(x, y, z);
                }
            }
            return null;
        }

        /** Where the landings of a flight need a half step in the room. */
        List<Pos> halfSteps(Stairs flight) {
            List<Pos> found = new ArrayList<>();
            int bottom = flight.box().from().y();
            for (int y : new int[] {bottom, bottom + climb(flight)}) {
                int n = 2 * (y - base);
                Box room = room(flight, y);
                if (has(n + 2) && beside(n, room, y) == null && beside(n + 1, room, y) == null) {
                    Pos pos = beside(n + 2, room, y);
                    if (pos != null) {
                        found.add(pos);
                    }
                }
            }
            return found;
        }

        /** How easily the landing at y of a flight is left, 0 if it can't be. */
        private int ease(Stairs flight, int y) {
            int n = 2 * (y - base);
            Box room = room(flight, y);
            if (beside(n, room, y) != null || beside(n + 1, room, y) != null) {
                return 100;
            }
            return beside(n + 2, room, y) != null ? 99 : 0;
        }

        /** The one that the flight is part of, wound so that its rooms can be left and entered. */
        static Spiral of(Plan plan, Stairs flight) {
            Box box = flight.box();
            List<Stairs> all =
                    plan.stairs().stream()
                            .filter(other ->
                                    other.kind().equals(Stairs.SPIRAL)
                                            && other.box().from().x() == box.from().x()
                                            && other.box().from().z() == box.from().z())
                            .toList();
            int base = all.stream().mapToInt(other -> other.box().from().y()).min().orElseThrow();
            Spiral best = null;
            int most = -1;
            for (int start : new int[] {1, 3, 5, 7, 0, 2, 4, 6}) {
                for (int turn : new int[] {1, -1}) {
                    Spiral spiral =
                            new Spiral(
                                    box.from().x() + 1,
                                    box.from().z() + 1,
                                    base,
                                    start,
                                    turn,
                                    all,
                                    plan);
                    int ease = 0;
                    for (Stairs other : all) {
                        int y = other.box().from().y();
                        ease += spiral.ease(other, y) + spiral.ease(other, y + climb(other));
                    }
                    if (ease > most) {
                        most = ease;
                        best = spiral;
                    }
                }
            }
            return best;
        }
    }

    private record Draw(Prepared place, Canvas canvas) {
        /** The box and one block all around it, the lowest layer as floor. */
        void walls(Box box) {
            Pos from = box.from();
            for (int x = Math.max(from.x() - 1, canvas.minX());
                    x <= Math.min(from.x() + box.width(), canvas.maxX());
                    x++) {
                for (int z = Math.max(from.z() - 1, canvas.minZ());
                        z <= Math.min(from.z() + box.length(), canvas.maxZ());
                        z++) {
                    block(x, from.y() - 1, z, "floor", Blocks.STONE_BRICKS);
                    for (int y = from.y(); y <= from.y() + box.height(); y++) {
                        block(x, y, z, "wall", Blocks.STONE_BRICKS);
                    }
                }
            }
        }

        /**
         * What the highest layer of a volume is: its roof, or the floor of the part of a large
         * place that stands on it. Null under a yard, which is drawn already.
         */
        private String over(Plan plan, Box box, int x, int y, int z) {
            if (plan.grounds().isEmpty()) {
                return "roof";
            }
            for (Volume other : plan.volumes()) {
                Box on = other.box();
                if (on.from().y() == y
                        && on != box
                        && x >= on.from().x()
                        && x < on.from().x() + on.width()
                        && z >= on.from().z()
                        && z < on.from().z() + on.length()) {
                    return "floor";
                }
            }
            Grounds.Open yard = plan.grounds().get().open().get(0);
            return yard.covers(x, z) && yard.feetAt(x, z) - 1 == y ? null : "roof";
        }

        /** The floor, roof and outer walls of a volume, with a rail on top. */
        void faces(Plan plan, Box box) {
            Pos from = box.from();
            int lastX = from.x() + box.width() - 1;
            int lastZ = from.z() + box.length() - 1;
            int roof = from.y() + box.height() - 1;
            double damage = place.saved().history().legacyDamage();
            for (int x = Math.max(from.x(), canvas.minX());
                    x <= Math.min(lastX, canvas.maxX());
                    x++) {
                for (int z = Math.max(from.z(), canvas.minZ());
                        z <= Math.min(lastZ, canvas.maxZ());
                        z++) {
                    boolean sideX = x == from.x() || x == lastX;
                    boolean sideZ = z == from.z() || z == lastZ;
                    for (int y = from.y(); y <= roof; y++) {
                        String role;
                        if (y == from.y()) {
                            role = "floor";
                        } else if (y == roof) {
                            role = over(plan, box, x, y, z);
                            if (role == null) {
                                continue;
                            }
                        } else if (sideX && sideZ) {
                            role = "trim";
                        } else if (sideX || sideZ) {
                            role = y == from.y() + 1 ? "base" : "wall";
                        } else {
                            continue;
                        }
                        boolean broken =
                                y > from.y() + 2
                                        && share(x, y, z, 1) < damage * 0.5
                                        && !walkedOn(plan, x, y, z);
                        block(x, y, z, broken ? null : role, Blocks.STONE_BRICKS);
                    }
                    if ((sideX || sideZ) && share(x, roof + 1, z, 1) >= damage) {
                        block(x, roof + 1, z, "rail", Blocks.COBBLESTONE_WALL);
                    }
                }
            }
        }

        /** Whether a room or corridor has this as floor, or it belongs to a flight of stairs. */
        private static boolean walkedOn(Plan plan, int x, int y, int z) {
            return plan.rooms().stream().anyMatch(room -> under(room.box(), x, y, z))
                    || plan.doors().stream()
                            .flatMap(door -> door.passage().stream())
                            .anyMatch(box -> under(box, x, y, z))
                    || plan.stairs().stream()
                            .map(Stairs::box)
                            .anyMatch(box ->
                                    around(box, x, z)
                                            && y >= box.from().y() - 1
                                            && y <= box.from().y() + box.height());
        }

        private static boolean under(Box box, int x, int y, int z) {
            return y == box.from().y() - 1 && around(box, x, z);
        }

        /** Whether x and z are in the box or its walls. */
        private static boolean around(Box box, int x, int z) {
            return x >= box.from().x() - 1
                    && x <= box.from().x() + box.width()
                    && z >= box.from().z() - 1
                    && z <= box.from().z() + box.length();
        }

        void clear(Box box) {
            fill(box, null, Blocks.AIR);
        }

        void fill(Box box, String role, Block fallback) {
            Pos from = box.from();
            for (int x = Math.max(from.x(), canvas.minX());
                    x <= Math.min(from.x() + box.width() - 1, canvas.maxX());
                    x++) {
                for (int z = Math.max(from.z(), canvas.minZ());
                        z <= Math.min(from.z() + box.length() - 1, canvas.maxZ());
                        z++) {
                    for (int y = from.y(); y < from.y() + box.height(); y++) {
                        block(x, y, z, role, fallback);
                    }
                }
            }
        }

        /** The walls and the ceiling that the form of a room has inside of its box. */
        void cut(Room room) {
            Box box = room.box();
            Pos from = box.from();
            for (int x = Math.max(from.x(), canvas.minX());
                    x <= Math.min(from.x() + box.width() - 1, canvas.maxX());
                    x++) {
                for (int z = Math.max(from.z(), canvas.minZ());
                        z <= Math.min(from.z() + box.length() - 1, canvas.maxZ());
                        z++) {
                    for (int y = from.y() + room.open(x, z); y < from.y() + box.height(); y++) {
                        block(x, y, z, "wall", Blocks.STONE_BRICKS);
                    }
                }
            }
        }

        /** All the space above the steps first, so that no flight carves away another's steps. */
        void stairs(Plan plan) {
            for (Stairs stairs : plan.stairs()) {
                switch (stairs.kind()) {
                    case Stairs.STRAIGHT -> straight(stairs, false);
                    case Stairs.SPIRAL -> spiral(plan, stairs, false);
                    default -> clear(stairs.box());
                }
            }
            for (Stairs stairs : plan.stairs()) {
                switch (stairs.kind()) {
                    case Stairs.STRAIGHT -> straight(stairs, true);
                    case Stairs.SPIRAL -> spiral(plan, stairs, true);
                    default -> ladder(stairs);
                }
            }
        }

        /** One block up for each step away from the side it is entered from. */
        private void straight(Stairs stairs, boolean steps) {
            Box box = stairs.box();
            Direction up = direction(stairs.facing()).getOpposite();
            boolean alongX = up.getAxis() == Direction.Axis.X;
            for (int i = 0; i < climb(stairs); i++) {
                int x = box.from().x();
                int z = box.from().z();
                if (alongX) {
                    x += up.getStepX() > 0 ? i : box.width() - 1 - i;
                } else {
                    z += up.getStepZ() > 0 ? i : box.length() - 1 - i;
                }
                int y = box.from().y() + i;
                int across = alongX ? box.length() : box.width();
                for (int j = 0; j < across; j++) {
                    step(x + (alongX ? 0 : j), y, z + (alongX ? j : 0), up, steps);
                }
            }
        }

        private void step(int x, int y, int z, Direction up, boolean steps) {
            if (steps) {
                BlockState state = state(x, y, z, "stair", Blocks.STONE_BRICK_STAIRS);
                if (state.getBlock() instanceof StairBlock) {
                    state = state.setValue(StairBlock.FACING, up);
                }
                canvas.set(x, y, z, state);
            } else {
                for (int above = 1; above <= 3; above++) {
                    canvas.set(x, y + above, z, AIR);
                }
            }
        }

        /** Slabs that take turns being low and high, around a post. */
        private void spiral(Plan plan, Stairs stairs, boolean steps) {
            Spiral spiral = Spiral.of(plan, stairs);
            int bottom = stairs.box().from().y();
            int first = 2 * (bottom - spiral.base());
            for (int y = bottom; steps && y < bottom + climb(stairs); y++) {
                block(spiral.middleX(), y, spiral.middleZ(), "trim", Blocks.STONE_BRICKS);
            }
            for (int n = first + 1; n <= first + 2 * climb(stairs); n++) {
                boolean low = n % 2 != 0;
                int x = spiral.x(n);
                int z = spiral.z(n);
                int y = spiral.base() + (n - 1) / 2;
                if (steps) {
                    slab(x, y, z, low);
                } else {
                    canvas.set(x, y + 1, z, AIR);
                    canvas.set(x, y + 2, z, AIR);
                    // Half a step up from a high slab needs more than two blocks of headroom. Where
                    // the third is the floor of a room above, its upper half stays.
                    if (!low && spiral.landing(y + 4)) {
                        slab(x, y + 3, z, false);
                    } else if (!low) {
                        canvas.set(x, y + 3, z, AIR);
                    }
                }
            }
            if (steps) {
                spiral.halfSteps(stairs).forEach(pos -> slab(pos.x(), pos.y(), pos.z(), true));
            }
        }

        private void slab(int x, int y, int z, boolean low) {
            BlockState state = state(x, y, z, "slab", Blocks.STONE_BRICK_SLAB);
            if (state.getBlock() instanceof SlabBlock) {
                state = state.setValue(SlabBlock.TYPE, low ? SlabType.BOTTOM : SlabType.TOP);
            }
            canvas.set(x, y, z, state);
        }

        /** With a post behind it for where the plan has no wall there. */
        private void ladder(Stairs stairs) {
            Pos from = stairs.box().from();
            Direction facing = direction(stairs.facing());
            for (int y = from.y(); y < from.y() + climb(stairs); y++) {
                block(
                        from.x() - facing.getStepX(),
                        y,
                        from.z() - facing.getStepZ(),
                        "trim",
                        Blocks.STONE_BRICKS);
                BlockState state = state(from.x(), y, from.z(), "ladder", Blocks.LADDER);
                if (state.getBlock() instanceof LadderBlock) {
                    state = state.setValue(LadderBlock.FACING, facing);
                }
                canvas.set(from.x(), y, from.z(), state);
            }
        }

        /** The ladder of a way out, all the way up its box. */
        void ladder(Box box, Facing facing) {
            Pos from = box.from();
            for (int y = from.y(); y < from.y() + box.height(); y++) {
                canvas.set(
                        from.x(),
                        y,
                        from.z(),
                        Blocks.LADDER
                                .defaultBlockState()
                                .setValue(LadderBlock.FACING, direction(facing)));
            }
        }

        /** What shuts a doorway: one block wide and two high, and wall around that. */
        void shut(Door door, Doors with) {
            Box box = door.box();
            boolean alongX = door.facing() == Facing.NORTH || door.facing() == Facing.SOUTH;
            Direction through = direction(door.facing());
            int wide = alongX ? box.width() : box.length();
            int y = box.from().y();
            int x = box.from().x() + (alongX ? wide / 2 : 0);
            int z = box.from().z() + (alongX ? 0 : wide / 2);
            boolean secret = door.mark() == RoomMap.Mark.SECRET;
            boolean hole = !secret || !with.paintings().isEmpty();
            for (int i = 0; i < box.width(); i++) {
                for (int j = 0; j < box.length(); j++) {
                    int atX = box.from().x() + i;
                    int atZ = box.from().z() + j;
                    boolean middle = alongX ? atX == x : atZ == z;
                    for (int up = 0; up < box.height(); up++) {
                        if (!middle || up >= 2 || !hole) {
                            String role =
                                    place.blocks().containsKey("hidden") && secret
                                            ? "hidden"
                                            : "wall";
                            block(atX, y + up, atZ, role, Blocks.STONE_BRICKS);
                        }
                    }
                }
            }
            int beforeX = x - through.getStepX();
            int beforeZ = z - through.getStepZ();
            if (secret) {
                if (hole) {
                    // Signs hold the painting, and nobody bumps into them.
                    BlockState sign =
                            Blocks.DARK_OAK_WALL_SIGN
                                    .defaultBlockState()
                                    .setValue(WallSignBlock.FACING, through.getClockWise());
                    canvas.set(x, y, z, sign);
                    canvas.set(x, y + 1, z, sign);
                    List<String> ids = with.paintings();
                    String id = ids.get((int) (share(x, y, z, 31) * ids.size()));
                    canvas.painting(beforeX, y, beforeZ, through.getOpposite(), id);
                }
                return;
            }
            BlockState leaf =
                    BuiltInRegistries.BLOCK
                            .getOptional(ResourceLocation.parse(with.door()))
                            .filter(DoorBlock.class::isInstance)
                            .orElse(Blocks.IRON_DOOR)
                            .defaultBlockState()
                            .setValue(DoorBlock.FACING, through);
            canvas.set(x, y, z, leaf);
            canvas.set(x, y + 1, z, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            if (door.mark() == RoomMap.Mark.SHORTCUT) {
                canvas.set(
                        beforeX,
                        y + 2,
                        beforeZ,
                        Blocks.LEVER
                                .defaultBlockState()
                                .setValue(LeverBlock.FACING, through.getOpposite()));
                return;
            }
            canvas.lock(x, y, z);
            // Whoever is inside gets out.
            canvas.set(
                    x + through.getStepX(),
                    y + 2,
                    z + through.getStepZ(),
                    Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACING, through));
        }

        void marker(Marker marker, boolean key) {
            Pos pos = marker.pos();
            Direction facing = direction(marker.facing());
            switch (marker.kind()) {
                case LOOT -> loot(marker, key);
                case MOB, POST, CAPTIVE ->
                        canvas.person(
                                pos.x(),
                                pos.y(),
                                pos.z(),
                                facing,
                                marker.id(),
                                switch (marker.kind()) {
                                    case POST -> Canvas.Duty.POST;
                                    case CAPTIVE -> Canvas.Duty.CAPTIVE;
                                    default -> Canvas.Duty.ROOM;
                                },
                                key);
                case KEY -> {
                    if (marker.id().equals(Lock.FRAME)) {
                        canvas.frame(pos.x(), pos.y(), pos.z(), facing);
                    }
                }
                // A boss comes when a player does.
                case BOSS -> {}
                case FURNITURE, DECOR -> furniture(marker);
            }
        }

        private void loot(Marker marker, boolean key) {
            Pos pos = marker.pos();
            if (marker.container().isEmpty()) {
                Direction facing = direction(marker.facing());
                if (key) {
                    BlockState chest =
                            Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
                    canvas.container(pos.x(), pos.y(), pos.z(), chest, marker.id(), true);
                } else {
                    canvas.chest(pos.x(), pos.y(), pos.z(), facing, marker.id());
                }
                return;
            }
            Furnishing.read(marker.container().get())
                    .map(state -> Furnishing.swap(place, state))
                    .ifPresent(state ->
                            canvas.container(
                                    pos.x(), pos.y(), pos.z(), state, marker.table(), key));
        }

        private void furniture(Marker marker) {
            Pos pos = marker.pos();
            switch (marker.id()) {
                case FENCE -> block(pos.x(), pos.y(), pos.z(), "fence", Blocks.OAK_FENCE);
                case WATER ->
                        canvas.set(pos.x(), pos.y(), pos.z(), Blocks.WATER.defaultBlockState());
                case LIGHT -> {
                    if (share(pos.x(), pos.y(), pos.z(), 2) < place.saved().history().light()) {
                        block(pos.x(), pos.y(), pos.z(), "light", Blocks.LANTERN);
                    }
                }
                default -> Furnishing.draw(place, canvas, marker);
            }
        }

        /** Air for no role. */
        private void block(int x, int y, int z, String role, Block fallback) {
            canvas.set(x, y, z, role == null ? AIR : state(x, y, z, role, fallback));
        }

        private BlockState state(int x, int y, int z, String role, Block fallback) {
            List<Prepared.Choice> choices = place.blocks().get(role);
            if (choices == null) {
                return fallback.defaultBlockState();
            }
            int total = 0;
            for (Prepared.Choice choice : choices) {
                total += choice.weight();
            }
            double left = share(x, y, z, 0) * total;
            for (Prepared.Choice choice : choices) {
                left -= choice.weight();
                if (left < 0) {
                    return choice.state();
                }
            }
            return choices.get(choices.size() - 1).state();
        }

        /** A number from 0 to 1 that belongs to this spot of this place. */
        private double share(int x, int y, int z, int use) {
            long value = place.saved().plan().seed() + use;
            for (int part : new int[] {x, y, z}) {
                value = (value ^ part) * 0xBF58476D1CE4E5B9L;
                value ^= value >>> 31;
            }
            return (value >>> 11) * 0x1.0p-53;
        }

        private static Direction direction(Facing facing) {
            return switch (facing) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
            };
        }
    }
}
