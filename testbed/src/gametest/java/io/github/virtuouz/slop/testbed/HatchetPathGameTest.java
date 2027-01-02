package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.hatchet.PiecePath;
import io.github.virtuouz.slop.combat.impl.weapon.hatchet.Wrench;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

public final class HatchetPathGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void release(GameTestHelper t) {
        var start = new Vec3(.87, 1.32, .35);
        var end = new Vec3(.85, 1.4, 6);
        var path = new PiecePath(start, end, 100, 1.25, 1.08);
        t.assertTrue(path.at(100).equals(start), "release");
        for (double tick = 100; tick < 104.5; tick += .25) {
            double speed = 4 * path.at(tick + .25).distanceTo(path.at(tick));
            t.assertTrue(speed >= 1.1 && speed <= 1.4, "free flight speed");
        }
        t.assertTrue(path.at(105).distanceTo(end) < 1e-6, "arrival");
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruption(GameTestHelper t) {
        var ordinary = t.spawn(EntityType.HUSK, 2, 2, 2);
        var boss = t.spawn(EntityType.WARDEN, 4, 2, 4);
        ordinary.setNoAi(true);
        boss.setNoAi(true);
        var player = t.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ordinary.swinging = boss.swinging = true;
        Wrench.bite(ordinary);
        Wrench.bite(boss);
        t.assertTrue(!ordinary.swinging && boss.swinging, "running swing");
        t.assertTrue(!player.hurt(ordinary.damageSources().mobAttack(ordinary), 2), "running hit");
        t.assertTrue(player.hurt(boss.damageSources().mobAttack(boss), 2), "boss stopped");
        t.runAfterDelay(
                15,
                () -> {
                    t.assertTrue(
                            !PiecePath.checked(ordinary), "interruption lasted beyond the wrench");
                    t.succeed();
                });
    }
}
