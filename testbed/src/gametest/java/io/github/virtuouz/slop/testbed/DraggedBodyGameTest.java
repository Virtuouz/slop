package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

public final class DraggedBodyGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void trailingLimbsExpire(GameTestHelper test) {
        var body = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        BodyPose.drag(body, 5);
        test.assertTrue(BodyPose.sample(body, 0).z == 0, "abrupt start");
        test.runAfterDelay(3, () -> test.assertTrue(BodyPose.sample(body, 0).z == -1, "no drag"));
        test.runAfterDelay(
                9,
                () -> {
                    test.assertTrue(BodyPose.sample(body, 0).z == 0, "drag persisted");
                    test.succeed();
                });
    }
}
