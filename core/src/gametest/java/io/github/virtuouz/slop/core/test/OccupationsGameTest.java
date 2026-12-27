package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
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

/** Without a mod that knows occupations or tiers, nobody has any and nothing breaks. */
public final class OccupationsGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutAModNobodyHasOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob mob = EntityType.PILLAGER.create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        mob.moveTo(pos, 0, 0);
        helper.assertTrue(Mobs.spawnReason(mob).isEmpty(), "Nobody said how it came");
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.PATROL, null);
        helper.assertTrue(
                Mobs.spawnReason(mob).equals(Optional.of(MobSpawnType.PATROL)), "It patrols");
        level.addFreshEntity(mob);
        helper.assertTrue(Mobs.spawnReason(mob).isEmpty(), "It has long been there");
        ResourceLocation guard =
                ResourceLocation.fromNamespaceAndPath("slop_occupations", "guard");
        helper.assertFalse(Occupations.give(mob, guard), "Nobody knows what a guard is");
        helper.assertTrue(Occupations.of(mob).isEmpty(), "It has an occupation");
        helper.assertFalse(Mobs.hasTier(mob), "It has a tier");
        mob.discard();
        helper.succeed();
    }
}
