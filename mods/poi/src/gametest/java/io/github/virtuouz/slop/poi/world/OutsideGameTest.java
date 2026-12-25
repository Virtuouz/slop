package io.github.virtuouz.slop.poi.world;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import io.github.virtuouz.slop.poi.world.outside.Surveyor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * The outside of many plans, drawn into memory on made-up land: no holes in roofs, no windows into
 * the ground, nothing floating, a way to the door from the land around, and no water let in.
 */
public final class OutsideGameTest implements FabricGameTest {
    private static final List<String> PLACES =
            List.of(
                    "keep_gloom",
                    "keep_timber",
                    "keep_pale",
                    "palace_gloom",
                    "palace_timber",
                    "palace_pale");

    private static final int PLANS_EACH = 6;

    /** Kinds of made-up land, as the first free y of a column, flat ground giving 1. */
    private static final List<IntBinaryOperator> LAND =
            List.of(
                    (x, z) -> 1,
                    (x, z) -> 1 + Math.floorDiv(x - 10, 6),
                    (x, z) -> 1 + Math.floorDiv(10 - z, 5),
                    (x, z) -> x < -2 || z < -2 ? -3 : 1);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void roofsAreClosed(GameTestHelper helper) {
        int plans = 0;
        for (String name : PLACES) {
            Recipe recipe = OutsideSamples.recipe(name);
            for (long seed = 0; seed < PLANS_EACH; seed++) {
                // Whole roofs only: neither the ruined shape nor any damage.
                Drawn drawn = Drawn.of(recipe, seed, LAND.get(0), LAND.get(0), true);
                if (drawn != null) {
                    plans++;
                    roofs(helper, drawn, name + " " + seed);
                }
            }
        }
        enough(helper, plans);
    }

