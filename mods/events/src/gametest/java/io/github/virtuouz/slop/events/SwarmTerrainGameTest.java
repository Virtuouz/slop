package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;

public final class SwarmTerrainGameTest implements FabricGameTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:swarm");

    // First matches on a fixed lattice by biome at y=68, before generating blocks.
    // x=128*(37k mod 251 -125), z=128*(91k mod 257 -128).
    private record Site(long seed, String biome, int x, int z) {}

    private static final List<Site> SITES =
            List.of(
                    new Site(22401, "plains", -1792, -14336),
                    new Site(22401, "forest", -5504, -10240),
                    new Site(22401, "forest", -9216, -6144),
                    new Site(22401, "savanna", -12928, -2048),
                    new Site(22401, "taiga", -14592, 640),
                    new Site(22401, "beach", 10112, 8832),
                    new Site(22401, "taiga", 7424, -4224),
                    new Site(22401, "savanna", -13184, -15232),
                    new Site(22401, "windswept_hills", -6400, -4992),
                    new Site(22401, "windswept_hills", -9088, 6656),
                    new Site(22402, "windswept_hills", -16000, -16384),
                    new Site(22402, "plains", -11264, -4736),
                    new Site(22402, "taiga", -6528, 6912),
                    new Site(22402, "savanna", 12416, -12288),
                    new Site(22402, "plains", -14976, -640),
                    new Site(22402, "forest", -768, 1408),
                    new Site(22402, "beach", 14464, -13696),
                    new Site(22402, "savanna", -3456, -11648),
                    new Site(22402, "beach", 1280, 0),
                    new Site(22402, "windswept_hills", -11392, -5120),
                    new Site(22403, "forest", -6528, 6912),
                    new Site(22403, "savanna", -1792, -14336),
                    new Site(22403, "plains", -14976, -640),
                    new Site(22403, "beach", 8704, -8192),
                    new Site(22403, "forest", 13440, 3456),
                    new Site(22403, "plains", 10752, -9600),
                    new Site(22403, "taiga", 2304, 15744),
                    new Site(22403, "beach", -13568, 16384),
                    new Site(22403, "taiga", 3712, -128),
                    new Site(22403, "windswept_hills", 10368, 13824));

    @GameTest(template = EMPTY_STRUCTURE)
    public void terrain(GameTestHelper h) throws IOException {
        if (!Boolean.getBoolean("slop.swarmSurvey")) {
            h.succeed();
            return;
        }
        var root = Files.createTempDirectory("swarm-survey");
        var server = h.getLevel().getServer();
        var storage = LevelStorageSource.createDefault(root);
        int open = 0, closed = 0;
        for (var site : SITES) {
            try (var save = storage.createAccess("terrain")) {
                // Use the normal generator through decoration. The GameTest preset is flat.
                try (var world =
                        new ServerLevel(
                                server,
                                Util.backgroundExecutor(),
                                save,
                                server.getWorldData().overworldData(),
                                Level.OVERWORLD,
                                WorldPresets.getNormalOverworld(server.registryAccess()),
                                LoggerChunkProgressListener.createCompleted(),
                                false,
                                site.seed,
                                List.of(),
                                false,
                                null) {
                            @Override
                            public long getSeed() {
                                return site.seed;
                            }
                        }) {
                    ChunkAccess[][] chunks = new ChunkAccess[4][4];
                    for (int a = 0; a < 4; a++)
                        for (int b = 0; b < 4; b++)
                            chunks[a][b] =
                                    world.getChunkSource()
                                            .getChunk(
                                                    (site.x >> 4) - 2 + a,
                                                    (site.z >> 4) - 2 + b,
                                                    ChunkStatus.FEATURES,
                                                    true);
                    var chunk = chunks[2][2];
                    int y =
                            chunk.getHeight(
                                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.x, site.z);
                    while (chunk.getBlockState(new BlockPos(site.x, y, site.z)).is(BlockTags.LOGS))
                        y--;
                    var center = h.absolutePos(new BlockPos(2, 70, 2));
                    var level = h.getLevel();
                    var range =
                            BlockPos.betweenClosed(
                                    center.offset(-28, -16, -28), center.offset(28, 16, 28));
                    try {
                        for (var p : range) {
                            var d = p.subtract(center);
                            var state =
                                    chunks[(d.getX() >> 4) + 2][(d.getZ() >> 4) + 2].getBlockState(
                                            d.offset(site.x, y + 1, site.z));
                            if (!state.isAir()) level.setBlock(p, state, 18);
                        }
                        String a = trial(h, center, true);
                        String b = trial(h, center, false);
                        SlopEvents.LOG.info("TRIAL {} y={} open={} closed={}", site, y + 1, a, b);
                        if (a.equals("arrived")) open++;
                        if (b.equals("arrived")) closed++;
                    } finally {
                        for (var p : range)
                            if (!level.getBlockState(p).isAir())
                                level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                    }
                }
                save.deleteLevel();
            }
        }
        Files.delete(root);
        SlopEvents.LOG.info("TRIAL totals open={} closed={}", open, closed);
        h.assertTrue(open >= 27, "Only " + open + " open arrivals");
        h.succeed();
    }

    private static String trial(GameTestHelper h, BlockPos center, boolean open) {
        var level = h.getLevel();
        // A 7x7 cabin with a two-block landing. Leave the rest of the site alone.
        for (var pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 3, 3))) {
            var d = pos.subtract(center);
            boolean wall =
                    d.getY() == -1
                            || d.getY() == 3
                            || Math.abs(d.getX()) == 3
                            || Math.abs(d.getZ()) == 3;
            level.setBlock(pos, (wall ? Blocks.OAK_PLANKS : Blocks.AIR).defaultBlockState(), 18);
            if (wall) PlacedBlocks.set(level, pos, true);
        }
        var door = center.south(3);
        for (int i = 1; i <= 2; i++) {
            var p = door.south(i);
            level.setBlock(p.below(), Blocks.OAK_PLANKS.defaultBlockState(), 18);
            for (int j = 0; j < 3; j++)
                level.setBlock(p.above(j), Blocks.AIR.defaultBlockState(), 18);
        }
        var lower = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, open);
        level.setBlock(door, lower, 18);
        level.setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
        var bed = center.west(2).north();
        var foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlock(bed, foot, 18);
        level.setBlock(bed.north(), foot.setValue(BedBlock.PART, BedPart.HEAD), 18);
        var player = EventsGameTest.join(h, center);
        player.setRespawnPosition(level.dimension(), bed.north(), 0, false, false);
        var book = EventsGameTest.reset(level);
        level.random.setSeed(224L);
        try {
            h.assertTrue(book.start(ID, player), "start");
            var run = book.running.get(ID);
            double best = Double.MAX_VALUE;
            while (book.running.containsKey(ID)) {
                book.tick();
                for (var mob : EventsGameTest.mobs(level, run.run)) {
                    if (mob.tickCount == 0) mob.getRandom().setSeed(224L);
                    level.tickNonPassenger(mob);
                    best = Math.min(best, mob.distanceToSqr(player));
                    if (mob.isWithinMeleeAttackRange(player) && mob.hasLineOfSight(player)) {
                        h.assertTrue(
                                open
                                        ? level.getBlockState(door) == lower
                                        : level.getBlockState(door).isAir(),
                                "Wrong door");
                        return "arrived";
                    }
                }
            }
            return book.lastFailures.getOrDefault(
                    ID,
                    (level.getBlockState(door).isAir() ? "breached" : "intact")
                            + " timeout closest="
                            + Math.sqrt(best));
        } finally {
            EventsGameTest.reset(level);
            EventsGameTest.leave(player);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(30))
                    .forEach(ItemEntity::discard);
        }
    }
}
