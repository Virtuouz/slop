package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The families where the game itself puts them: on the Overworld's land, which the test world has
 * in place of the Nether. -PplaceSpots=800 looks at that many spots of each tier instead of a few.
 */
public final class FamilyGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");
    private static final int SPOTS = Integer.getInteger("slop.places.spots", 160);

    /** How many of a family are built and looked at. */
    private static final int EACH = 2;

    /** How far the ground beside the walls may be above or below the floor, after the shaping. */
    private static final int STEP = 4;

    /** The same for a house: the slope its site may have and two more. It stands on a footing. */
    private static final int SLOPE = 8;

    record Found(String family, StructureStart start) {}

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 24000, batch = "slopPlacesScenes")
    public void scenesStandOnTheLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        List<String> wrong = new ArrayList<>();
        Map<String, List<Found>> found = natural(level, "slop_places:scenes");
        for (Found one : some(found)) {
            // The start's own box is wider, by what the shaping of the land needs.
            BoundingBox box = one.start().getPieces().get(0).getBoundingBox();
            load(level, box);
            land(level, one, box, box.minY() + 1, STEP, wrong);
            int floating = 0;
            for (var piece : one.start().getPieces()) {
                int floor =
                        piece.getBoundingBox().minY()
                                + ((PoolElementStructurePiece) piece).getGroundLevelDelta();
                for (BlockPos pos : columns(piece.getBoundingBox(), floor)) {
                    if (!level.getBlockState(pos).isAir()
                            && level.getBlockState(pos.below())
                                    .getCollisionShape(level, pos.below())
                                    .isEmpty()
                            && level.getBlockState(pos).isSolidRender(level, pos)) {
                        floating++;
                    }
                }
            }
            if (floating > 0) {
                wrong.add(one.family() + " has " + floating + " blocks over nothing at " + at(box));
            }
        }
        end(helper, found, wrong);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 24000, batch = "slopPlacesPlaces")
    public void placesAreBuiltAsPlanned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        List<String> wrong = new ArrayList<>();
        Map<String, List<Found>> found = natural(level, "slop_poi:places");
        for (Found one : some(found)) {
            SavedPlace place = ((PlanPiece) one.start().getPieces().get(0)).saved();
            load(level, one.start().getBoundingBox());
            for (var volume : place.plan().volumes()) {
                Box box = volume.box();
                BlockPos from = place.origin().offset(box.from().x(), 0, box.from().z());
                BoundingBox walls =
                        new BoundingBox(
                                from.getX(),
                                from.getY(),
                                from.getZ(),
                                from.getX() + box.width() - 1,
                                from.getY() + 1,
                                from.getZ() + box.length() - 1);
                if (box.from().y() >= 0) {
                    land(level, one, walls, place.origin().getY() + 1, SLOPE, wrong);
                    if (box.from().y() == 0) {
                        corners(level, one, walls, wrong);
                    }
                }
            }
            int planned = 0;
            List<String> missing = new ArrayList<>();
            for (Marker marker : place.plan().markers()) {
                if (marker.kind() != Marker.Kind.FURNITURE || !marker.id().contains(":")) {
                    continue;
                }
                String wanted = marker.id().split("\\[")[0];
                if (!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(wanted))) {
                    continue;
                }
                planned++;
                BlockState state =
                        level.getBlockState(
                                place.origin()
                                        .offset(
                                                marker.pos().x(),
                                                marker.pos().y(),
                                                marker.pos().z()));
                if (state.isAir()) {
                    missing.add(wanted);
                }
            }
            LOGGER.info(
                    "{} at {}: {} of {} things stand, gone {}",
                    one.family(),
                    at(one.start().getBoundingBox()),
                    planned - missing.size(),
                    planned,
                    missing);
            if (missing.size() * 50 > planned) {
                wrong.add(one.family() + " lacks " + missing);
            }
        }
        end(helper, found, wrong);
    }

    /** What the sets of the real world put at their spots, by family. */
    static Map<String, List<Found>> natural(ServerLevel level, String setId) {
        var set =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE_SET)
                        .getOptional(ResourceLocation.parse(setId))
                        .orElseThrow();
        var ids = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var spread = (RandomSpreadStructurePlacement) set.placement();
        Map<String, List<Found>> found = new TreeMap<>();
        long start = System.nanoTime();
        int wide = (int) Math.ceil(Math.sqrt(SPOTS));
        for (int i = 0; i < SPOTS; i++) {
            ChunkPos at =
                    spread.getPotentialStructureChunk(
                            level.getSeed(),
                            (i % wide) * spread.spacing(),
                            (i / wide) * spread.spacing());
            var chunk = level.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS);
            for (var entry : set.structures()) {
                StructureStart one = chunk.getStartForStructure(entry.structure().value());
                if (one == null || !one.isValid()) {
                    continue;
                }
                String family =
                        one.getPieces().get(0) instanceof PlanPiece piece
                                ? piece.saved().plan().poi()
                                : ids.getKey(entry.structure().value()).toString();
                found.computeIfAbsent(family, key -> new ArrayList<>()).add(new Found(family, one));
            }
        }
        LOGGER.info(
                "{}: {} spots in {} ms each, {}",
                setId,
                SPOTS,
                (System.nanoTime() - start) / 1_000_000 / SPOTS,
                found.entrySet().stream()
                        .map(e -> e.getKey() + " " + e.getValue().size())
                        .collect(Collectors.joining(", ")));
        return found;
    }

    private static List<Found> some(Map<String, List<Found>> found) {
        return found.values().stream().flatMap(list -> list.stream().limit(EACH)).toList();
    }

    /** The ground a few steps from the walls is near the floor, and isn't water. */
    private static void land(
            ServerLevel level,
            Found one,
            BoundingBox box,
            int floor,
            int step,
            List<String> wrong) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        int wet = 0;
        BoundingBox around = box.inflatedBy(3);
        for (BlockPos pos : columns(around, 0)) {
            boolean edge =
                    pos.getX() == around.minX()
                            || pos.getX() == around.maxX()
                            || pos.getZ() == around.minZ()
                            || pos.getZ() == around.maxZ();
            if (!edge || built(one, pos)) {
                continue;
            }
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ());
            BlockPos top = new BlockPos(pos.getX(), ground, pos.getZ());
            wet += level.getFluidState(top).isEmpty() ? 0 : 1;
            // A tree isn't the land.
            while (level.getBlockState(top.below()).is(net.minecraft.tags.BlockTags.LOGS)
                    || level.getBlockState(top.below()).is(net.minecraft.tags.BlockTags.LEAVES)
                    || level.getBlockState(top.below()).isAir()) {
                top = top.below();
            }
            low = Math.min(low, top.getY());
            high = Math.max(high, top.getY());
        }
        LOGGER.info(
                "{} at {}: floor {}, land around {} to {}, {} wet columns",
                one.family(),
                at(box),
                floor,
                low,
                high,
                wet);
        if (floor - low > step || high - floor > step || wet > 0) {
            wrong.add(
                    "%s at %s: floor %d, land around %d to %d, %d wet"
                            .formatted(one.family(), at(box), floor, low, high, wet));
        }
    }

    /** Where the land beside a corner is lower, the house has to reach down to it. */
    private static void corners(
            ServerLevel level, Found one, BoundingBox walls, List<String> wrong) {
        for (int x : new int[] {walls.minX(), walls.maxX()}) {
            for (int z : new int[] {walls.minZ(), walls.maxZ()}) {
                int outX = x == walls.minX() ? x - 1 : x + 1;
                int outZ = z == walls.minZ() ? z - 1 : z + 1;
                int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, outX, outZ);
                for (int down = 1; walls.minY() - down >= ground; down++) {
                    BlockPos pos = new BlockPos(x, walls.minY() - down, z);
                    if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                        wrong.add(
                                "%s: nothing %d below the corner at %s"
                                        .formatted(one.family(), down, pos.toShortString()));
                        break;
                    }
                }
            }
        }
    }

    /** Whether a tower or the like of the yard stands there. */
    private static boolean built(Found one, BlockPos pos) {
        if (!(one.start().getPieces().get(0) instanceof PlanPiece piece)) {
            return false;
        }
        BlockPos origin = piece.saved().origin();
        // The next part of the same house, with its eaves.
        if (piece.saved().plan().volumes().stream()
                .map(volume -> volume.box())
                .anyMatch(box -> {
                    int x = pos.getX() - origin.getX() - box.from().x();
                    int z = pos.getZ() - origin.getZ() - box.from().z();
                    return x >= -2 && x < box.width() + 2 && z >= -2 && z < box.length() + 2;
                })) {
            return true;
        }
        return piece.saved().setting().stream()
                .flatMap(setting -> setting.around().stands().stream())
                .map(stand -> stand.box())
                .anyMatch(box -> {
                    int x = pos.getX() - origin.getX() - box.from().x();
                    int z = pos.getZ() - origin.getZ() - box.from().z();
                    return x >= 0 && x < box.width() && z >= 0 && z < box.length();
                });
    }

    private static void end(
            GameTestHelper helper, Map<String, List<Found>> found, List<String> wrong) {
        helper.assertTrue(!found.isEmpty(), "Nothing was found at " + SPOTS + " spots");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static Set<BlockPos> columns(BoundingBox box, int y) {
        return BlockPos.betweenClosedStream(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ())
                .map(BlockPos::immutable)
                .collect(Collectors.toSet());
    }

    private static String at(BoundingBox box) {
        return box.getCenter().toShortString();
    }

    private static void load(ServerLevel level, BoundingBox box) {
        ChunkPos.rangeClosed(
                        new ChunkPos((box.minX() >> 4) - 1, (box.minZ() >> 4) - 1),
                        new ChunkPos((box.maxX() >> 4) + 1, (box.maxZ() >> 4) + 1))
                .forEach(chunk -> level.getChunk(chunk.x, chunk.z));
    }
}
