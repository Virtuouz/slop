package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Plans of the real planner, built high above the flat world chunk by chunk and walked through with
 * a player's size, step height and fall. The player never jumps.
 */
public final class StairsGameTest implements FabricGameTest {
    /** Flights of each kind that have to be walked. */
    private static final int ENOUGH = 8;

    private static final int Y = 100;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "slopPoiStairs")
    public void everyKindOfStairsCanBeWalkedUpAndDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Map<String, Integer> walked = new TreeMap<>();
        int places = 0;
        for (long seed = 0; seed < 600 && !enough(walked); seed++) {
            boolean wide = seed % 3 == 0;
            Recipe recipe = recipe(wide ? "nether_hall" : seed % 3 == 1 ? "watchtower" : "cellar");
            int side = wide ? 36 : 9 + (int) (seed % 7);
            var plan =
                    Planner.standard()
                            .plan(
                                    of(recipe, "slop_poi:surface"),
                                    site("slop_poi:surface", side, wide ? 21 : side),
                                    seed)
                            .plan();
            if (plan.isEmpty()
                    || plan.get().stairs().stream()
                            .allMatch(s -> walked.getOrDefault(s.kind(), 0) >= ENOUGH)) {
                continue;
            }
            BlockPos origin = new BlockPos(20000 + 80 * places++, Y, 20000);
            build(level, saved(recipe, plan.get(), origin));
            floorsAreWhole(helper, level, plan.get(), origin);
            for (Stairs stairs : plan.get().stairs()) {
                new Walk(helper, level, player, plan.get(), origin, stairs).both();
                walked.merge(stairs.kind(), 1, Integer::sum);
            }
        }
        helper.assertTrue(enough(walked), "Not enough stairs of each kind: " + walked);
        SlopPoi.LOGGER.info("Walked {} in {} places", walked, places);
        helper.succeed();
    }

    private static boolean enough(Map<String, Integer> walked) {
        return List.of(Stairs.STRAIGHT, Stairs.SPIRAL, Stairs.LADDER).stream()
                .allMatch(kind -> walked.getOrDefault(kind, 0) >= ENOUGH);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "slopPoiStairs")
    public void noWaterRunsIntoACellar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Recipe recipe = recipe("cellar");
        List<List<BlockPos>> open = new ArrayList<>();
        List<BlockPos> walls = new ArrayList<>();
        List<ChunkPos> forced = new ArrayList<>();
        int at = 0;
        // With volumes above the cellar, and all below ground.
        for (String kind : List.of("slop_poi:surface", "slop_poi:underground")) {
            Plan plan = null;
            String reason = "no plan has a room below ground";
            for (long seed = 0; plan == null && seed < 100; seed++) {
                var result = Planner.standard().plan(of(recipe, kind), site(kind, 15, 15), seed);
                reason = result.reason().isEmpty() ? reason : result.reason();
                plan =
                        result.plan()
                                .filter(p -> p.rooms().stream().anyMatch(r -> r.floor() < 0))
                                .orElse(null);
            }
            helper.assertTrue(plan != null, "No cellar " + kind + ": " + reason);
            BlockPos origin = new BlockPos(20000 + 80 * at++, Y, 21000);
            BlockPos low = origin.offset(-3, -14, -3);
            BlockPos high = origin.offset(16, 0, 16);
            for (ChunkPos chunk :
                    ChunkPos.rangeClosed(new ChunkPos(origin.offset(6, 0, 6)), 2).toList()) {
                level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL);
                level.setChunkForced(chunk.x, chunk.z, true);
                forced.add(chunk);
            }
            // A tank of water all around where the cellar will be.
            for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
                boolean shell =
                        pos.getX() == low.getX()
                                || pos.getX() == high.getX()
                                || pos.getZ() == low.getZ()
                                || pos.getZ() == high.getZ()
                                || pos.getY() == low.getY();
                level.setBlock(pos, (shell ? Blocks.BARRIER : Blocks.WATER).defaultBlockState(), 2);
            }
            build(level, saved(recipe, plan, origin));
            List<BlockPos> cells = new ArrayList<>();
            for (Box box : openings(plan)) {
                for (int x = 0; x < box.width(); x++) {
                    for (int y = 0; y < box.height(); y++) {
                        for (int z = 0; z < box.length(); z++) {
                            Pos from = box.from();
                            BlockPos pos = origin.offset(from.x() + x, from.y() + y, from.z() + z);
                            if (pos.getY() < Y) {
                                cells.add(pos);
                            }
                        }
                    }
                }
            }
            open.add(cells);
        }
        helper.runAfterDelay(
                150,
                () -> {
                    open.forEach(cells -> {
                        helper.assertTrue(cells.size() > 20, "No cellar");
                        cells.forEach(pos ->
                                helper.assertTrue(
                                        level.getFluidState(pos).isEmpty(), "Water at " + pos));
                    });
                    // Only to show that the water would run in if it could: break a wall of each.
                    open.forEach(cells -> walls.add(wetWall(helper, level, cells)));
                    walls.forEach(wall -> level.setBlock(wall, Blocks.AIR.defaultBlockState(), 3));
                });
        helper.runAfterDelay(
                250,
                () -> {
                    walls.forEach(wall ->
                            helper.assertTrue(
                                    !level.getFluidState(wall).isEmpty(),
                                    "Water doesn't flow here at all: " + wall));
                    forced.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
                    helper.succeed();
                });
    }

    /** A wall of one block between an open cell and water. */
    private static BlockPos wetWall(
            GameTestHelper helper, ServerLevel level, List<BlockPos> cells) {
        for (BlockPos cell : cells) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos wall = cell.relative(side);
                if (level.getBlockState(cell).isAir()
                        && !level.getBlockState(wall).isAir()
                        && level.getFluidState(wall).isEmpty()
                        && !level.getFluidState(wall.relative(side)).isEmpty()) {
                    return wall;
                }
            }
        }
        helper.fail("No wall with water behind it");
        return cells.get(0);
    }

    /** Everything a builder carves out. */
    private static List<Box> openings(Plan plan) {
        List<Box> boxes = new ArrayList<>();
        plan.rooms().forEach(room -> boxes.add(room.box()));
        plan.doors()
                .forEach(door -> {
                    boxes.add(door.box());
                    boxes.addAll(door.passage());
                });
        // Steps and posts stand in these, and no water may be around them either.
        plan.stairs().forEach(stairs -> boxes.add(stairs.box()));
        return boxes;
    }

    /** The same place on another kind of site. */
    private static Recipe of(Recipe recipe, String kind) {
        Poi poi = recipe.poi();
        return new Recipe(
                recipe.id(),
                new Poi(
                        poi.purpose(),
                        poi.styles(),
                        poi.histories(),
                        SiteRules.of(kind),
                        poi.size(),
                        poi.rarity(),
                        poi.floors()),
                recipe.purpose(),
                recipe.shape(),
                recipe.rooms(),
                recipe.roomTags(),
                recipe.styles(),
                recipe.histories());
    }

    private static Recipe recipe(String name) {
        return SlopPoi.catalog().recipes().get("slop_poi_test:" + name);
    }

    private static Site site(String kind, int width, int length) {
        return new Site(kind, width, length, 30, Facing.SOUTH, List.of());
    }

    private static SavedPlace saved(Recipe recipe, Plan plan, BlockPos origin) {
        return new SavedPlace(
                origin,
                plan,
                recipe.styles().get(plan.theme().style()),
                // As broken as a place can be: the floors and stairs have to stand all the same.
                new History(1, List.of(), List.of(), 1));
    }

    /** Every room has a floor, except where stairs go through it. */
    private static void floorsAreWhole(
            GameTestHelper helper, ServerLevel level, Plan plan, BlockPos origin) {
        for (Room room : plan.rooms()) {
            Box box = room.box();
            for (int x = box.from().x(); x < box.from().x() + box.width(); x++) {
                for (int z = box.from().z(); z < box.from().z() + box.length(); z++) {
                    int atX = x;
                    int atZ = z;
                    BlockPos floor = origin.offset(x, box.from().y() - 1, z);
                    helper.assertTrue(
                            !level.getBlockState(floor).isAir()
                                    || plan.stairs().stream()
                                            .anyMatch(s -> Walk.inside(s.box(), atX, atZ)),
                            "A hole in the floor at " + floor + ", seed " + plan.seed());
                }
            }
        }
    }

    /** Chunk by chunk, out of order. */
    private static void build(ServerLevel level, SavedPlace place) {
        BlockPos from = place.origin();
        List<ChunkPos> chunks =
                new ArrayList<>(
                        ChunkPos.rangeClosed(
                                        new ChunkPos(from.offset(-2, 0, -2)),
                                        new ChunkPos(from.offset(50, 0, 50)))
                                .toList());
        Collections.shuffle(chunks, new Random(place.plan().seed()));
        chunks.forEach(chunk -> level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL));
        Prepared prepared = Prepared.of(place);
        for (ChunkPos chunk : chunks) {
            BoundingBox area =
                    new BoundingBox(
                            chunk.getMinBlockX(),
                            level.getMinBuildHeight(),
                            chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(),
                            level.getMaxBuildHeight() - 1,
                            chunk.getMaxBlockZ());
            PoiWorld.BUILDER.build(prepared, new WorldCanvas(level, area, place));
        }
    }

    /** One flight of one place. Cells and heights are the plan's. */
    private record Walk(
            GameTestHelper helper,
            ServerLevel level,
            Player player,
            Plan plan,
            BlockPos origin,
            Stairs stairs) {
        /** A cell to walk to. A climb ends once that height is reached, not before. */
        private record Point(int x, int z, int y) {}

        private Room room(boolean upper) {
            Room a = plan.rooms().stream().filter(r -> r.spot() == stairs.from()).findFirst().get();
            Room b = plan.rooms().stream().filter(r -> r.spot() == stairs.to()).findFirst().get();
            return (a.floor() > b.floor()) == upper ? a : b;
        }

        void both() {
            int low = stairs.box().from().y();
            int high = low + PlainBuilder.climb(stairs);
            List<Point> way = new ArrayList<>();
            switch (stairs.kind()) {
                case Stairs.STRAIGHT -> straight(way, low, high);
                case Stairs.SPIRAL -> spiral(way, low, high);
                default -> ladder(way, low, high);
            }
            walk(way);
            Collections.reverse(way);
            walk(way);
            free(way.get(0), room(true));
            free(way.get(way.size() - 1), room(false));
        }

        private void straight(List<Point> way, int low, int high) {
            Box box = stairs.box();
            Facing facing = stairs.facing();
            int x = box.from().x();
            int z = box.from().z();
            int lastX = x + box.width() - 1;
            int lastZ = z + box.length() - 1;
            switch (facing) {
                case NORTH -> {
                    way.add(new Point(x, z - 1, low));
                    way.add(new Point(x, lastZ + 1, high));
                }
                case SOUTH -> {
                    way.add(new Point(x, lastZ + 1, low));
                    way.add(new Point(x, z - 1, high));
                }
                case WEST -> {
                    way.add(new Point(x - 1, z, low));
                    way.add(new Point(lastX + 1, z, high));
                }
                case EAST -> {
                    way.add(new Point(lastX + 1, z, low));
                    way.add(new Point(x - 1, z, high));
                }
            }
        }

        private void spiral(List<Point> way, int low, int high) {
            PlainBuilder.Spiral spiral = PlainBuilder.Spiral.of(plan, stairs);
            int first = 2 * (low - spiral.base());
            int last = 2 * (high - spiral.base());
            // Onto a step from the floor beside the landing, and off one likewise.
            int from = first;
            List<Point> in = null;
            while (in == null && from <= first + 2) {
                in = off(spiral, from, low);
                from += in == null ? 1 : 0;
            }
            int to = last;
            List<Point> out = null;
            while (out == null && to <= last + 2) {
                out = off(spiral, to, high);
                to += out == null ? 1 : 0;
            }
            helper.assertTrue(in != null && out != null, "No way onto or off " + describe());
            Collections.reverse(in);
            way.addAll(in);
            for (int n = from; n <= to; n++) {
                way.add(new Point(spiral.x(n), spiral.z(n), -1));
            }
            way.addAll(out);
        }

        /**
         * The way from step n to the floor of the room: straight off it, or by a half step if it is
         * a block high there. Null if there is none.
         */
        private List<Point> off(PlainBuilder.Spiral spiral, int n, int y) {
            Point next = beside(spiral.x(n), spiral.z(n), y, spiral.middleX(), spiral.middleZ(), 1);
            if (next == null) {
                return null;
            }
            BlockState found = level.getBlockState(origin.offset(next.x(), y, next.z()));
            if (found.isAir()) {
                return new ArrayList<>(List.of(next));
            }
            Point floor = beside(next.x(), next.z(), y, spiral.middleX(), spiral.middleZ(), 1);
            if (floor == null
                    || !level.getBlockState(origin.offset(floor.x(), y, floor.z())).isAir()) {
                return null;
            }
            return new ArrayList<>(List.of(new Point(next.x(), next.z(), -1), floor));
        }

        private void ladder(List<Point> way, int low, int high) {
            int x = stairs.box().from().x();
            int z = stairs.box().from().z();
            Point in = beside(x, z, low, x, z, 0);
            Point out = beside(x, z, high, x, z, 0);
            helper.assertTrue(in != null && out != null, "No way onto or off " + describe());
            way.add(in);
            way.add(new Point(x, z, low));
            way.add(new Point(x, z, high));
            way.add(out);
        }

        /** A free cell of the room next to this one, outside the stairs. */
        private Point beside(int x, int z, int y, int middleX, int middleZ, int around) {
            Room room = room(y != stairs.box().from().y());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int nx = x + side.getStepX();
                int nz = z + side.getStepZ();
                if (Math.max(Math.abs(nx - middleX), Math.abs(nz - middleZ)) > around
                        && inside(room.box(), nx, nz)
                        && stands(nx, y, nz)) {
                    return new Point(nx, nz, y);
                }
            }
            return null;
        }

        private static boolean inside(Box box, int x, int z) {
            return x >= box.from().x()
                    && x < box.from().x() + box.width()
                    && z >= box.from().z()
                    && z < box.from().z() + box.length();
        }

        /** Whether a player can stand in this cell, on the floor or on half a step. */
        private boolean stands(int x, int y, int z) {
            for (double half : new double[] {0, 0.5}) {
                player.setPos(
                        origin.getX() + x + 0.5, origin.getY() + y + half, origin.getZ() + z + 0.5);
                BlockPos under = origin.offset(x, y - 1 + (half > 0 ? 1 : 0), z);
                BlockState floor = level.getBlockState(under);
                if (level.noCollision(player) && !floor.getCollisionShape(level, under).isEmpty()) {
                    return true;
                }
            }
            return false;
        }

        /**
         * From the foot of the stairs, every door of the room and its other stairs are in reach.
         */
        private void free(Point start, Room room) {
            Set<Long> seen = new HashSet<>();
            Deque<Point> next = new ArrayDeque<>(List.of(start));
            seen.add(BlockPos.asLong(start.x(), 0, start.z()));
            while (!next.isEmpty()) {
                Point here = next.remove();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int x = here.x() + side.getStepX();
                    int z = here.z() + side.getStepZ();
                    if (inside(room.box(), x, z)
                            && stands(x, start.y(), z)
                            && seen.add(BlockPos.asLong(x, 0, z))) {
                        next.add(new Point(x, z, start.y()));
                    }
                }
            }
            for (Door door : plan.doors()) {
                if (door.from() != room.spot() && door.to() != room.spot()) {
                    continue;
                }
                List<Box> way = new ArrayList<>(door.passage());
                way.add(door.box());
                helper.assertTrue(
                        seen.stream()
                                .anyMatch(cell ->
                                        way.stream()
                                                .anyMatch(box -> {
                                                    BlockPos pos = BlockPos.of(cell);
                                                    return inside(box, pos.getX() + 1, pos.getZ())
                                                            || inside(
                                                                    box, pos.getX() - 1, pos.getZ())
                                                            || inside(
                                                                    box, pos.getX(), pos.getZ() + 1)
                                                            || inside(
                                                                    box,
                                                                    pos.getX(),
                                                                    pos.getZ() - 1);
                                                })),
                        "A door of spot " + room.spot() + " is cut off from " + describe());
            }
        }

        private String describe() {
            return stairs.kind()
                    + " stairs "
                    + stairs.box()
                    + " facing "
                    + stairs.facing()
                    + " at "
                    + origin.toShortString()
                    + ", seed "
                    + plan.seed();
        }

        /**
         * Moves the player from cell to cell as the client would: it steps up 0.6, falls, and on a
         * ladder climbs at 0.2 and sinks at most 0.15 a tick.
         */
        private void walk(List<Point> way) {
            Point start = way.get(0);
            helper.assertTrue(
                    stands(start.x(), start.y(), start.z()),
                    "No floor at the start of " + describe());
            player.setPos(
                    origin.getX() + start.x() + 0.5,
                    origin.getY() + start.y(),
                    origin.getZ() + start.z() + 0.5);
            player.setOnGround(true);
            boolean up = way.get(way.size() - 1).y() > start.y();
            double fall = 0;
            for (int i = 1; i < way.size(); i++) {
                Point to = way.get(i);
                // The next point of a ladder is straight above or below: wait for the height.
                boolean climb = to.x() == way.get(i - 1).x() && to.z() == way.get(i - 1).z();
                // On the way into a shaft the height doesn't matter yet: up and down start at once.
                boolean shaft =
                        i + 1 < way.size()
                                && to.x() == way.get(i + 1).x()
                                && to.z() == way.get(i + 1).z();
                int ticks = 0;
                while (true) {
                    double dx = origin.getX() + to.x() + 0.5 - player.getX();
                    double dz = origin.getZ() + to.z() + 0.5 - player.getZ();
                    double dy = origin.getY() + to.y() - player.getY();
                    boolean there = Math.abs(dx) < 0.1 && Math.abs(dz) < 0.1;
                    if (climb
                            ? (up ? dy <= 0 : dy >= -0.25)
                            : there && (shaft || to.y() < 0 || Math.abs(dy) < 0.05)) {
                        break;
                    }
                    helper.assertTrue(
                            ticks++ < 200,
                            "Stuck at "
                                    + player.position()
                                    + " on the way "
                                    + (up ? "up " : "down ")
                                    + describe()
                                    + " way "
                                    + way
                                    + " blocks "
                                    + BlockPos.betweenClosedStream(
                                                    player.blockPosition().offset(-1, -1, -1),
                                                    player.blockPosition().offset(1, 2, 1))
                                            .filter(p -> !level.getBlockState(p).isAir())
                                            .map(p ->
                                                    p.subtract(origin).toShortString()
                                                            + "="
                                                            + level.getBlockState(p))
                                            .toList());
                    if (player.onClimbable()) {
                        // Off a ladder that goes on, a player holds on by sneaking.
                        boolean off = way.get(i - 1).x() != to.x() || way.get(i - 1).z() != to.z();
                        boolean left = i > 1 && stairs.kind().equals(Stairs.LADDER) && off;
                        fall = Math.max(fall, left ? 0 : -0.15);
                    }
                    player.move(
                            MoverType.SELF,
                            new Vec3(
                                    Math.max(-0.12, Math.min(0.12, dx)),
                                    fall,
                                    Math.max(-0.12, Math.min(0.12, dz))));
                    if (player.verticalCollision) {
                        fall = 0;
                    }
                    if (up && stairs.kind().equals(Stairs.LADDER) && player.onClimbable()) {
                        fall = 0.2;
                    }
                    fall = (fall - 0.08) * 0.98;
                }
            }
        }
    }
}
