package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.InCombat;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Who is in a fight, and who in one against a boss. */
public final class FightsGameTest implements FabricGameTest {
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void blowsAreAFightAndFallingIsNot(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(3, 2, 3)));
        // Nothing hurts a player in their first three seconds.
        for (int i = 0; i < 61; i++) {
            player.tick();
        }
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 5));
        player.hurt(player.damageSources().fall(), 1);
        cow.hurt(player.damageSources().playerAttack(player), 1);
        helper.assertFalse(InCombat.within(player, 200), "Falling and hunting count");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().mobAttack(zombie), 1);
        helper.assertTrue(InCombat.within(player, 0), "A blow doesn't count");
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertFalse(InCombat.within(player, 15), "It never ends");
                    zombie.hurt(player.damageSources().playerAttack(player), 1000);
                    helper.assertTrue(InCombat.within(player, 0), "The deadly blow doesn't count");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void theWitherIsABossFight(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 here = helper.absoluteVec(new Vec3(3, 300, 3));
        player.setPos(here);
        helper.assertFalse(BossFights.includes(player), "In a fight against nobody");
        var wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new BlockPos(5, 300, 5));
        helper.assertTrue(
                BossFights.includes(player) && BossFights.reaches(helper.getLevel(), here),
                "Not in the fight");
        helper.assertFalse(
                BossFights.reaches(helper.getLevel(), here.add(0, 90, 0)), "It has no end");
        wither.discard();
        helper.assertFalse(BossFights.includes(player), "Still in the fight");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }
}
