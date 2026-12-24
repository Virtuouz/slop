package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Shared by the in-game tests. */
final class TestMobs {
    static {
        // Otherwise mobs vanish when the only player is one from a test far away. That goes for
        // those a boss calls too.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                mob.setPersistenceRequired();
            }
        });
    }

    private TestMobs() {}

    static final BlockPos POS = new BlockPos(4, 2, 4);

    static <T extends Mob> T spawn(
            GameTestHelper helper, EntityType<T> type, Tier tier, Keyword... keywords) {
        loadAround(helper);
        T mob = type.create(helper.getLevel());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(POS));
        mob.moveTo(pos.x, pos.y, pos.z, 0, 0);
        mob.setNoAi(true);
        AffixedMobs.assign(mob, tier, List.of(keywords), false);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /**
     * Keeps the chunks around the test ticking, and waits until they do. Only its own does by
     * itself, and a mob or a bolt a few blocks further may be in the next one, where it isn't
     * found. Tests tick much faster than chunks load, so asking for them isn't enough.
     */
    private static void loadAround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> chunks =
                ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(POS)), 1).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        // The server itself stops loading chunks when it is behind, so this does it here.
        long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (!chunks.stream().allMatch(chunk -> isTicking(level, chunk))
                && System.nanoTime() < giveUp) {
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
        helper.assertTrue(
                chunks.stream().allMatch(chunk -> isTicking(level, chunk)),
                "the chunks around the test don't tick");
    }

    private static boolean isTicking(ServerLevel level, ChunkPos chunk) {
        return level.isPositionEntityTicking(chunk.getWorldPosition());
    }

    /** Keeps a titled miniboss from using any but these moves, so a test knows what comes. */
    static void onlyMoves(Mob boss, Keyword title, String... allowed) {
        List<String> names = new ArrayList<>(Behaviors.moveNames(title));
        names.add("enrage");
        names.removeAll(List.of(allowed));
        names.forEach(name -> Cooldowns.start(boss, "move." + name, 1_000_000));
    }

    static void same(GameTestHelper helper, Object expected, Object actual, String what) {
        helper.assertTrue(
                expected.equals(actual), what + ": expected " + expected + " but got " + actual);
    }

    static void near(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(
                Math.abs(expected - actual) < 0.01,
                what + ": expected " + expected + " but got " + actual);
    }
}
