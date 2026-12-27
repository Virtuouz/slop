package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The plain test castle in the ordinary Nether, made by the game's own world generation. */
public final class LargePlaceGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_poi_large");
    private static final int CASTLES =
            Math.max(1, Integer.parseInt("0" + System.getProperty("slop.poi.large")));

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40000, batch = "slopPoiLarge")
    public void aCastleStandsInTheNether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        next(helper, level, 0, 0);
    }

    /** One castle after the other, so that few chunks are held at a time. */
    private static void next(GameTestHelper helper, ServerLevel level, int spot, int built) {
        if (built == CASTLES) {
            helper.succeed();
            return;
        }
        helper.assertTrue(spot < 3 + 3 * CASTLES, "Only " + built + " castles at " + spot);
        long before = System.nanoTime();
        StructureStart start = start(level, "castle", spot);
        LOGGER.info("spot {}: start {} ms, {}", spot, millis(before), start.isValid());
        if (!start.isValid()) {
            next(helper, level, spot + 1, built);
            return;
        }
        SavedPlace place = ((PlanPiece) start.getPieces().get(0)).saved();
        BoundingBox box = start.getBoundingBox();
        alone(helper, level, start, place);
        List<ChunkPos> chunks =
                new ArrayList<>(
                        ChunkPos.rangeClosed(
                                        new ChunkPos(box.minX() >> 4, box.minZ() >> 4),
                                        new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                                .toList());
        // Out of order, to show that no chunk needs another one to be there first.
        Collections.shuffle(chunks, new Random(spot));
        long[] times = new long[chunks.size()];
        for (int i = 0; i < times.length; i++) {
            long from = System.nanoTime();
            level.getChunk(chunks.get(i).x, chunks.get(i).z, ChunkStatus.FULL);
            level.setChunkForced(chunks.get(i).x, chunks.get(i).z, true);
            times[i] = System.nanoTime() - from;
        }
        LOGGER.info(
                "spot {}: {} chunks {} ms, worst {} ms, at {}",
                spot,
                times.length,
                Arrays.stream(times).sum() / 1000000,
                Arrays.stream(times).max().orElse(0) / 1000000,
                place.origin().toShortString());
        // Time for lava to run in, if it can.
        helper.runAfterDelay(
                200,
                () -> {
                    try {
                        check(helper, level, place);
                    } finally {
                        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
                    }
                    next(helper, level, spot + 1, built + 1);
                });
    }

    /** No structure whose blocks are placed near it may touch it. */
    private static void alone(
            GameTestHelper helper,
            ServerLevel level,
            StructureStart castle,
            SavedPlace place) {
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
        ResourceKey<Structure> key =
                ResourceKey.create(
                        Registries.STRUCTURE,
                        ResourceLocation.fromNamespaceAndPath("test_castle", name));
        var structure =
                level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
        var placement =
                (RandomSpreadStructurePlacement)
                        level.getChunkSource()
                                .getGeneratorState()
                                .getPlacementsForStructure(structure)
                                .get(0);
        ChunkPos chunk =
                placement.getPotentialStructureChunk(
                        level.getSeed(), spot * placement.spacing(), 0);
        StructureStart start =
                level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
                        .getStartForStructure(structure.value());
        return start == null ? StructureStart.INVALID_START : start;
    }

    static BoundingBox box(BlockPos origin, Box box) {
        BlockPos from = origin.offset(box.from().x(), box.from().y(), box.from().z());
        return BoundingBox.fromCorners(
                from, from.offset(box.width() - 1, box.height() - 1, box.length() - 1));
    }

    static void check(GameTestHelper helper, ServerLevel level, SavedPlace place) {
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
                    .ifPresent(pos -> wrong.add(level.getBlockState(pos) + " at " + pos));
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

    private static boolean is(Marker marker, BlockPos origin, BlockPos pos) {
        return marker.kind() == Marker.Kind.FURNITURE
                && origin.offset(marker.pos().x(), marker.pos().y(), marker.pos().z()).equals(pos);
    }

    private static String name(Plan plan, int spot) {
        return plan.map().spots().get(spot).room().orElse("?");
    }
}
