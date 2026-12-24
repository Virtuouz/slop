package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Settings;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.phys.AABB;

/**
 * Places in real world generation. The nether of the test world is the only dimension with normal
 * terrain and every structure set.
 */
public final class PlacementGameTest implements FabricGameTest {
    private static final ResourceKey<Structure> NETHER =
            ResourceKey.create(
                    Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, "nether"));

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "slopPoiWorld")
    public void aLocatedPlaceIsBuiltAcrossItsChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        StructureStart start = locate(helper, level, new BlockPos(0, 64, 0));
        SavedPlace place = place(helper, start.createTag(context(level), start.getChunkPos()));
        BoundingBox box = start.getBoundingBox();

        // Out of order, to show that no chunk needs another one to be there first.
        List<ChunkPos> chunks = chunks(box);
        Collections.shuffle(chunks, new Random(1));
        helper.assertTrue(chunks.size() >= 4, "The place should cross chunk borders");
        chunks.forEach(chunk -> {
            level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL);
            level.setChunkForced(chunk.x, chunk.z, true);
        });

        Recording drawn = Recording.of(place, box);
        // Blocks are connected once their chunk and its neighbors are loaded.
        helper.runAfterDelay(
                100,
                () -> {
                    try {
                        check(helper, level, place, drawn);
                    } finally {
                        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
                    }
                    helper.succeed();
                });
    }

    private static void check(
            GameTestHelper helper, ServerLevel level, SavedPlace place, Recording drawn) {
        int connecting = 0;
        int crossBorder = 0;
        int lanterns = 0;
        for (Map.Entry<BlockPos, BlockState> entry : drawn.blocks.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState expected = entry.getValue();
            BlockState found = level.getBlockState(pos);
            if (expected.isAir()) {
                continue; // nether plants and fire may grow into the rooms
            }
            helper.assertTrue(
                    found.is(expected.getBlock()),
                    "At " + pos + ": " + found + ", not " + expected);
            Block block = found.getBlock();
            if (block instanceof FenceBlock
                    || block instanceof IronBarsBlock
                    || block instanceof WallBlock
                    || block instanceof StairBlock) {
                connecting++;
                BlockState connected = Block.updateFromNeighbourShapes(found, level, pos);
                helper.assertTrue(connected == found, "Not connected at " + pos + ": " + found);
            }
            if (block instanceof FenceBlock
                    && ((pos.getX() & 15) == 0 || (pos.getX() & 15) == 15)
                    && found.getValue(FenceBlock.EAST)
                    && found.getValue(FenceBlock.WEST)) {
                crossBorder++;
            }
            if (found.is(Blocks.LANTERN)) {
                lanterns++;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos next = pos.relative(side);
                    if (level.getBlockState(next).isAir()) {
                        int light = level.getBrightness(LightLayer.BLOCK, next);
                        helper.assertTrue(light >= 14, "Too dark at " + next + ": " + light);
                    }
                }
            }
        }
        helper.assertTrue(connecting > 50, "Only " + connecting + " connecting blocks");
        helper.assertTrue(crossBorder > 0, "No fence connects across a chunk border");
        helper.assertTrue(lanterns > 0, "No lantern was placed");

        long chests =
                place.plan().markers().stream().filter(m -> m.kind() == Marker.Kind.LOOT).count();
        helper.assertTrue(
                chests == 2 && drawn.chests.size() == chests, "Wrong chests: " + drawn.chests);
        for (BlockPos pos : drawn.chests) {
            helper.assertTrue(
                    level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                            && chest.getLootTable() != null,
                    "No loot in the chest at " + pos);
        }
        helper.assertTrue(drawn.mobs.size() == 2, "Wrong mobs: " + drawn.mobs);
        AABB around =
                new AABB(drawn.mobs.get(0).getCenter(), drawn.mobs.get(1).getCenter()).inflate(12);
        int spiders =
                level.getEntities(
                                EntityType.SPIDER, around, spider -> spider.isPersistenceRequired())
                        .size();
        helper.assertTrue(spiders == 2, "Not every spider once: " + spiders);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiWorld")
    public void everyOrderOfChunksDrawsTheSame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        StructureStart start = locate(helper, level, new BlockPos(3000, 64, 3000));
        SavedPlace place = place(helper, start.createTag(context(level), start.getChunkPos()));
        BoundingBox box = start.getBoundingBox();
        Recording whole = Recording.of(place, box);
        Random random = new Random(2);
        for (int round = 0; round < 5; round++) {
            List<ChunkPos> chunks = chunks(box);
            Collections.shuffle(chunks, random);
            Recording parts = new Recording(place);
            Prepared prepared = Prepared.of(place);
            chunks.forEach(
                    chunk -> PoiWorld.BUILDER.build(prepared, parts.clippedTo(box(chunk, box))));
            helper.assertTrue(parts.blocks.equals(whole.blocks), "Other blocks by chunk");
            helper.assertTrue(
                    parts.chests.size() == 2 && parts.mobs.size() == 2,
                    "Chests or mobs more or less than once: " + parts.chests + parts.mobs);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiWorld")
    public void aSavedPlaceIsFinishedAsItWas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        StructureStart start = locate(helper, level, new BlockPos(-3000, 64, 3000));
        StructurePieceSerializationContext context = context(level);
        CompoundTag saved = start.createTag(context, start.getChunkPos());
        SavedPlace place = place(helper, saved);

        StructureStart loaded = StructureStart.loadStaticStart(context, saved, level.getSeed());
        CompoundTag again = loaded.createTag(context, loaded.getChunkPos());
        helper.assertTrue(again.equals(saved), "Saved differently the second time");
        helper.assertTrue(place(helper, again).equals(place), "Another plan after loading");

        // A plan from a version of the mod that this one can't read.
        CompoundTag newer = saved.copy();
        newer.getList("Children", 10)
                .getCompound(0)
                .getCompound("place")
                .getCompound("plan")
                .putInt("version", 999);
        StructureStart unreadable = StructureStart.loadStaticStart(context, newer, level.getSeed());
        helper.assertTrue(unreadable.isValid(), "The start is lost");
        helper.assertTrue(
                unreadable.createTag(context, unreadable.getChunkPos()).equals(newer),
                "What can't be read has to be kept");
        BoundingBox box = unreadable.getBoundingBox();
        chunks(box)
                .forEach(chunk ->
                        ((PlanPiece) unreadable.getPieces().get(0)).build(level, box(chunk, box)));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiWorld")
    public void theSettingsAreFollowed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        Holder<Structure> structure = structure(level);
        Settings before = SlopPoi.settings();
        try {
            for (Settings off :
                    List.of(
                            new Settings(false, 24, List.of()),
                            new Settings(true, 24, List.of("slop_poi_test:nether_hall")))) {
                set(off);
                for (int x = 0; x < 20; x++) {
                    helper.assertTrue(
                            !generate(level, structure.value(), new ChunkPos(x, 500)).isValid(),
                            "Generated with " + off);
                }
            }
            for (int distance : new int[] {6, 40}) {
                set(new Settings(true, distance, List.of()));
                PoiPlacement placement =
                        (PoiPlacement)
                                level.getChunkSource()
                                        .getGeneratorState()
                                        .getPlacementsForStructure(structure)
                                        .get(0);
                ChunkPos spot = placement.getPotentialStructureChunk(1, distance * 3, 0);
                helper.assertTrue(
                        Math.floorDiv(spot.x, distance) == 3 && placement.spacing() == distance,
                        "Not the distance " + distance + ": " + spot);
            }
        } finally {
            set(before);
        }
        helper.succeed();
    }

    /** On the flat overworld, where no place generates by itself. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiWorld")
    public void thePlaceCommandBuildsAConnectedPlaceOnTheGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos middle = new ChunkPos(1000, 1000);
        List<ChunkPos> chunks = ChunkPos.rangeClosed(middle, 2).toList();
        chunks.forEach(chunk -> level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL));
        BlockPos at = middle.getMiddleBlockPosition(0);
        level.getServer()
                .getCommands()
                .performPrefixedCommand(
                        level.getServer().createCommandSourceStack().withLevel(level),
                        "place structure slop_poi:surface %d %d %d"
                                .formatted(at.getX(), at.getY(), at.getZ()));

        // The flat world's grass is at -61, and the floor takes its place.
        int connecting = 0;
        for (BlockPos pos :
                BlockPos.betweenClosed(at.offset(-12, -61, -12), at.offset(12, -30, 12))) {
            BlockState found = level.getBlockState(pos);
            if (found.getBlock() instanceof FenceBlock
                    || found.getBlock() instanceof IronBarsBlock
                    || found.getBlock() instanceof WallBlock
                    || found.getBlock() instanceof StairBlock) {
                connecting++;
                helper.assertTrue(
                        Block.updateFromNeighbourShapes(found, level, pos) == found,
                        "Not connected at " + pos + ": " + found);
            }
        }
        helper.assertTrue(connecting > 10, "Only " + connecting + " connecting blocks");
        helper.assertTrue(
                !level.getBlockState(at.atY(-61)).is(Blocks.GRASS_BLOCK), "No floor on the ground");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiWorld")
    public void sitesAreFoundUndergroundAndNotOverTheVoid(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        Poi underground = poi("slop_poi:underground");
        var found = PoiWorld.SITES.find(generation(nether, new ChunkPos(10, 10)), underground);
        helper.assertTrue(found.isPresent(), "Nothing underground");
        helper.assertTrue(found.get().origin().getY() >= nether.getMinBuildHeight() + 8, "Too low");
        // Between the middle island and the outer ones there is nothing to stand on.
        helper.assertTrue(
                PoiWorld.SITES
                        .find(generation(end, new ChunkPos(30, 30)), poi("slop_poi:end"))
                        .isEmpty(),
                "A site over the void");
        helper.succeed();
    }

    private static Poi poi(String site) {
        IntRange side = new IntRange(9, 9);
        return new Poi(
                "slop_poi_test:watchtower",
                List.of(),
                List.of(),
                site,
                new Size(side, side, side),
                1);
    }

    private static Structure.GenerationContext generation(ServerLevel level, ChunkPos chunk) {
        var source = level.getChunkSource();
        return new Structure.GenerationContext(
                level.registryAccess(),
                source.getGenerator(),
                source.getGenerator().getBiomeSource(),
                source.randomState(),
                level.getStructureManager(),
                level.getSeed(),
                chunk,
                level,
                biome -> true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersNeedNoneOfTheTypes(GameTestHelper helper) {
        for (var registry :
                List.of(
                        BuiltInRegistries.STRUCTURE_TYPE,
                        BuiltInRegistries.STRUCTURE_PIECE,
                        BuiltInRegistries.STRUCTURE_PLACEMENT)) {
            helper.assertTrue(
                    !RegistryAttributeHolder.get(registry).hasAttribute(RegistryAttribute.SYNCED),
                    "Synced: " + registry.key().location());
        }
        helper.succeed();
    }

    private static Holder<Structure> structure(ServerLevel level) {
        return level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(NETHER);
    }

    /** What {@code /locate} does. */
    private static StructureStart locate(GameTestHelper helper, ServerLevel level, BlockPos from) {
        Holder<Structure> structure = structure(level);
        var found =
                level.getChunkSource()
                        .getGenerator()
                        .findNearestMapStructure(
                                level, HolderSet.direct(structure), from, 100, false);
        helper.assertTrue(found != null, "No place was found");
        ChunkPos chunk = new ChunkPos(found.getFirst());
        StructureStart start =
                level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
                        .getStartForStructure(structure.value());
        helper.assertTrue(start != null && start.isValid(), "No start at " + chunk);
        return start;
    }

    private static StructureStart generate(ServerLevel level, Structure structure, ChunkPos chunk) {
        var source = level.getChunkSource();
        return structure.generate(
                level.registryAccess(),
                source.getGenerator(),
                source.getGenerator().getBiomeSource(),
                source.randomState(),
                level.getStructureManager(),
                level.getSeed(),
                chunk,
                0,
                level,
                biome -> true);
    }

    private static StructurePieceSerializationContext context(ServerLevel level) {
        return StructurePieceSerializationContext.fromLevel(level);
    }

    private static SavedPlace place(GameTestHelper helper, CompoundTag start) {
        var tag = start.getList("Children", 10).getCompound(0).get("place");
        var read = SavedPlace.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag);
        helper.assertTrue(read.result().isPresent(), "The saved place can't be read: " + read);
        return read.result().get();
    }

    private static List<ChunkPos> chunks(BoundingBox box) {
        return new ArrayList<>(
                ChunkPos.rangeClosed(
                                new ChunkPos(box.minX() >> 4, box.minZ() >> 4),
                                new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                        .toList());
    }

    private static BoundingBox box(ChunkPos chunk, BoundingBox place) {
        return new BoundingBox(
                chunk.getMinBlockX(),
                place.minY(),
                chunk.getMinBlockZ(),
                chunk.getMaxBlockX(),
                place.maxY(),
                chunk.getMaxBlockZ());
    }

    private static void set(Settings settings) {
        try {
            Field field = SlopPoi.class.getDeclaredField("settings");
            field.setAccessible(true);
            field.set(null, settings);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A canvas that only remembers. */
    private static final class Recording implements Canvas {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        final List<BlockPos> chests = new ArrayList<>();
        final List<BlockPos> mobs = new ArrayList<>();
        private final SavedPlace place;
        private BoundingBox area;

        Recording(SavedPlace place) {
            this.place = place;
        }

        static Recording of(SavedPlace place, BoundingBox area) {
            Recording recording = new Recording(place);
            PoiWorld.BUILDER.build(Prepared.of(place), recording.clippedTo(area));
            return recording;
        }

        Recording clippedTo(BoundingBox area) {
            this.area = area;
            return this;
        }

        @Override
        public int minX() {
            return area.minX() - place.origin().getX();
        }

        @Override
        public int maxX() {
            return area.maxX() - place.origin().getX();
        }

        @Override
        public int minZ() {
            return area.minZ() - place.origin().getZ();
        }

        @Override
        public int maxZ() {
            return area.maxZ() - place.origin().getZ();
        }

        private BlockPos world(int x, int y, int z) {
            BlockPos pos = place.origin().offset(x, y, z);
            boolean inside =
                    pos.getX() >= area.minX()
                            && pos.getX() <= area.maxX()
                            && pos.getZ() >= area.minZ()
                            && pos.getZ() <= area.maxZ();
            return inside ? pos : null;
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            BlockPos pos = world(x, y, z);
            if (pos != null) {
                blocks.put(pos, state);
            }
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            BlockPos pos = world(x, y, z);
            if (pos != null) {
                chests.add(pos);
                blocks.put(pos, Blocks.CHEST.defaultBlockState());
            }
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {
            BlockPos pos = world(x, y, z);
            if (pos != null) {
                mobs.add(pos);
            }
        }
    }
}
