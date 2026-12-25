package io.github.virtuouz.slop.bosses.client.possession;

import io.github.virtuouz.slop.bosses.possession.Puppet;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * A player's model that hangs from strings: the head lolls, the arms are held a little away. Its
 * weapon arm goes up for everyone to see before it comes down.
 */
final class PuppetModel extends PlayerModel<Puppet> {
    private static final float RAISED = -2.9F;

    PuppetModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(
            Puppet puppet,
            float walkPosition,
            float walkSpeed,
            float age,
            float headYaw,
            float headPitch) {
        super.setupAnim(puppet, walkPosition, walkSpeed, age, headYaw, headPitch);
        float sway = Mth.sin(age * 0.07F);
        head.zRot = 0.32F + sway * 0.06F;
        head.xRot += 0.2F;
        rightArm.zRot += 0.3F;
        leftArm.zRot -= 0.3F;
        rightArm.xRot *= 0.3F;
        leftArm.xRot *= 0.3F;
        float partial = age - puppet.tickCount;
        boolean right = puppet.getMainArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? rightArm : leftArm;
        ModelPart other = right ? leftArm : rightArm;
        float side = right ? 1 : -1;
        switch (puppet.attack()) {
            case WINDUP -> {
                // Up fast, then held: the pause before the blow.
                float up = Math.min(1, puppet.attackProgress(partial) * 2);
                up = 1 - (1 - up) * (1 - up);
                arm.xRot = Mth.lerp(up, arm.xRot, RAISED);
                arm.zRot = Mth.lerp(up, arm.zRot, side * 0.25F);
                other.xRot = Mth.lerp(up, other.xRot, -0.6F);
                body.yRot = side * 0.35F * up;
                head.zRot *= 1 - up;
            }
            case STRIKE -> {
                float down = Math.min(1, puppet.attackProgress(partial) * 2);
                arm.xRot = Mth.lerp(down, RAISED, -0.35F);
                arm.zRot = side * -0.2F * down;
                body.yRot = side * Mth.lerp(down, 0.35F, -0.3F);
                head.zRot *= down;
            }
            case NONE -> {}
        }
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
    }
}
