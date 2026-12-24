package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Shared by the in-game tests. */
final class TestMobs {
    private TestMobs() {}

    static final BlockPos POS = new BlockPos(4, 2, 4);

    /**
     * A titled boss gets the size its moves are made for, not its tier's: the tests of what a move
     * does place their victims by blocks in a small structure. The balance tests and {@code
     * GiantsGameTest} cover the real sizes.
     */
    static <T extends Mob> T spawn(
            GameTestHelper helper, EntityType<T> type, Tier tier, Keyword... keywords) {
        T mob = spawnFullSize(helper, type, tier, keywords);
        for (Keyword keyword : keywords) {
            if (!Behaviors.moveNames(keyword).isEmpty()) {
                Sizes.pin(mob, Behaviors.designSize(keyword), 0, 0);
            }
        }
        return mob;
    }

    static <T extends Mob> T spawnFullSize(
            GameTestHelper helper, EntityType<T> type, Tier tier, Keyword... keywords) {
        T mob = type.create(helper.getLevel());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(POS));
        mob.moveTo(pos.x, pos.y, pos.z, 0, 0);
        mob.setNoAi(true);
        // Otherwise mobs vanish when the only player is one from a test far away.
        mob.setPersistenceRequired();
        AffixedMobs.assign(mob, tier, List.of(keywords), false);
        helper.getLevel().addFreshEntity(mob);
        return mob;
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
