package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The plain test castle in the ordinary Nether, made by the game's own world generation. */
public final class LargePlaceGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_poi_large");
    private static final int CASTLES =
            Math.max(1, Integer.parseInt("0" + System.getProperty("slop.poi.large")));

    /** What goes on next and when. The game's own delays can't be nested safely. */
    private static Runnable pending;

    private static long at;

    private static void later(GameTestHelper helper, int ticks, Runnable next) {
        pending = next;
        at = helper.getTick() + ticks;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40000, batch = "slopPoiLarge")
    public void aCastleStandsInTheNether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        pending = null;
        helper.onEachTick(() -> {
            if (pending != null && helper.getTick() >= at) {
                Runnable due = pending;
                pending = null;
                due.run();
            }
        });
        // The third lies in basalt deltas, whose lava once ran into its yard from a later chunk.
        next(helper, level, CASTLES == 1 ? 2 : 0, 0);
    }

    /** One castle after the other, so that few chunks are held at a time. */
    private static void next(GameTestHelper helper, ServerLevel level, int spot, int built) {
        if (built == CASTLES) {
            helper.succeed();
            return;
        }
        helper.assertTrue(spot < 3 + 3 * CASTLES, "Only " + built + " castles at " + spot);
        if (spot % 2 == 0) {
            started(helper, level, spot, built);
            return;
        }
        // As a player who comes near has it made: beside the server's ticks, which go on.
        List<ChunkPos> first = List.of(chunk(level, "castle", spot));
        load(
                helper,
                level,
                first,
                "spot " + spot + ": start beside the ticks",
                () -> {
                    hold(level, first, false);
                    started(helper, level, spot, built);
                });
    }

    private static void started(GameTestHelper helper, ServerLevel level, int spot, int built) {
        long before = System.nanoTime();
        StructureStart start = start(level, "castle", spot);
        LOGGER.info("spot {}: start {} ms, {}", spot, millis(before), start.isValid());
        if (!start.isValid()) {
            next(helper, level, spot + 1, built);
            return;
        }
        SavedPlace place = ((PlanPiece) start.getPieces().get(0)).saved();
        shared(helper, level, start, place);
        alone(helper, level, start, place);
        BoundingBox box = start.getBoundingBox();
        List<ChunkPos> chunks = chunks(box);
        Runnable castle =
                () ->
                        load(
                                helper,
                                level,
                                chunks,
                                "spot " + spot + ": castle at " + place.origin().toShortString(),
                                // Time for lava to run in, if it can.
                                () ->
                                        later(
                                                helper,
                                                200,
                                                () -> {
                                                    try {
                                                        check(helper, level, place);
                                                    } finally {
                                                        hold(level, chunks, false);
                                                    }
                                                    next(helper, level, spot + 1, built + 1);
                                                }));
        if (CASTLES < 3) {
            castle.run();
            return;
        }
        // The same land without a castle, to compare.
        List<ChunkPos> beside = chunks(box.moved(0, 0, 800));
        load(
                helper,
                level,
                beside,
                "spot " + spot + ": land beside it",
                () -> {
                    hold(level, beside, false);
                    castle.run();
                });
    }

    private static List<ChunkPos> chunks(BoundingBox box) {
        return ChunkPos.rangeClosed(
                        new ChunkPos(box.minX() >> 4, box.minZ() >> 4),
                        new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                .toList();
    }

    private static void hold(ServerLevel level, List<ChunkPos> chunks, boolean held) {
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, held));
    }

    /** Has chunks made while the server goes on, and logs how long its longest tick was. */
    private static void load(
            GameTestHelper helper,
            ServerLevel level,
            List<ChunkPos> chunks,
            String what,
            Runnable then) {
        long began = System.nanoTime();
        hold(level, chunks, true);
        wait(helper, level, chunks, what, then, began, System.nanoTime(), 0);
    }

    private static void wait(
            GameTestHelper helper,
            ServerLevel level,
            List<ChunkPos> chunks,
            String what,
            Runnable then,
            long began,
            long before,
            long longest) {
        later(
                helper,
                1,
                () -> {
                    long tick = Math.max(longest, millis(before));
                    if (chunks.stream()
                            .anyMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) == null)) {
                        long now = System.nanoTime();
                        wait(helper, level, chunks, what, then, began, now, tick);
                        return;
                    }
                    LOGGER.info(
                            "{}, {} chunks in {} ms, longest tick {} ms",
                            what,
                            chunks.size(),
                            millis(began),
                            tick);
                    then.run();
                });
    }

    /** Slop Core takes all who are inside for one group, by the tag and the boxes of the pieces. */
    private static void shared(
            GameTestHelper helper, ServerLevel level, StructureStart start, SavedPlace place) {
        TagKey<Structure> tag =
                TagKey.create(
                        Registries.STRUCTURE,
                        ResourceLocation.fromNamespaceAndPath("slop_core", "shared_place"));
        helper.assertTrue(structure(level, "castle").is(tag), "The castle isn't a shared place");
        BoundingBox pieces =
                BoundingBox.encapsulatingBoxes(
                                start.getPieces().stream().map(StructurePiece::getBoundingBox)
                                        ::iterator)
                        .orElseThrow();
        for (Grounds.Open open : place.plan().grounds().orElseThrow().open()) {
            BoundingBox box = box(place.origin(), open.box());
            helper.assertTrue(
                    pieces.isInside(new BlockPos(box.minX(), box.minY(), box.minZ()))
                            && pieces.isInside(new BlockPos(box.maxX(), box.minY(), box.maxZ())),
                    "Whoever stands in " + open.kind() + " isn't in the place");
        }
    }

    /** No structure whose blocks are placed near it may touch it. */
    private static void alone(
            GameTestHelper helper, ServerLevel level, StructureStart castle, SavedPlace place) {
        BoundingBox box = box(place.origin(), place.plan().grounds().orElseThrow().area());
        int around = 8 + 8;
        for (int x = castle.getChunkPos().x - around; x <= castle.getChunkPos().x + around; x++) {
            for (int z = castle.getChunkPos().z - around;
                    z <= castle.getChunkPos().z + around;
                    z++) {
                level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS)
                        .getAllStarts()
                        .forEach((structure, other) -> {
                            // Fossils are single bones in the rock.
                            boolean counts =
                                    other != castle
                                            && other.isValid()
                                            && structure.step()
                                                    != GenerationStep.Decoration
                                                            .UNDERGROUND_DECORATION;
                            helper.assertFalse(
                                    counts && other.getBoundingBox().intersects(box),
                                    other.getBoundingBox() + " stands in the castle " + box);
                        });
            }
        }
    }

    private static long millis(long before) {
        return (System.nanoTime() - before) / 1000000;
    }

    /** What the game made of the chunk that the castle's set chose. */
    static StructureStart start(ServerLevel level, String name, int spot) {
        ChunkPos chunk = chunk(level, name, spot);
        StructureStart start =
                level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
                        .getStartForStructure(structure(level, name).value());
        return start == null ? StructureStart.INVALID_START : start;
    }

    private static Holder<Structure> structure(ServerLevel level, String name) {
        ResourceKey<Structure> key =
                ResourceKey.create(
                        Registries.STRUCTURE,
                        ResourceLocation.fromNamespaceAndPath("test_castle", name));
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
    }

    private static ChunkPos chunk(ServerLevel level, String name, int spot) {
        var placement =
                (RandomSpreadStructurePlacement)
                        level.getChunkSource()
                                .getGeneratorState()
                                .getPlacementsForStructure(structure(level, name))
                                .get(0);
        return placement.getPotentialStructureChunk(level.getSeed(), spot * placement.spacing(), 0);
    }

    static BoundingBox box(BlockPos origin, Box box) {
        BlockPos from = origin.offset(box.from().x(), box.from().y(), box.from().z());
        return BoundingBox.fromCorners(
                from, from.offset(box.width() - 1, box.height() - 1, box.length() - 1));
    }

    /** Walks it by its real blocks, and looks for water and lava inside. */
    public static void check(GameTestHelper helper, ServerLevel level, SavedPlace place) {
        Plan plan = place.plan();
        Grounds grounds = plan.grounds().orElseThrow();
        BlockPos origin = place.origin();
        List<BoundingBox> free = new ArrayList<>();
        plan.rooms().forEach(room -> free.add(box(origin, room.box())));
        plan.doors().forEach(door -> free.add(box(origin, door.box())));
        plan.stairs().forEach(stairs -> free.add(box(origin, stairs.box())));
        grounds.open().forEach(open -> free.add(box(origin, open.box())));
        List<String> wrong = new ArrayList<>();
        for (BoundingBox box : free) {
            BlockPos.betweenClosedStream(box)
                    .filter(pos -> !level.getFluidState(pos).isEmpty())
                    .filter(pos ->
                            plan.markers().stream().noneMatch(fluid -> is(fluid, origin, pos)))
                    .findFirst()
                    .ifPresent(pos -> wrong.add(fluid(level, origin, pos.immutable())));
        }
        Opening way =
                plan.openings().stream()
                        .filter(opening -> opening.kind().equals("doorway"))
                        .findFirst()
                        .orElseThrow();
        Walker walker = new Walker(level, box(origin, grounds.area()).inflatedBy(1, 3, 1));
        walker.walk(box(origin, way.box()).getCenter().atY(origin.getY() + way.box().from().y()));
        for (Room room : plan.rooms()) {
            if (!walker.stoodIn(box(origin, room.box()))) {
                wrong.add("can't walk to " + name(plan, room.spot()) + " " + room.box());
            }
        }
        for (Grounds.Open open : grounds.open()) {
            if (!walker.stoodIn(box(origin, open.box()))) {
                wrong.add("can't walk to " + name(plan, open.spot()));
            }
        }
        for (Grounds.Post post : grounds.posts()) {
            BlockPos pos = origin.offset(post.pos().x(), post.pos().y(), post.pos().z());
            if (!walker.stoodIn(new BoundingBox(pos))) {
                BlockState there = level.getBlockState(pos);
                wrong.add("can't walk to the post " + post + ": " + there);
            }
        }
        LOGGER.info(
                "castle at {}: {} rooms, stood at {} spots, wrong {}",
                origin.toShortString(),
                plan.rooms().size(),
                walker.reached.size(),
                wrong.size());
        helper.assertTrue(
                wrong.isEmpty(),
                wrong.size()
                        + " at "
                        + origin
                        + ": "
                        + wrong.subList(0, Math.min(8, wrong.size())));
    }

    /** Where a fluid is, counted from the place's corner, and the sources it may come from. */
    private static String fluid(ServerLevel level, BlockPos origin, BlockPos pos) {
        List<String> sources = new ArrayList<>();
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-9, -1, -9), pos.offset(9, 60, 9))) {
            if (level.getFluidState(near).isSource() && sources.size() < 8) {
                sources.add(near.subtract(origin).toShortString());
            }
        }
        return level.getBlockState(pos)
                + " at "
                + pos.subtract(origin).toShortString()
                + " in "
                + level.getBiome(pos).getRegisteredName()
                + ", sources "
                + sources;
    }

    private static boolean is(Marker marker, BlockPos origin, BlockPos pos) {
        return marker.kind() == Marker.Kind.FURNITURE
                && origin.offset(marker.pos().x(), marker.pos().y(), marker.pos().z()).equals(pos);
    }

    private static String name(Plan plan, int spot) {
        return plan.map().spots().get(spot).room().orElse("?");
    }
}
