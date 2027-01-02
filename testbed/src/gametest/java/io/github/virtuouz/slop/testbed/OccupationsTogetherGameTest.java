package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/** Slop Occupations next to Mob Affixes. Neither knows the other, and no mob gets both. */
public final class OccupationsTogetherGameTest implements FabricGameTest {
    private static final ResourceLocation GUARD = SlopOccupations.id("guard");
    private static final int MANY = 1_000;

    private static Mob create(GameTestHelper helper, EntityType<? extends Mob> type) {
        ServerLevel level = helper.getLevel();
        Mob mob = type.create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        mob.moveTo(pos, 0, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.PATROL, null);
        mob.setBaby(false);
        return mob;
    }

    /** First tiers, then occupations for some of those who are left. */
    // Alone, as the gear of other tests' players changes how many get a tier.
    @GameTest(template = EMPTY_STRUCTURE, batch = "occupations_tiers")
    public void nobodyHasATierAndAnOccupation(GameTestHelper helper) {
        var seeds = net.minecraft.util.RandomSource.create(551);
        int tiers = 0;
        int occupations = 0;
        for (int i = 0; i < MANY; i++) {
            Mob mob = create(helper, EntityType.PILLAGER);
            mob.getRandom().setSeed(seeds.nextLong());
            helper.getLevel().addFreshEntity(mob);
            mob = (Mob) helper.getLevel().getEntity(mob.getUUID());
            boolean tier = Mobs.hasTier(mob);
            boolean occupation = Occupations.of(mob).isPresent();
            helper.assertFalse(tier && occupation, "One has both");
            tiers += tier ? 1 : 0;
            occupations += occupation ? 1 : 0;
            mob.discard();
        }
        // As many tiers as without occupations: 28%, and as many occupations.
        helper.assertTrue(Math.abs(tiers - 280) < 75, tiers + " of 1000 have a tier");
        double share = 100.0 * occupations / MANY;
        helper.assertTrue(Math.abs(share - 28) < 6, share + "% of all have an occupation");
        helper.succeed();
    }

    /** Tests that place a mob to hit it rely on this: a tier could make it blink away. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsPlacedByTestsArePlain(GameTestHelper helper) {
        for (int i = 0; i < 200; i++) {
            Mob mob = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
            helper.assertFalse(Mobs.hasTier(mob), "It rolled a tier");
            mob.discard();
        }
        helper.succeed();
    }

    /** One for whom a place has a use never becomes a miniboss, also not by turning. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoWasGivenOneNeverRollsATier(GameTestHelper helper) {
        for (int i = 0; i < 200; i++) {
            Mob mob = create(helper, EntityType.PIGLIN);
            helper.assertTrue(Occupations.give(mob, GUARD), "It should become a guard");
            helper.getLevel().addFreshEntity(mob);
            helper.assertFalse(Mobs.hasTier(mob), "A guard has a tier");
            helper.assertTrue(
                    Occupations.of(mob).equals(Optional.of(GUARD)), "It is no guard any more");
            Mob turned = mob.convertTo(EntityType.ZOMBIFIED_PIGLIN, true);
            helper.assertFalse(Mobs.hasTier(turned), "It got a tier by turning");
            turned.discard();
        }
        helper.succeed();
    }

    /** Also one whose tier only shows once there is room for it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoHasATierIsLeftAlone(GameTestHelper helper) {
        Mob iron = create(helper, EntityType.PILLAGER);
        AffixedMobs.give(iron, Tier.IRON, List.of());
        Mob waiting = create(helper, EntityType.PILLAGER);
        AffixedMobs.pend(waiting, Tier.NETHERITE);
        for (Mob mob : List.of(iron, waiting)) {
            helper.assertTrue(Mobs.hasTier(mob), "The core doesn't know of its tier");
            helper.assertFalse(Occupations.give(mob, GUARD), "It was made a guard");
        }
        iron.discard();
        waiting.discard();
        helper.succeed();
    }
}
