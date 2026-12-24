package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Room for giants, far from every test structure and from each other. */
record Arena(ServerLevel level, BlockPos floor, int halfWidth) {
    private static final int HEIGHT = 40;
    // The test world is kept between runs, and a failed test leaves its mobs behind.
    private static final int ROW = 200_000 + ThreadLocalRandom.current().nextInt(4096) * 512;

    record Boss(Keyword title, EntityType<? extends Mob> type) {
        static final List<Boss> ALL =
                List.of(
                        new Boss(Keywords.WALKING_CATACLYSM, EntityType.CREEPER),
                        new Boss(Keywords.GRAVELORD, EntityType.ZOMBIE),
                        new Boss(Keywords.BONE_SOVEREIGN, EntityType.SKELETON),
                        new Boss(Keywords.SILK_TYRANT, EntityType.SPIDER),
                        new Boss(Keywords.VOID_HERALD, EntityType.ENDERMAN),
                        new Boss(Keywords.HEXMOTHER, EntityType.WITCH),
                        new Boss(Keywords.ARCHSUMMONER, EntityType.EVOKER));
    }

    /** A bedrock floor with air above. Each number is a place of its own. */
    static Arena at(ServerLevel level, int number, int halfWidth) {
        BlockPos floor = new BlockPos(200_000 + number * 128, HEIGHT, ROW);
        Arena arena = new Arena(level, floor, halfWidth);
        arena.chunks(true);
        arena.fill(-halfWidth, 0, -halfWidth, halfWidth, 0, halfWidth, Blocks.BEDROCK);
        arena.fill(-halfWidth, 1, -halfWidth, halfWidth, 10, halfWidth, Blocks.AIR);
        return arena;
    }

    private void chunks(boolean forced) {
        ChunkPos from = new ChunkPos(floor.offset(-halfWidth, 0, -halfWidth));
        ChunkPos to = new ChunkPos(floor.offset(halfWidth, 0, halfWidth));
        ChunkPos.rangeClosed(from, to)
                .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, forced));
        if (!forced) {
            return;
        }
        // Mobs only tick in a chunk whose neighbors are there too. Left to load by themselves,
        // those can take longer than a whole test on a busy machine.
        for (int x = from.x - 2; x <= to.x + 2; x++) {
            for (int z = from.z - 2; z <= to.z + 2; z++) {
                level.getChunk(x, z);
            }
        }
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (BlockPos pos :
                BlockPos.betweenClosed(floor.offset(x1, y1, z1), floor.offset(x2, y2, z2))) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Standing on the floor, this far from its middle. */
    Vec3 spot(double x, double z) {
        return new Vec3(floor.getX() + x, floor.getY() + 1, floor.getZ() + z);
    }

    /** A boss at its tier's size. It has no goals, so it only goes where a test sends it. */
    Mob boss(Boss boss, Tier tier, double x, double z) {
        Mob mob = boss.type.create(level);
        mob.moveTo(spot(x, z));
        mob.setPersistenceRequired();
        mob.removeFreeWill();
        AffixedMobs.assign(mob, tier, List.of(boss.title), false);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Something to attack that survives it. It only moves when a test moves it. */
    Mob victim(double x, double z) {
        Mob cow = EntityType.COW.create(level);
        cow.moveTo(spot(x, z));
        cow.setPersistenceRequired();
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        level.addFreshEntity(cow);
        return cow;
    }

    void close(Mob... mobs) {
        for (Mob mob : mobs) {
            mob.discard();
        }
        chunks(false);
    }
}
