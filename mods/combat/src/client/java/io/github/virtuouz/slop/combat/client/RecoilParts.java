package io.github.virtuouz.slop.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.mixin.QuadrupedParts;
import io.github.virtuouz.slop.core.client.MobRecoil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Added after setupAnim, restored after the layers. Model instances are shared by a whole species.
 */
public final class RecoilParts {
    private record Saved(ModelPart part, PartPose pose, float x, float y, float z) {}

    private final List<Saved> saved = new ArrayList<>(5);

    private ModelPart save(ModelPart p) {
        saved.add(new Saved(p, p.storePose(), p.xScale, p.yScale, p.zScale));
        return p;
    }

    public void restore() {
        for (Saved s : saved) {
            s.part.loadPose(s.pose);
            s.part.xScale = s.x;
            s.part.yScale = s.y;
            s.part.zScale = s.z;
        }
        saved.clear();
    }

    public void dropped(float amount, EntityModel<?> model, boolean hurt) {
        if (!(model instanceof HumanoidModel<?> human)) return;
        for (var leg : List.of(human.leftLeg, human.rightLeg)) save(leg).xRot *= 1 - amount;
        if (!hurt) return;
        var pitch = -.33F * amount;
        var turn = new Quaternionf().rotationX(pitch);
        for (var part : List.of(human.head, human.hat, human.body, human.leftArm, human.rightArm)) {
            socket(save(part), turn);
            if (part == human.leftArm || part == human.rightArm) {
                part.xRot += (.19F - part.xRot) * amount;
                part.y += amount;
            } else part.xRot += pitch;
        }
    }

    public void add(MobRecoil r, EntityModel<?> model, PoseStack stack) {
        // Another mod may have ended the last drawing early.
        restore();
        float side = r.side(), back = r.back(), down = r.down();
        if (model instanceof HumanoidModel<?> human) {
            // Swing the shoulder line around the belt. Keep arm sockets and neck attached.
            float pitch = (.54F * down - .25F * back) * r.shoulder();
            float yaw = (.44F * r.shoulder() + .12F * r.hips()) * side;
            float roll = .33F * side * r.shoulder();
            Quaternionf turn = new Quaternionf().rotationZYX(roll, yaw, pitch);
            ModelPart body = save(human.body);
            socket(body, turn);
            body.xRot += pitch;
            body.yRot += yaw;
            body.zRot += roll;
            for (ModelPart head : List.of(human.head, human.hat)) {
                socket(save(head), turn);
                head.xRot += (.85F * down - .32F * back) * r.head();
                head.yRot -= .64F * side * r.head();
                head.zRot += .56F * side * r.head();
            }
            for (ModelPart arm : List.of(human.leftArm, human.rightArm)) {
                socket(save(arm), turn);
                arm.xRot += (.64F * back + .49F * down) * r.arms();
                arm.zRot -= (.79F * side + (arm == human.leftArm ? .18F : -.18F)) * r.arms();
                arm.yRot -= .44F * side * r.arms();
            }
        } else if (model instanceof QuadrupedParts animal) {
            muzzle(save(animal.slop_combat$head()), r);
            ModelPart body = save(animal.slop_combat$body());
            body.xRot += (.18F * down - .12F * back) * r.shoulder();
            body.zRot -= .19F * side * r.shoulder();
            body.y += .9F * down * r.hips();
            body.z += back * r.hips();
        } else if (model instanceof SpiderModel<?> spider) {
            var root = spider.root();
            muzzle(save(root.getChild("head")), r);
            ModelPart chest = save(root.getChild("body0"));
            chest.y += 1.25F * down * r.shoulder();
            chest.x += side * r.shoulder();
            chest.yRot += .28F * side * r.shoulder();
            ModelPart abdomen = save(root.getChild("body1"));
            abdomen.x -= 2 * side * r.hips();
            abdomen.y -= down * r.hips();
            abdomen.xRot -= .23F * down * r.hips();
            abdomen.z += 1.4F * back * r.hips();
        } else {
            // In model space y=1.501 is the ground.
            stack.translate(0, 1.501, 0);
            stack.scale(1, 1 - .055F * r.shoulder() * (1 + down * .6F), 1);
            stack.mulPose(new Quaternionf().rotationY(.16F * (side + .18F * back) * r.shoulder()));
            stack.translate(0, -1.501, 0);
        }
    }

    private static void socket(ModelPart part, Quaternionf turn) {
        Vector3f p = new Vector3f(part.x, part.y - 12, part.z).rotate(turn);
        part.setPos(p.x, p.y + 12, p.z);
    }

    private static void muzzle(ModelPart p, MobRecoil r) {
        p.xRot += (.66F * r.down() - .32F * r.back()) * r.head();
        p.yRot -= .74F * r.side() * r.head();
        p.zRot += .26F * r.side() * r.head();
        p.x += 1.9F * r.side() * r.shoulder();
        p.y += 1.6F * r.down() * r.shoulder();
        p.z += 1.75F * r.back() * r.shoulder();
    }
}
