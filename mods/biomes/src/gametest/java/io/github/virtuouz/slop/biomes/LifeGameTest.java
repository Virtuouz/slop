package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.life.SpawnTables;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class LifeGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void oneBiomeInThreeDimensions(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        ServerLevel nether = world.getServer().getLevel(Level.NETHER);
        ServerLevel end = world.getServer().getLevel(Level.END);
        MobSpawnSettings defaults = biome(world, "isles").value().getMobSettings();
        helper.assertTrue(
                has(defaults, world, EntityType.SHEEP) && has(defaults, world, EntityType.ZOMBIE),
                "Plains life");
        helper.assertTrue(
                has(defaults, nether, EntityType.GHAST) && !has(defaults, nether, EntityType.SHEEP),
                "Nether life");
        helper.assertTrue(
                has(defaults, end, EntityType.ENDERMAN) && !has(defaults, end, EntityType.ZOMBIE),
                "End life");
        MobSpawnSettings mire = biome(world, "mire").value().getMobSettings();
        MobSpawnSettings below = SpawnTables.current(mire, nether);
        var cost = below.getMobSpawnCost(EntityType.GHAST);
        helper.assertTrue(
                cost != null && cost.energyBudget() == 0.12 && cost.charge() == 0.7, "Ghast cost");
        var monsters = below.getMobs(MobCategory.MONSTER);
        var cubes =
                monsters.unwrap().stream()
                        .filter(entry -> entry.type == EntityType.MAGMA_CUBE)
                        .findFirst()
                        .orElseThrow();
        helper.assertTrue(cubes.minCount == 2 && cubes.maxCount == 5, "Cube group");
        draws(helper, monsters, EntityType.GHAST, 2.0 / 3);
        draws(
                helper,
                SpawnTables.current(mire, end).getMobs(MobCategory.MONSTER),
                EntityType.ENDERMAN,
                2.0 / 5);
        helper.succeed();
    }

    private static boolean has(MobSpawnSettings settings, ServerLevel level, EntityType<?> type) {
        return SpawnTables.current(settings, level).getMobs(type.getCategory()).unwrap().stream()
                .anyMatch(entry -> entry.type == type);
    }

    private static void draws(
            GameTestHelper helper,
            WeightedRandomList<SpawnerData> list,
            EntityType<?> type,
            double share) {
        RandomSource random = RandomSource.create(388);
        int hits = 0;
        int n = 20_000;
        for (int i = 0; i < n; i++) {
            if (list.getRandom(random).orElseThrow().type == type) {
                hits++;
            }
        }
        count(helper, hits, n, share);
    }

    /**
     * Blazes pass the any-light placement rule, but reject sunlight in
     * PathfinderMob.checkSpawnRules.
     */
    // Light is worked out beside the ticks, which don't wait for it here.
    @GameTest(template = EMPTY_STRUCTURE, batch = "biome_life", timeoutTicks = 4000)
    public void countNaturalSpawns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        BlockPos center = chunk.getMiddleBlockPosition(152);
        room(level, chunk, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    // The first position of each group is at most five blocks off on each axis.
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    center.offset(-5, 0, -5), center.offset(5, 0, 5))) {
                        helper.assertTrue(
                                level.getBrightness(LightLayer.SKY, pos) == 0, "Still sunlit");
                    }
                })
                .thenExecute(() -> countInRoom(helper, chunk, center));
    }

    @SuppressWarnings("removal") // The spawner needs a player in the level.
    private static void countInRoom(GameTestHelper helper, ChunkPos chunk, BlockPos center) {
        ServerLevel level = helper.getLevel();
        String before = level.getBiome(center).unwrapKey().orElseThrow().location().toString();
        long time = level.getDayTime();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<Mob> kept = new ArrayList<>();
        try {
            player.moveTo(center.above(40), 0, 0);
            fill(level, center, "slop_biomes_test:mire");
            helper.assertTrue(
                    level.getBiome(center).is(biome(level, "mire").unwrapKey().orElseThrow()),
                    "No mire");
            level.getRandom().setSeed(388);
            time(level, 6000);
            natural(helper, center, 3.0 / 4);
            for (int i = 0; i < 20; i++) {
                spawn(level, center, (mob, chunkAccess) -> kept.add(mob));
            }
            helper.assertTrue(
                    kept.size() == 3
                            && kept.stream().filter(m -> m.getType() == EntityType.BLAZE).count()
                                    == 2,
                    "Chunk limits: " + kept);
            kept.forEach(Mob::discard);
            kept.clear();
            time(level, 18000);
            natural(helper, center, 1.0 / 5);
            // Seed 388 starts below 0.95. Even several groups can only bring two cows.
            NaturalSpawner.spawnMobsForChunkGeneration(
                    level, biome(level, "mire"), chunk, RandomSource.create(388));
            kept.addAll(level.getEntitiesOfClass(Mob.class, new AABB(center).inflate(12)));
            helper.assertTrue(
                    kept.size() == 2 && kept.stream().allMatch(m -> m.getType() == EntityType.COW),
                    "New chunk: " + kept);
        } finally {
            kept.forEach(Mob::discard);
            room(level, chunk, false);
            fill(level, center, before);
            time(level, time);
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void natural(GameTestHelper helper, BlockPos center, double share) {
        List<Mob> mobs = new ArrayList<>();
        int hits = 0;
        int n = 0;
        for (int i = 0; i < 300; i++) {
            spawn(
                    helper.getLevel(),
                    center,
                    (mob, chunkAccess) -> {
                        mobs.add(mob);
                        mob.discard();
                    });
            for (Mob mob : mobs) {
                helper.assertTrue(
                        mob.getType() == EntityType.BLAZE || mob.getType() == EntityType.HOGLIN,
                        "Unexpected " + mob);
                if (mob.getType() == EntityType.BLAZE) {
                    hits++;
                }
                n++;
            }
            mobs.clear();
        }
        // Three attempts per call, with room and light for every group of one.
        helper.assertTrue(n == 3 * 300, "Expected one mob per attempt, got " + n);
        count(helper, hits, n, share);
    }

    private static void spawn(
            ServerLevel level, BlockPos center, NaturalSpawner.AfterSpawnCallback after) {
        NaturalSpawner.spawnCategoryForPosition(
                MobCategory.MONSTER,
                level,
                level.getChunkAt(center),
                center,
                (type, pos, chunk) -> true,
                after);
    }

    private static void count(GameTestHelper helper, int hits, int n, double share) {
        // Five standard deviations for n independent draws with this probability.
        double spread = Math.sqrt(n * share * (1 - share));
        helper.assertTrue(
                Math.abs(hits - n * share) <= 5 * spread,
                hits + " of " + n + ", expected " + share);
    }

    private static Holder<Biome> biome(ServerLevel level, String id) {
        return level.registryAccess()
                .registryOrThrow(Registries.BIOME)
                .getHolder(ResourceLocation.parse("slop_biomes_test:" + id))
                .orElseThrow();
    }

    private static void time(ServerLevel level, long time) {
        level.setDayTime(time);
        level.updateSkyBrightness();
    }

    /** A dark room for both monster lists, with grass in the open for cows on the roof. */
    private static void room(ServerLevel level, ChunkPos chunk, boolean put) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                boolean wall = x == 0 || x == 15 || z == 0 || z == 15;
                for (int y = 151; y <= 154; y++) {
                    if (wall || y == 151 || y == 154) {
                        var block = y == 154 ? Blocks.GRASS_BLOCK : Blocks.STONE;
                        level.setBlock(
                                chunk.getBlockAt(x, y, z),
                                (put ? block : Blocks.AIR).defaultBlockState(),
                                2);
                    }
                }
            }
        }
    }

    private static void fill(ServerLevel level, BlockPos pos, String biome) {
        level.getServer()
                .getCommands()
                .performPrefixedCommand(
                        level.getServer()
                                .createCommandSourceStack()
                                .withPosition(pos.getCenter())
                                .withSuppressedOutput(),
                        "fillbiome ~-8 ~-6 ~-8 ~7 ~6 ~7 " + biome);
    }
}