    /**
     * A leaning spire overhangs itself on one side, so it is only checked for a way in: the loft in
     * the middle of the tallest part stays dark.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void aLeaningSpireIsClosed(GameTestHelper helper) {
        Recipe recipe = OutsideSamples.recipe("keep_pale");
        int plans = 0;
        for (long seed = 0; seed < 12; seed++) {
            Drawn drawn = Drawn.of(recipe, seed, LAND.get(0), LAND.get(0), true, true);
            if (drawn == null) {
                continue;
            }
            plans++;
            Box box =
                    drawn.plan.volumes().stream()
                            .map(Volume::box)
                            .max(Comparator.comparingInt(b -> b.from().y() + b.height()))
                            .orElseThrow();
            BlockPos loft =
                    new BlockPos(
                            box.from().x() + box.width() / 2,
                            box.from().y() + box.height(),
                            box.from().z() + box.length() / 2);
            helper.assertTrue(!drawn.sky().contains(loft), "An open spire, keep_pale " + seed);
        }
        helper.assertTrue(plans >= 6, "Only " + plans + " plans");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void nothingIsAfloat(GameTestHelper helper) {
        int plans = 0;
        int windows = 0;
        for (String name : PLACES) {
            Recipe recipe = OutsideSamples.recipe(name);
            for (long seed = 0; seed < PLANS_EACH; seed++) {
                IntBinaryOperator land = LAND.get((int) (seed % LAND.size()));
                Drawn drawn = Drawn.of(recipe, seed, land, land, false);
                if (drawn != null) {
                    plans++;
                    nothingFloats(helper, drawn, name + " " + seed);
                    windows += windows(helper, drawn, name + " " + seed);
                }
            }
        }
        helper.assertTrue(windows > 50, "Only " + windows + " windows");
        enough(helper, plans);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void doorIsReached(GameTestHelper helper) {
        int plans = 0;
        for (String name : PLACES) {
            Recipe recipe = OutsideSamples.recipe(name);
            for (long seed = 0; seed < PLANS_EACH; seed++) {
                IntBinaryOperator measured = LAND.get((int) (seed % LAND.size()));
                // The land is not quite what was measured, as after trees, caves and smoothing.
                int off = (int) (seed % 7) - 3;
                int side = recipe.poi().size().width().max();
                IntBinaryOperator real =
                        (x, z) -> {
                            // It drifts off by a block for each block away from the site.
                            int out = Math.max(Math.max(-x, x - side), Math.max(-z, z - side));
                            int far = Math.max(0, out - 2);
                            return measured.applyAsInt(x, z)
                                    + Integer.signum(off) * Math.min(Math.abs(off), far);
                        };
                Drawn drawn = Drawn.of(recipe, seed, measured, real, false);
                if (drawn != null) {
                    plans++;
                    reached(helper, drawn, name + " " + seed);
                }
            }
        }
        enough(helper, plans);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void aBuriedDoorIsDugOut(GameTestHelper helper) {
        Recipe recipe = OutsideSamples.recipe("keep_gloom");
        int plans = 0;
        for (long seed = 0; seed < 12; seed++) {
            // A hill of rock all around the place, higher than the door.
            IntBinaryOperator hill =
                    (x, z) -> {
                        int out = Math.max(Math.max(-x, x - 18), Math.max(-z, z - 18));
                        return out <= 0 ? 1 : Math.max(1, Math.min(5, 9 - out / 2));
                    };
            Drawn drawn = Drawn.of(recipe, seed, hill, hill, false);
            if (drawn != null) {
                plans++;
                reached(helper, drawn, "buried " + seed);
            }
        }
        enough(helper, plans);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void aDryWayDown(GameTestHelper helper) {
        Recipe recipe = OutsideSamples.recipe("deep_gloom");
        int plans = 0;
        for (long seed = 0; seed < 16; seed++) {
            int up = 12 + (int) (seed % 9) * 3;
            IntBinaryOperator land = (x, z) -> up;
            Drawn drawn = Drawn.of(recipe, seed, land, land, false);
            if (drawn == null) {
                continue;
            }
            plans++;
            helper.assertTrue(drawn.setting.up().isPresent(), "No way down " + seed);
            reached(helper, drawn, "underground " + seed);
        }
        enough(helper, plans);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void pathsStayDry(GameTestHelper helper) {
        Recipe recipe = OutsideSamples.recipe("keep_gloom");
        int lined = 0;
        for (long seed = 0; seed < 12; seed++) {
            // A shore: the land falls away below the water, which stands at y 2.
            IntBinaryOperator land =
                    (x, z) -> {
                        int out = Math.max(Math.max(-x, x - 18), Math.max(-z, z - 18));
                        return out <= 3 ? 1 : -4;
                    };
            Drawn drawn = Drawn.of(recipe, seed, land, land, false, 3);
            if (drawn == null) {
                continue;
            }
            lined += drawn.setting.lined().size();
            for (Map.Entry<BlockPos, BlockState> entry : drawn.blocks.entrySet()) {
                if (!entry.getValue().isAir()) {
                    continue;
                }
                for (Direction side : Direction.values()) {
                    BlockPos next = entry.getKey().relative(side);
                    helper.assertTrue(
                            drawn.blocks.containsKey(next) || !drawn.water(next),
                            "Water flows in at " + next + " of " + seed);
                }
            }
        }
        SlopPoi.LOGGER.info("Lined blocks of paths at the shore: {}", lined);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "slopPoiOutside")
    public void roomsStayAsTheInsideDrewThem(GameTestHelper helper) {
        int places = 0;
        for (String name : List.of("keep_gloom", "keep_timber", "keep_pale")) {
            Recipe recipe = OutsideSamples.recipe(name);
            for (long seed = 0; seed < 6; seed++) {
                Drawn drawn = Drawn.of(recipe, seed, (x, z) -> 1, (x, z) -> 1, false);
                if (drawn == null) {
                    continue;
                }
                places++;
                Drawn plain = new Drawn();
                new PlainBuilder().build(Prepared.of(drawn.place), plain);
                for (Room room : drawn.plan.rooms()) {
                    Box box = room.box();
                    for (int x = 0; x < box.width(); x++) {
                        for (int y = 0; y < box.height(); y++) {
                            for (int z = 0; z < box.length(); z++) {
                                BlockPos at =
                                        new BlockPos(
                                                box.from().x() + x,
                                                box.from().y() + y,
                                                box.from().z() + z);
                                helper.assertTrue(
                                        Objects.equals(drawn.blocks.get(at), plain.blocks.get(at)),
                                        "The outside changed " + at + " of " + name + " " + seed);
                            }
                        }
                    }
                }
            }
        }
        helper.assertTrue(places > 6, "Hardly any places");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "slopPoiLeaves")
    public void leavesAreTakenOffTheWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Drawn drawn = null;
        Recipe recipe = OutsideSamples.recipe("keep_gloom");
        for (long seed = 0; drawn == null && seed < 12; seed++) {
            drawn = Drawn.of(recipe, seed, (x, z) -> 1, (x, z) -> 1, false);
        }
        helper.assertTrue(drawn != null, "No place");
        SavedPlace place =
                new SavedPlace(
                        new BlockPos(20000, 100, 25000),
                        drawn.plan,
                        drawn.place.style(),
                        drawn.place.history(),
                        drawn.place.setting());
        List<BlockPos> way = OutsideBuilder.walked(place);
        helper.assertTrue(way.size() > 30, "Hardly any way");
        BlockState wild = Blocks.OAK_LEAVES.defaultBlockState();
        BlockState placed = wild.setValue(LeavesBlock.PERSISTENT, true);
        for (int i = 0; i < way.size(); i++) {
            level.setBlock(way.get(i), i == 0 ? placed : wild, Block.UPDATE_CLIENTS);
        }
        way.stream()
                .map(ChunkPos::new)
                .distinct()
                .forEach(chunk -> WayLeaves.cut(level, place, chunk));
        for (int i = 0; i < way.size(); i++) {
            BlockState now = level.getBlockState(way.get(i));
            helper.assertTrue(i == 0 ? now.equals(placed) : now.isAir(), "Wrong at " + way.get(i));
        }
        way.forEach(pos -> level.removeBlock(pos, false));
        helper.succeed();
    }

    /**
     * {@code saved149.json} was written by the mod before it had an outside, then brought to plan
     * version 2 by hand.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "slopPoiOutside")
    public void anOlderPlaceIsBuiltAsBefore(GameTestHelper helper) {
        var read =
                SavedPlace.CODEC.parse(
                        JsonOps.INSTANCE, JsonParser.parseString(OutsideSamples.older()));
        helper.assertTrue(read.result().isPresent(), "Can't be read: " + read);
        SavedPlace place = read.result().get();
        helper.assertTrue(place.setting().isEmpty(), "Something was measured");
        Drawn now = new Drawn();
        PoiWorld.BUILDER.build(Prepared.of(place), now);
        Drawn before = new Drawn();
        new PlainBuilder().build(Prepared.of(place), before);
        helper.assertTrue(now.blocks.size() > 500, "Hardly anything built");
        helper.assertTrue(now.blocks.equals(before.blocks), "Built differently");
        helper.succeed();
    }

    /**
     * A player, who never jumps, walks the way down and back up, and a path that climbs, built into
     * the world high in the air.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "slopPoiWayDown")
    public void thePathAndTheWayDownAreWalked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int places = 0;
        for (long seed = 0; seed < 24 && places < 8; seed++) {
            boolean under = places % 2 == 0;
            Recipe recipe = OutsideSamples.recipe(under ? "deep_gloom" : "keep_gloom");
            int up = 14 + (int) (seed % 7) * 3;
            int slope = seed % 2 == 0 ? 1 : -1;
            IntBinaryOperator land =
                    under
                            ? (x, z) -> up
                            : (x, z) -> {
                                int out = Math.max(Math.max(-x, x - 18), Math.max(-z, z - 18));
                                return 1 + slope * Math.max(0, out - 1);
                            };
            Drawn drawn = Drawn.of(recipe, seed, land, land, false);
            if (drawn == null) {
                continue;
            }
            BlockPos origin = new BlockPos(20000 + 128 * places++, 100, 24000);
            List<ChunkPos> chunks =
                    ChunkPos.rangeClosed(new ChunkPos(origin.offset(10, 0, 10)), 4).toList();
            chunks.forEach(chunk -> level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL));
            drawn.blocks.forEach((pos, state) -> level.setBlock(origin.offset(pos), state, 2));
            Opening door = drawn.plan.openings().get(0);
            Direction front = Direction.valueOf(door.facing().name());
            Pos from = door.box().from();
            // The outermost block of the doorway.
            BlockPos at =
                    new BlockPos(
                            from.x() + (front == Direction.EAST ? door.box().width() - 1 : 0),
                            from.y(),
                            from.z() + (front == Direction.SOUTH ? door.box().length() - 1 : 0));
            if (front.getAxis() == Direction.Axis.Z) {
                at = at.offset(door.box().width() / 2, 0, 0);
            } else {
                at = at.offset(0, 0, door.box().length() / 2);
            }
            List<BlockPos> way = new ArrayList<>();
            way.add(at);
            if (under) {
                BlockPos middle = at.relative(front, 4);
                way.add(at.relative(front, 3));
                // Around the post, from the foot of the stair to its head.
                int[][] ring = {
                    {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
                };
                int start = 0;
                for (int i = 0; i < 8; i += 2) {
                    if (ring[i][0] == -front.getStepX() && ring[i][1] == -front.getStepZ()) {
                        start = i;
                    }
                }
                int[] last = ring[start];
                for (int n = 1; n <= 2 * (up - at.getY()); n++) {
                    last = ring[(start + n) % 8];
                    way.add(middle.offset(last[0], 0, last[1]));
                }
                way.add(middle.offset(3 * last[0], up - middle.getY(), 3 * last[1]));
            } else {
                for (int i = 0; i < drawn.setting.path().size(); i++) {
                    way.add(at.relative(front, i + 1).atY(drawn.setting.path().get(i)));
                }
            }
            walk(helper, level, player, origin, way, seed);
            Collections.reverse(way);
            walk(helper, level, player, origin, way, seed);
        }
        helper.assertTrue(places >= 6, "Only " + places + " places");
        helper.succeed();
    }

    /**
     * Moves as a client would, stepping up half blocks and falling; the end's height is checked.
     */
    private static void walk(
            GameTestHelper helper,
            ServerLevel level,
            Player player,
            BlockPos origin,
            List<BlockPos> way,
            long seed) {
        BlockPos first = origin.offset(way.get(0));
        // Onto whatever is there: up out of a slab or a stair, then it falls onto it.
        double lift = 0;
        do {
            player.setPos(first.getX() + 0.5, first.getY() + lift, first.getZ() + 0.5);
            lift += 0.5;
        } while (lift <= 1.5 && !level.noCollision(player));
        player.setOnGround(true);
        double fall = -0.08;
        for (int i = 1; i < way.size(); i++) {
            BlockPos to = origin.offset(way.get(i));
            int ticks = 0;
            while (true) {
                double dx = to.getX() + 0.5 - player.getX();
                double dz = to.getZ() + 0.5 - player.getZ();
                if (Math.abs(dx) < 0.1 && Math.abs(dz) < 0.1) {
                    break;
                }
                helper.assertTrue(
                        ticks++ < 100,
                        "Stuck at "
                                + player.position().subtract(Vec3.atLowerCornerOf(origin))
                                + " towards "
                                + way.get(i)
                                + " of "
                                + seed);
                player.move(
                        MoverType.SELF,
                        new Vec3(
                                Math.max(-0.12, Math.min(0.12, dx)),
                                fall,
                                Math.max(-0.12, Math.min(0.12, dz))));
                fall = player.verticalCollision ? -0.08 : (fall - 0.08) * 0.98;
            }
        }
        for (int tick = 0; tick < 40; tick++) {
            player.move(MoverType.SELF, new Vec3(0, -0.2, 0));
        }
        int meant = origin.getY() + way.get(way.size() - 1).getY();
        // The last cell may be a stair, on whose high half one stands a block above its height.
        helper.assertTrue(
                player.getY() - meant >= -0.6 && player.getY() - meant <= 1,
                "At height "
                        + (player.getY() - origin.getY())
                        + ", not "
                        + way.get(way.size() - 1));
    }

