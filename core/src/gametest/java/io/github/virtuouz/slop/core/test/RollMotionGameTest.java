package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.RollMotion;
import io.github.virtuouz.slop.core.api.combat.RollStrikes;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

public final class RollMotionGameTest implements FabricGameTest {
    private static final Map<UUID, Integer> TAKEN = new HashMap<>();

    static {
        RollStrikes.offer(
                TestGear.id("motion"),
                new RollStrikes.Stride() {
                    @Override
                    public double blocks(ServerPlayer player, boolean heavy) {
                        return TAKEN.containsKey(player.getUUID()) ? 7 : 0;
                    }

                    @Override
                    public void taken(ServerPlayer player, Entity target) {
                        TAKEN.merge(player.getUUID(), 1, Integer::sum);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void engineOwnsFirstSwing(GameTestHelper test) {
        ServerPlayer player = test.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(test.absoluteVec(new Vec3(1, 2, 4)));
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(7, 2, 4));
        zombie.setNoGravity(true);
        player.lookAt(Anchor.EYES, zombie.getEyePosition());
        player.setOnGround(true);
        TAKEN.put(player.getUUID(), 0);
        for (var result :
                new RollMotion.Result[] {RollMotion.Result.DECLINED, RollMotion.Result.TAKEN}) {
            CombatSignals.ROLL.invoker().onRoll(player, player.position(), player.getLookAngle());
            double[] offered = {0};
            RollMotion.route(
                    player,
                    (who, blocks) -> {
                        offered[0] += blocks;
                        return result;
                    });
            CombatSignals.ROLL_END.invoker().onRollEnd(player);
            CombatSignals.SWING.invoker().onSwing(player, false);
            CombatSignals.SWING.invoker().onSwing(player, false);
            test.assertTrue(
                    Math.abs(offered[0] - 4.4) < .01, "expected one target gap, got " + offered[0]);
        }
        test.assertTrue(TAKEN.remove(player.getUUID()) == 1, "wrong payment count");
        player.hurtMarked = false;
        test.runAfterDelay(
                1,
                () -> {
                    test.assertTrue(!player.hurtMarked, "core also pushed");
                    test.succeed();
                });
    }
}
