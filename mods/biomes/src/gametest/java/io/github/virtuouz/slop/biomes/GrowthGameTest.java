package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.data.Thing.TrunkShape;
import io.github.virtuouz.slop.biomes.growth.BareLand;
import io.github.virtuouz.slop.biomes.growth.Budget;
import io.github.virtuouz.slop.biomes.growth.Grower;
import io.github.virtuouz.slop.biomes.growth.Kind;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Trees, plants and rocks on hilly land, over the edges of its chunks. */
public final class GrowthGameTest implements FabricGameTest {
    private static final String TEST = "slop_biomes_test:";

    private static GrownLand.Plan plan(GameTestHelper helper, String west, String east) {
        return GrownLand.Plan.of(helper.getLevel(), biome(helper, west), biome(helper, east));
    }

    private static Holder<Biome> biome(GameTestHelper helper, String id) {
        return helper.getLevel()
                .registryAccess()
                .registryOrThrow(Registries.BIOME)
                .getHolder(ResourceLocation.parse(TEST + id))
                .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void growthUnderTheRoof(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        for (String id : List.of("slop_biomes:red_steppe", "slop_biomes:lamplight_grove")) {
            Holder<Biome> biome =
                    nether.registryAccess()
                            .registryOrThrow(Registries.BIOME)
                            .getHolder(ResourceLocation.parse(id))
                            .orElseThrow();
            var things = OwnBiome.of(biome.value()).orElseThrow().things();
            helper.assertTrue(Budget.estimate(things).blocks() <= Budget.MOST, id + " too dense");
            GrownLand land = new GrownLand(GrownLand.Plan.of(nether, biome, biome));
            land.grow();
            var grown = land.grown();
            var required =
                    id.endsWith("red_steppe")
                            ? List.of(Blocks.CRIMSON_STEM, Blocks.CRIMSON_ROOTS)
                            : List.of(
                                    Blocks.MUSHROOM_STEM, Blocks.SHROOMLIGHT, Blocks.WEEPING_VINES);
            for (var block : required) {
                helper.assertTrue(
                        grown.values().stream().anyMatch(state -> state.is(block)),
                        "Missing " + block);
            }
            land.bare();
            int vines = 0;
            for (var entry : grown.entrySet()) {
                BlockPos pos = entry.getKey();
                BlockState was = land.at(pos);
                helper.assertTrue(
                        pos.getY() < 127 && !was.is(Blocks.BEDROCK) && !was.is(Blocks.LAVA),
                        id + " at " + pos + " replaced " + was);
                BlockState state = entry.getValue();
                if (state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT)) {
                    vines++;
                    helper.assertTrue(
                            was.isAir() && grown.containsKey(pos.above()), "Loose vine at " + pos);
                }
                if (!was.isAir()) {
                    helper.assertTrue(
                            land.at(pos.above()).isAir() || land.at(pos.above(2)).isAir(),
                            "Inside roof at " + pos);
                }
            }
            SlopBiomes.LOGGER.info(
                    "{} checked {} blocks including {} vines under roof", id, grown.size(), vines);
            if (vines > 0) {
                // Raise a pool beneath a hanging tip. Check that the whole strand stays away.
                BlockPos tip =
                        grown.entrySet().stream()
                                .filter(entry -> entry.getValue().is(Blocks.WEEPING_VINES))
                                .map(Map.Entry::getKey)
                                .min(BlockPos::compareTo)
                                .orElseThrow();
                ProtoChunk chunk = land.chunks().get(new ChunkPos(tip));
                for (BlockPos pos = tip; land.at(pos).isAir(); pos = pos.below()) {
                    chunk.setBlockState(pos, Blocks.LAVA.defaultBlockState(), false);
                }
                ((BareLand.Carrier) chunk).slopBiomes$bareLand(BareLand.look(chunk, true));
                land.grow();
                helper.assertTrue(land.at(tip).is(Blocks.LAVA), "Vine in lava at " + tip);
                helper.assertTrue(
                        !land.at(tip.above()).is(Blocks.WEEPING_VINES_PLANT),
                        "Cut strand over lava");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void oaksAndTreelessHeath(GameTestHelper helper) {
        for (String id : List.of("slop_biomes:rustwood", "slop_biomes:sleepers_heath")) {
            Holder<Biome> biome =
                    helper.getLevel()
                            .registryAccess()
                            .registryOrThrow(Registries.BIOME)
                            .getHolder(ResourceLocation.parse(id))
                            .orElseThrow();
            var things = OwnBiome.of(biome.value()).orElseThrow().things();
            Budget budget = Budget.estimate(things);
            helper.assertTrue(budget.blocks() <= Budget.MOST, id + " too dense " + budget);
            GrownLand land = new GrownLand(GrownLand.Plan.of(helper.getLevel(), biome, biome));
            var blocks = grow(land, around(land), -1).values();
            boolean heath = id.equals("slop_biomes:sleepers_heath");
            var required =
                    heath
                            ? List.of(
                                    Blocks.ANDESITE,
                                    Blocks.ANDESITE_SLAB,
                                    Blocks.MOSS_CARPET,
                                    Blocks.MOSSY_COBBLESTONE,
                                    Blocks.DARK_OAK_LEAVES,
                                    Blocks.ALLIUM)
                            : List.of(Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.FERN);
            for (var block : required) {
                helper.assertTrue(
                        blocks.stream().anyMatch(state -> state.is(block)), "Missing " + block);
            }
            if (heath) {
                helper.assertTrue(
                        blocks.stream().noneMatch(state -> state.is(BlockTags.LOGS)),
                        "Trees on the Heath");
            } else {
                helper.assertTrue(
                        things.stream()
                                .flatMap(kind -> kind.thing().trunk().stream())
                                .anyMatch(trunk -> trunk.shape() == TrunkShape.FALLEN),
                        "No fallen oaks");
                helper.assertTrue(
                        blocks.stream()
                                .anyMatch(state ->
                                        state.is(Blocks.BROWN_MUSHROOM)
                                                || state.is(Blocks.RED_MUSHROOM)),
                        "Missing mushrooms");
            }
        }
        helper.succeed();
    }

    /** A trunk may burn, but nothing carries the fire on to the next tree. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void wingsDoNotBurn(GameTestHelper helper) {
        Holder<Biome> biome =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolder(ResourceLocation.parse("slop_biomes:wingwood"))
                        .orElseThrow();
        Budget budget = Budget.estimate(OwnBiome.of(biome.value()).orElseThrow().things());
        helper.assertTrue(budget.blocks() <= Budget.MOST, "Too dense " + budget);
        GrownLand land = new GrownLand(GrownLand.Plan.of(helper.getLevel(), biome, biome));
        var blocks = grow(land, around(land), -1).values();
        for (var block :
                List.of(
                        Blocks.PURPLE_CONCRETE,
                        Blocks.PINK_GLAZED_TERRACOTTA,
                        Blocks.VERDANT_FROGLIGHT,
                        Blocks.CHAIN,
                        Blocks.MYCELIUM)) {
            helper.assertTrue(
                    blocks.stream().anyMatch(state -> state.is(block)), "Missing " + block);
        }
        for (var state : blocks) {
            boolean other = state.is(BlockTags.LOGS) || state.getBlock() instanceof BushBlock;
            helper.assertTrue(
                    other
                            || FlammableBlockRegistry.getDefaultInstance()
                                            .get(state.getBlock())
                                            .getBurnChance()
                                    == 0,
                    "Burns: " + state);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void rowsStrandsAndTowers(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var expected =
                Map.of(
                        "straight_orchard",
                                List.of(
                                        Blocks.OAK_LOG,
                                        Blocks.MOSSY_COBBLESTONE_WALL,
                                        Blocks.BEE_NEST,
                                        Blocks.PUMPKIN,
                                        Blocks.SWEET_BERRY_BUSH),
                        "greybeard_wood",
                                List.of(
                                        Blocks.DARK_OAK_LOG,
                                        Blocks.VINE,
                                        Blocks.FERN,
                                        Blocks.MOSSY_COBBLESTONE),
                        "barrel_plain",
                                List.of(
                                        Blocks.ACACIA_WOOD,
                                        Blocks.ACACIA_LEAVES,
                                        Blocks.SHORT_GRASS));
        expected.forEach((id, required) -> {
            Holder<Biome> biome =
                    registry.getHolder(ResourceLocation.parse("slop_biomes:" + id)).orElseThrow();
            var things = OwnBiome.of(biome.value()).orElseThrow().things();
            Budget budget = Budget.estimate(things);
            helper.assertTrue(budget.blocks() <= Budget.MOST, id + " too dense " + budget);
            if (id.equals("straight_orchard")) {
                helper.assertTrue(
                        things.stream()
                                .anyMatch(kind ->
                                        kind.thing().trunk().isPresent()
                                                && kind.stand().rows().isPresent()),
                        "Oaks out of line");
            }
            if (id.equals("barrel_plain")) {
                helper.assertTrue(
                        things.stream()
                                .flatMap(kind -> kind.thing().trunk().stream())
                                .anyMatch(trunk -> trunk.hollow() && trunk.width().min() >= 7),
                        "No room in the trunk");
            }
            GrownLand land = new GrownLand(GrownLand.Plan.of(helper.getLevel(), biome, biome));
            var blocks = grow(land, around(land), -1);
            for (var block : required) {
                helper.assertTrue(
                        blocks.values().stream().anyMatch(state -> state.is(block)),
                        id + " missing " + block);
            }
            blocks.forEach((pos, state) -> {
                if (state.is(Blocks.BEE_NEST)) {
                    helper.assertTrue(
                            land.nests.get(pos).getOccupantCount() == 2, "Empty nest at " + pos);
                }
            });
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void shallowPoolsAndOpenGround(GameTestHelper helper) {
        for (String id : List.of("slop_biomes:thawline", "slop_biomes:blackwater_fen")) {
            Holder<Biome> biome =
                    helper.getLevel()
                            .registryAccess()
                            .registryOrThrow(Registries.BIOME)
                            .getHolder(ResourceLocation.parse(id))
                            .orElseThrow();
            var things = OwnBiome.of(biome.value()).orElseThrow().things();
            Budget budget = Budget.estimate(things);
            helper.assertTrue(budget.blocks() <= Budget.MOST, id + " too dense " + budget);
            GrownLand land = new GrownLand(GrownLand.Plan.of(helper.getLevel(), biome, biome));
            var grown = grow(land, around(land), -1);
            var required =
                    id.equals("slop_biomes:thawline")
                            ? List.of(
                                    Blocks.WATER,
                                    Blocks.MOSS_BLOCK,
                                    Blocks.SNOW,
                                    Blocks.SWEET_BERRY_BUSH,
                                    Blocks.STONE)
                            : List.of(Blocks.WATER, Blocks.CLAY, Blocks.MUD, Blocks.SPRUCE_LOG);
            for (var block : required) {
                helper.assertTrue(
                        grown.values().stream().anyMatch(state -> state.is(block)),
                        id + " lacks " + block);
            }
            grown.forEach((pos, state) -> {
                helper.assertTrue(
                        !state.is(BlockTags.LEAVES) && !state.is(Blocks.POWDER_SNOW),
                        id + " at " + pos + " has " + state);
                if (state.is(Blocks.WATER)) {
                    helper.assertTrue(
                            !land.at(pos.below(2)).is(Blocks.WATER), "Deep pool at " + pos);
                }
            });
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBudgetWarnsAboutCrowdedGiants(GameTestHelper helper) {
        for (String id : List.of("rust_wood", "grey_wood")) {
            OwnBiome wood = OwnBiome.of(biome(helper, id).value()).orElseThrow();
            Budget budget = Budget.estimate(wood.things());
            SlopBiomes.LOGGER.info("{} estimated blocks per chunk in {}", budget.blocks(), id);
            helper.assertTrue(
                    budget.blocks() > 0 && budget.blocks() <= Budget.MOST,
                    id + " estimated " + budget.blocks());
        }
        // At the default spacing there would be four giants per chunk.
        var files = helper.getLevel().getServer().getResourceManager();
        Kind giant = Assembler.thing(files, TEST + "giant");
        Kind fern = Assembler.thing(files, TEST + "fern");
        Budget crowded = Budget.estimate(List.of(fern, giant));
        SlopBiomes.LOGGER.info(
                "{} estimated blocks per chunk with crowded giants", crowded.blocks());
        helper.assertTrue(crowded.blocks() > Budget.MOST, "No warning for " + crowded);
        helper.assertTrue(crowded.most().equals(giant.id()), "Wrong contributor " + crowded);
        helper.succeed();
    }

    /** Near and large things, a border in the middle, and a restart after each number of chunks. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void theOrderOfChunksDoesNotMatter(GameTestHelper helper) {
        Random random = new Random(382);
        for (String west : List.of("rust_wood", "giants")) {
            GrownLand land = new GrownLand(plan(helper, west, "grey_wood"));
            List<ChunkPos> chunks = around(land);
            List<ChunkPos> order = new ArrayList<>(chunks);
            Map<BlockPos, BlockState> first = grow(land, order, -1);
            helper.assertTrue(first.size() > 1000, west + ": only " + first.size() + " blocks");
            for (int i = 0; i < 60; i++) {
                // Each chunk comes first and last at least once.
                Collections.shuffle(order, random);
                Collections.swap(order, 0, order.indexOf(chunks.get(i % order.size())));
                Collections.swap(
                        order, order.size() - 1, order.indexOf(chunks.get((i + 1) % order.size())));
                same(helper, first, grow(land, order, i % (order.size() + 1)));
            }
        }
        helper.succeed();
    }

    /** Every chunk may be made on another thread, and they share what they remember. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void threadsDoNotDisturbEachOther(GameTestHelper helper) {
        GrownLand.Plan plan = plan(helper, "giants", "rust_wood");
        GrownLand one = new GrownLand(plan);
        GrownLand two = new GrownLand(plan);
        List<ChunkPos> order = around(one);
        Map<BlockPos, BlockState> first = grow(one, order, -1);
        for (int i = 0; i < 8; i++) {
            CompletableFuture<Map<BlockPos, BlockState>> other =
                    CompletableFuture.supplyAsync(() -> grow(two, order.reversed(), -1));
            same(helper, first, grow(one, order, -1));
            same(helper, first, other.join());
        }
        helper.succeed();
    }

    private static List<ChunkPos> around(GrownLand land) {
        return new ArrayList<>(
                ChunkPos.rangeClosed(land.plan().middle(), GrownLand.AROUND).toList());
    }

    /**
     * @param restart after so many chunks, or -1
     */
    private static Map<BlockPos, BlockState> grow(
            GrownLand land, List<ChunkPos> order, int restart) {
        land.bare();
        for (int i = 0; i < order.size(); i++) {
            if (i == restart) {
                land.saveAndLoad();
            }
            land.grow(order.get(i));
        }
        return land.grown();
    }

    private static void same(
            GameTestHelper helper, Map<BlockPos, BlockState> one, Map<BlockPos, BlockState> other) {
        Set<BlockPos> all = new HashSet<>(one.keySet());
        all.addAll(other.keySet());
        all.removeIf(pos -> one.get(pos) == other.get(pos));
        Map<String, Integer> kinds = new TreeMap<>();
        for (BlockPos pos : all) {
            kinds.merge(one.get(pos) + " or " + other.get(pos), 1, Integer::sum);
        }
        helper.assertTrue(
                all.isEmpty(),
                all.size()
                        + " blocks differ, such as at "
                        + all.stream().findFirst().map(BlockPos::toShortString).orElse("")
                        + ": "
                        + kinds);
    }

    /**
     * Some of the nine chunks may have been done by an older version, and won't write their part.
     * So a large thing only stands if its own chunk has our note, and then all nine are still to
     * come.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void anOldChunkHasNoLargeThingRatherThanHalfOfOne(GameTestHelper helper) {
        GrownLand land = new GrownLand(plan(helper, "giants", "giants"));
        List<ChunkPos> order = around(land);
        Set<BlockPos> all = large(grow(land, order, -1));
        Set<BlockPos> together = new HashSet<>();
        int homes = 0;
        for (ChunkPos home : land.chunks().keySet()) {
            land.bare();
            land.chunks().keySet().stream().filter(pos -> !pos.equals(home)).forEach(land::forget);
            order.forEach(land::grow);
            Set<BlockPos> alone = large(land.grown());
            homes += alone.isEmpty() ? 0 : 1;
            together.addAll(alone);
        }
        helper.assertTrue(homes > 1, "Only " + homes + " large things");
        helper.assertTrue(
                together.equals(all), "Whole: " + all.size() + ", one by one: " + together.size());
        land.bare();
        land.chunks().keySet().forEach(land::forget);
        order.forEach(land::grow);
        helper.assertTrue(large(land.grown()).isEmpty(), "A large thing without a note");
        helper.assertTrue(!land.grown().isEmpty(), "Nothing small either");
        helper.succeed();
    }

    private static Set<BlockPos> large(Map<BlockPos, BlockState> grown) {
        Set<BlockPos> large = new HashSet<>();
        grown.forEach((pos, state) -> {
            if (state.is(BlockTags.LOGS)) {
                large.add(pos);
            }
        });
        return large;
    }

    private static Iterable<BlockPos> all(ServerLevel level, GrownLand land) {
        ChunkPos middle = land.plan().middle();
        int rim = 16 * (GrownLand.AROUND + 1);
        return BlockPos.betweenClosed(
                middle.getMinBlockX() - rim,
                40,
                middle.getMinBlockZ() - rim,
                middle.getMaxBlockX() + rim,
                level.getMaxBuildHeight() - 1,
                middle.getMaxBlockZ() + rim);
    }

    private static Set<BlockPos> find(
            GameTestHelper helper, GrownLand land, Predicate<BlockState> which) {
        Set<BlockPos> found = new HashSet<>();
        for (BlockPos pos : all(helper.getLevel(), land)) {
            if (which.test(land.at(pos))) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void thePoolsKeepTheirBanksAmongTrees(GameTestHelper helper) {
        GrownLand land = new GrownLand(plan(helper, "grey_wood", "grey_wood"));
        land.grow();
        // Only the banks use coarse dirt. The beds are mud.
        helper.assertTrue(
                land.grown().values().stream().anyMatch(state -> state.is(Blocks.COARSE_DIRT)),
                "No visible bank in Grey Wood");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNarrowGapAboveACaveDoesNotCutABranch(GameTestHelper helper) {
        GrownLand land = new GrownLand(plan(helper, "grey_wood", "grey_wood"));
        land.underRoof();
        land.grow();
        BlockPos tip =
                land.grown().entrySet().stream()
                        .filter(entry -> entry.getValue().is(BlockTags.LOGS))
                        .map(Map.Entry::getKey)
                        .filter(pos -> aboveOpenGround(land, pos))
                        .max(BlockPos::compareTo)
                        .orElseThrow();
        land.bare();

        // As in the Nether, only rooms four blocks high or higher get a floor of their own.
        ProtoChunk chunk = land.chunks().get(new ChunkPos(tip));
        BlockState rock = Blocks.NETHERRACK.defaultBlockState();
        chunk.setBlockState(tip.below(), rock, false);
        for (int y = tip.getY() + 2; y < GrownLand.ROOF; y++) {
            chunk.setBlockState(tip.atY(y), rock, false);
        }
        ((BareLand.Carrier) chunk).slopBiomes$bareLand(BareLand.look(chunk, true));
        land.grow();
        helper.assertTrue(
                land.at(tip).is(BlockTags.LOGS),
                "Missing branch at " + tip + ", found " + land.at(tip));
        helper.succeed();
    }

    // Putting a ceiling over the trunk itself would shorten the tree.
    private static boolean aboveOpenGround(GrownLand land, BlockPos pos) {
        for (int y = pos.getY() - 1; y >= 40; y--) {
            BlockState block = land.at(pos.atY(y));
            if (!block.isAir()) {
                return !block.is(BlockTags.LOGS) && pos.getY() - y > 6;
            }
        }
        return false;
    }

    /** Where whole chunks around it have grown, every trunk leads to the ground. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void nothingFloatsOrIsCut(GameTestHelper helper) {
        for (String west : List.of("rust_wood", "giants")) {
            GrownLand land = new GrownLand(plan(helper, west, "grey_wood"));
            land.grow();
            Predicate<BlockState> body =
                    state -> state.is(BlockTags.LOGS) || state.is(Blocks.BONE_BLOCK);
            Set<BlockPos> wood = find(helper, land, body);
            helper.assertTrue(wood.size() > 200, west + ": only " + wood.size() + " blocks");
            Set<BlockPos> held = new HashSet<>();
            Deque<BlockPos> open = new ArrayDeque<>();
            for (BlockPos pos : wood) {
                BlockState below = land.at(pos.below());
                boolean rim =
                        Direction.Plane.HORIZONTAL.stream()
                                .anyMatch(side -> !land.has(pos.relative(side)));
                if (rim || !below.isAir() && !below.is(BlockTags.LEAVES) && !body.test(below)) {
                    held.add(pos);
                    open.add(pos);
                }
            }
            while (!open.isEmpty()) {
                BlockPos pos = open.pop();
                for (Direction side : Direction.values()) {
                    if (wood.contains(pos.relative(side)) && held.add(pos.relative(side))) {
                        open.add(pos.relative(side));
                    }
                }
            }
            wood.removeAll(held);
            helper.assertTrue(wood.isEmpty(), west + ": in the air: " + wood);
        }
        helper.succeed();
    }

    /** The game lets leaves fall by the way to the nearest log. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void leavesStayAsLongAsTheirTree(GameTestHelper helper) {
        GrownLand land = new GrownLand(plan(helper, "rust_wood", "grey_wood"));
        land.grow();
        Set<BlockPos> leaves =
                find(
                        helper,
                        land,
                        state ->
                                state.getBlock() instanceof LeavesBlock
                                        && !state.getValue(LeavesBlock.PERSISTENT));
        helper.assertTrue(leaves.size() > 1000, "Only " + leaves.size());
        Map<BlockPos, Integer> far = new HashMap<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        for (BlockPos pos : find(helper, land, state -> state.is(BlockTags.LOGS))) {
            far.put(pos, 0);
            open.add(pos);
        }
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (land.has(next)
                        && land.at(next).is(BlockTags.LEAVES)
                        && far.putIfAbsent(next, far.get(pos) + 1) == null) {
                    open.add(next);
                }
            }
        }
        int fall = 0;
        int inner = 0;
        for (BlockPos pos : leaves) {
            // What stands beyond the last chunk that grew is missing.
            boolean rim =
                    !ChunkPos.rangeClosed(new ChunkPos(pos), 1)
                            .allMatch(at -> land.chunks().containsKey(at));
            if (!rim) {
                inner++;
                fall += far.getOrDefault(pos, 99) >= LeavesBlock.DECAY_DISTANCE ? 1 : 0;
            }
        }
        helper.assertTrue(fall == 0, fall + " of " + inner + " leaves would fall");
        helper.succeed();
    }

    /** Also not into a room below the ground, and by each room, not by the whole structure. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void nothingGrowsIntoABuilding(GameTestHelper helper) {
        for (String west : List.of("rust_wood", "giants")) {
            GrownLand.Plan plan = plan(helper, west, west);
            GrownLand without = new GrownLand(plan);
            GrownLand with = new GrownLand(plan);
            BoundingBox room = build(helper, with);
            without.grow();
            // The empty world must not supply cached shapes for the one with the building.
            with.saveAndLoad();
            with.grow();
            GrownLand bare = new GrownLand(plan);
            int before = 0;
            int outside = 0;
            for (BlockPos pos : all(helper.getLevel(), with)) {
                boolean grown = with.at(pos) != bare.at(pos);
                if (room.isInside(pos)) {
                    before += without.at(pos) == bare.at(pos) ? 0 : 1;
                    helper.assertTrue(!grown, west + ": " + with.at(pos) + " in it at " + pos);
                } else {
                    outside += grown ? 1 : 0;
                }
            }
            helper.assertTrue(before > 0, west + ": nothing would have been there anyway");
            helper.assertTrue(outside > 0, west + ": nothing grows around it");
        }
        helper.succeed();
    }

    private static final class Room extends StructurePiece {
        private Room(BoundingBox box) {
            super(StructurePieceType.SWAMPLAND_HUT, 0, box);
        }

        @Override
        protected void addAdditionalSaveData(
                StructurePieceSerializationContext context, CompoundTag tag) {}

        @Override
        public void postProcess(
                WorldGenLevel level,
                StructureManager structures,
                ChunkGenerator generator,
                RandomSource random,
                BoundingBox part,
                ChunkPos chunk,
                BlockPos pos) {}
    }

    /** One room of a structure of the game on the land of the middle. */
    private static BoundingBox build(GameTestHelper helper, GrownLand land) {
        ChunkPos middle = land.plan().middle();
        BoundingBox box =
                new BoundingBox(
                        middle.getMinBlockX(),
                        60,
                        middle.getMinBlockZ(),
                        middle.getMaxBlockX() + 8,
                        140,
                        middle.getMaxBlockZ() + 8);
        StructurePiece piece = new Room(box);
        ResourceLocation id = ResourceLocation.withDefaultNamespace("swamp_hut");
        var structure =
                helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        StructureStart start =
                new StructureStart(structure, middle, 0, new PiecesContainer(List.of(piece)));
        land.chunks().get(middle).setStartForStructure(structure, start);
        land.chunks()
                .forEach((pos, chunk) -> {
                    if (box.intersects(
                            pos.getMinBlockX(),
                            pos.getMinBlockZ(),
                            pos.getMaxBlockX(),
                            pos.getMaxBlockZ())) {
                        chunk.addReferenceForStructure(structure, middle.toLong());
                    }
                });
        return box;
    }

    /** Chunks of an older version, or whose note is damaged, are looked at instead. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void aHalfMadeChunkKeepsItsLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GrownLand land = new GrownLand(plan(helper, "rust_wood", "grey_wood"));
        ProtoChunk chunk = land.chunks().get(land.plan().middle());
        byte[] note = BareLand.of(chunk).save();
        CompoundTag saved = ChunkSerializer.write(level, chunk);
        helper.assertTrue(Arrays.equals(note, saved.getByteArray(BareLand.TAG)), "Not saved");
        helper.assertTrue(BareLand.load(new byte[] {9, 9}) == null, "Reads anything");
        byte[] damaged = note.clone();
        Arrays.fill(damaged, 1, 257, (byte) 255);
        helper.assertTrue(BareLand.load(damaged) == null, "Room count overflow");
        helper.assertTrue(Arrays.equals(note, BareLand.load(note).save()), "Not the same again");
        helper.assertTrue(
                Arrays.equals(note, BareLand.look(chunk, false).save()),
                "Looks different when looked at");
        helper.succeed();
    }

    /** The game itself lets our things grow, through all that changes it for that. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyLevelsWithOurLandsHaveWork(GameTestHelper helper) {
        helper.assertTrue(
                Grower.of(helper.getLevel()).idle(), "The tests' flat world has none of ours");
        helper.succeed();
    }
}