    private static void enough(GameTestHelper helper, int plans) {
        SlopPoi.LOGGER.info("Checked {} plans", plans);
        helper.assertTrue(plans >= 8, "Only " + plans + " plans");
        helper.succeed();
    }

    /** The space under every roof can't be reached from the open sky. */
    private static void roofs(GameTestHelper helper, Drawn drawn, String what) {
        Set<BlockPos> sky = drawn.sky();
        for (Volume volume : drawn.plan.volumes()) {
            Box box = volume.box();
            int top = box.from().y() + box.height() - 1;
            for (int x = box.from().x(); x < box.from().x() + box.width(); x++) {
                for (int z = box.from().z(); z < box.from().z() + box.length(); z++) {
                    if (drawn.besideTaller(volume, x, z)) {
                        continue;
                    }
                    int roof = top;
                    for (int y = top; y < top + 30; y++) {
                        if (drawn.built(new BlockPos(x, y, z))) {
                            roof = y;
                        }
                    }
                    helper.assertTrue(
                            drawn.built(new BlockPos(x, top, z)) || roof > top,
                            "A hole over " + x + " " + z + " of " + what);
                    // A turret's spire overhangs the roof beside it: open air under it is no hole.
                    if (underSpire(drawn, x, z)) {
                        continue;
                    }
                    for (int y = top + 1; y < roof; y++) {
                        helper.assertTrue(
                                !sky.contains(new BlockPos(x, y, z)),
                                "The sky gets under the roof at "
                                        + x
                                        + " "
                                        + y
                                        + " "
                                        + z
                                        + " of "
                                        + what);
                    }
                }
            }
        }
    }

    /** Whether the column is within the two blocks a turret on some corner reaches out. */
    private static boolean underSpire(Drawn drawn, int x, int z) {
        return drawn.plan.volumes().stream()
                .map(Volume::box)
                .anyMatch(box -> {
                    int fromX = x - box.from().x();
                    int fromZ = z - box.from().z();
                    boolean atX = Math.abs(fromX) <= 2 || Math.abs(fromX - box.width() + 1) <= 2;
                    boolean atZ = Math.abs(fromZ) <= 2 || Math.abs(fromZ - box.length() + 1) <= 2;
                    return atX && atZ;
                });
    }

    private static void nothingFloats(GameTestHelper helper, Drawn drawn, String what) {
        Set<BlockPos> held = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        drawn.blocks.forEach((pos, state) -> {
            if (!state.isAir() && pos.getY() <= drawn.land.applyAsInt(pos.getX(), pos.getZ())) {
                held.add(pos);
                next.add(pos);
            }
        });
        while (!next.isEmpty()) {
            BlockPos at = next.pop();
            // Edges count, as stairs hold on to each other by them.
            for (BlockPos near :
                    BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (drawn.built(near) && held.add(near.immutable())) {
                    next.add(near.immutable());
                }
            }
        }
        drawn.blocks.forEach((pos, state) -> {
            if (!state.isAir() && !held.contains(pos)) {
                helper.fail("Floating " + state + " at " + pos + " of " + what);
            }
        });
    }

    private static int windows(GameTestHelper helper, Drawn drawn, String what) {
        int found = 0;
        for (Volume volume : drawn.plan.volumes()) {
            Box box = volume.box();
            int x0 = box.from().x();
            int z0 = box.from().z();
            int x1 = x0 + box.width() - 1;
            int z1 = z0 + box.length() - 1;
            for (Map.Entry<BlockPos, BlockState> entry : drawn.blocks.entrySet()) {
                BlockPos pos = entry.getKey();
                if (!entry.getValue().is(Blocks.IRON_BARS)
                        || pos.getY() < box.from().y()
                        || pos.getY() > box.from().y() + box.height() - 1) {
                    continue;
                }
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    boolean onSide =
                            switch (side) {
                                case NORTH -> pos.getZ() == z0;
                                case SOUTH -> pos.getZ() == z1;
                                case WEST -> pos.getX() == x0;
                                default -> pos.getX() == x1;
                            };
                    boolean along =
                            side.getAxis() == Direction.Axis.Z
                                    ? pos.getX() > x0 && pos.getX() < x1
                                    : pos.getZ() > z0 && pos.getZ() < z1;
                    BlockPos out = pos.relative(side);
                    if (!onSide || !along || drawn.inVolume(out)) {
                        continue;
                    }
                    found++;
                    BlockState beyond = drawn.blocks.get(out);
                    helper.assertTrue(
                            out.getY() >= drawn.land.applyAsInt(out.getX(), out.getZ())
                                    && (beyond == null
                                            || !beyond.isSolidRender(
                                                    EmptyBlockGetter.INSTANCE, out)),
                            "A window into " + beyond + " at " + pos + " of " + what);
                }
            }
        }
        return found;
    }

    /**
     * Walks from the land around to the door, up one block and down three at most. Blocks of any
     * shape count as whole, walls and fences as too high to get onto.
     */
    private static void reached(GameTestHelper helper, Drawn drawn, String what) {
        Opening door = drawn.plan.openings().get(0);
        Pos from = door.box().from();
        Set<BlockPos> goals = new HashSet<>();
        for (int x = 0; x < door.box().width(); x++) {
            for (int z = 0; z < door.box().length(); z++) {
                goals.add(new BlockPos(from.x() + x, from.y(), from.z() + z));
            }
        }
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        for (int i = -28; i <= 70; i++) {
            for (BlockPos edge :
                    List.of(
                            new BlockPos(i, 0, -28),
                            new BlockPos(i, 0, 70),
                            new BlockPos(-28, 0, i),
                            new BlockPos(70, 0, i))) {
                BlockPos start = edge.atY(drawn.real.applyAsInt(edge.getX(), edge.getZ()));
                if (drawn.standable(start) && seen.add(start)) {
                    next.add(start);
                }
            }
        }
        while (!next.isEmpty()) {
            BlockPos at = next.pop();
            if (goals.contains(at)) {
                return;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int rise = 1; rise >= -3; rise--) {
                    BlockPos to = at.relative(side).above(rise);
                    boolean room =
                            rise <= 0
                                    ? !drawn.solid(at.relative(side).above(1))
                                    : !drawn.solid(at.above(2));
                    if (to.getX() >= -28
                            && to.getX() <= 70
                            && to.getZ() >= -28
                            && to.getZ() <= 70
                            && room
                            && drawn.standable(to)
                            && seen.add(to)) {
                        next.add(to);
                    }
                }
            }
        }
        helper.fail("The door can't be reached: " + what);
    }

    /** One plan, drawn onto made-up land. */
    private static final class Drawn implements Canvas {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        Plan plan;
        Setting setting;
        SavedPlace place;

        /** The land that was measured, and the land there is. */
        IntBinaryOperator land;

        IntBinaryOperator real;
        private int sea = Integer.MIN_VALUE;

        static Drawn of(
                Recipe recipe,
                long seed,
                IntBinaryOperator land,
                IntBinaryOperator real,
                boolean whole) {
            return of(recipe, seed, land, real, whole, Integer.MIN_VALUE);
        }

        static Drawn of(
                Recipe recipe,
                long seed,
                IntBinaryOperator land,
                IntBinaryOperator real,
                boolean whole,
                boolean leaning) {
            return of(recipe, seed, land, real, whole, leaning, Integer.MIN_VALUE);
        }

        static Drawn of(
                Recipe recipe,
                long seed,
                IntBinaryOperator land,
                IntBinaryOperator real,
                boolean whole,
                int sea) {
            return of(recipe, seed, land, real, whole, false, sea);
        }

        static Drawn of(
                Recipe recipe,
                long seed,
                IntBinaryOperator land,
                IntBinaryOperator real,
                boolean whole,
                boolean leaning,
                int sea) {
            int side = recipe.poi().size().width().max();
            boolean under = recipe.poi().site().kind().equals("slop_poi:underground");
            Site site = OutsideSamples.site(recipe, side, seed, land);
            Plan plan = OutsideSamples.plan(recipe, site, seed).plan().orElse(null);
            if (plan == null) {
                return null;
            }
            Drawn drawn = new Drawn();
            drawn.plan = plan;
            drawn.land = land;
            drawn.real = real;
            drawn.sea = sea;
            drawn.setting =
                    Surveyor.survey(drawn.columns(land, under), recipe, site, plan, (x, z) -> true);
            Style style = recipe.styles().get(plan.theme().style());
            History history = recipe.histories().get(plan.theme().history());
            if (whole) {
                style =
                        new Style(
                                style.blocks(),
                                style.roofShapes().stream()
                                        .filter(s -> !s.id().equals("slop_poi:ruined"))
                                        .map(s -> new Weighted(s.id(), s.weight()))
                                        .toList(),
                                style.windowShapes(),
                                // No features either, or else a leaning spire on every place.
                                style.outside()
                                        .map(o ->
                                                new Exterior(
                                                        o.walls(),
                                                        o.roof(),
                                                        o.windows(),
                                                        leaning
                                                                ? List.of(
                                                                        new Exterior.Feature(
                                                                                "slop_poi:leaning_spire",
                                                                                1,
                                                                                List.of()))
                                                                : List.of())));
                history = new History(0, history.mobs(), history.loot(), history.light());
            }
            drawn.place =
                    new SavedPlace(BlockPos.ZERO, plan, style, history, Optional.of(drawn.setting));
            PoiWorld.BUILDER.build(Prepared.of(drawn.place), drawn);
            return drawn;
        }

        private Surveyor.Land columns(IntBinaryOperator ground, boolean under) {
            return new Surveyor.Land() {
                @Override
                public BlockState at(int x, int y, int z) {
                    if (y < ground.applyAsInt(x, z)) {
                        return Blocks.STONE.defaultBlockState();
                    }
                    return y < sea
                            ? Blocks.WATER.defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                }

                @Override
                public int bottom() {
                    return -64;
                }

                @Override
                public int top() {
                    return 128;
                }

                @Override
                public int sea() {
                    return sea == Integer.MIN_VALUE ? -64 : sea - 1;
                }
            };
        }

        boolean water(BlockPos pos) {
            return pos.getY() < sea && pos.getY() >= real.applyAsInt(pos.getX(), pos.getZ());
        }

        boolean built(BlockPos pos) {
            BlockState state = blocks.get(pos);
            return state != null && !state.isAir();
        }

        boolean solid(BlockPos pos) {
            BlockState state = blocks.get(pos);
            if (state == null) {
                return pos.getY() < real.applyAsInt(pos.getX(), pos.getZ());
            }
            return !state.getCollisionShape(EmptyBlockGetter.INSTANCE, pos).isEmpty()
                    && !state.is(Blocks.LADDER);
        }

        boolean standable(BlockPos pos) {
            BlockState under = blocks.get(pos.below());
            boolean high =
                    under != null
                            && (under.getBlock() instanceof WallBlock
                                    || under.getBlock() instanceof FenceBlock);
            return !high && solid(pos.below()) && !solid(pos) && !solid(pos.above());
        }

        boolean inVolume(BlockPos pos) {
            return plan.volumes().stream()
                    .anyMatch(volume -> {
                        Box box = volume.box();
                        Pos from = box.from();
                        return pos.getX() >= from.x()
                                && pos.getX() < from.x() + box.width()
                                && pos.getY() >= from.y()
                                && pos.getY() < from.y() + box.height()
                                && pos.getZ() >= from.z()
                                && pos.getZ() < from.z() + box.length();
                    });
        }

        /** Where the eaves of a taller roof hang over, with open air between the two. */
        boolean besideTaller(Volume volume, int x, int z) {
            int top = volume.box().from().y() + volume.box().height();
            return plan.volumes().stream()
                    .anyMatch(other -> {
                        Box box = other.box();
                        return other != volume
                                && box.from().y() + box.height() > top
                                && x >= box.from().x() - 2
                                && x < box.from().x() + box.width() + 2
                                && z >= box.from().z() - 2
                                && z < box.from().z() + box.length() + 2;
                    });
        }

        /** All the air that the open sky above the place reaches. */
        Set<BlockPos> sky() {
            Set<BlockPos> sky = new HashSet<>();
            Deque<BlockPos> next = new ArrayDeque<>();
            BlockPos start = new BlockPos(-8, 70, -8);
            sky.add(start);
            next.add(start);
            while (!next.isEmpty()) {
                BlockPos at = next.pop();
                for (Direction side : Direction.values()) {
                    BlockPos to = at.relative(side);
                    if (to.getX() >= -8
                            && to.getX() <= 50
                            && to.getZ() >= -8
                            && to.getZ() <= 50
                            && to.getY() >= 0
                            && to.getY() <= 70
                            && !built(to)
                            && sky.add(to)) {
                        next.add(to);
                    }
                }
            }
            return sky;
        }

        @Override
        public int minX() {
            return -64;
        }

        @Override
        public int maxX() {
            return 128;
        }

        @Override
        public int minZ() {
            return -64;
        }

        @Override
        public int maxZ() {
            return 128;
        }

        /** As a world does: what holds water back stays. */
        @Override
        public void clear(int x, int y, int z) {
            BlockPos at = new BlockPos(x, y, z);
            for (Direction side : Direction.values()) {
                if (water(at.relative(side))) {
                    return;
                }
            }
            if (!water(at)) {
                set(x, y, z, Blocks.AIR.defaultBlockState());
            }
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            blocks.put(new BlockPos(x, y, z), state);
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            set(x, y, z, Blocks.CHEST.defaultBlockState());
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {}
    }
}
