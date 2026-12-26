package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Stance;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws one kind of boss, with the model of the look it wears. */
final class BossRenderer extends EntityRenderer<Boss> {
    private final Map<String, LookRenderer<Boss>> looks = new HashMap<>();

    BossRenderer(EntityRendererProvider.Context context, BossKind kind) {
        super(context);
        // Made anew with every resource reload, which is also when files are looked for again.
        kind.looks()
                .forEach((name, look) ->
                        looks.put(
                                name,
                                LookRenderer.create(
                                        context,
                                        Bosses.type(kind.name()),
                                        kind.name(),
                                        kind.width(),
                                        kind.height(),
                                        look)));
    }

    private LookRenderer<Boss> look(Boss boss) {
        return looks.getOrDefault(boss.look(), looks.get(""));
    }

    @Override
    public void render(
            Boss boss,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (boss.isGone()) {
            return;
        }
        if (boss.stance() != null) {
            renderHeld(boss, boss.stance(), partialTick, pose, buffers, light);
        } else if (CelophaneLight.applies(boss)) {
            CelophaneLight.render(
                    boss,
                    buffers,
                    light,
                    lit -> look(boss).render(boss, yaw, partialTick, pose, buffers, lit));
        } else {
            look(boss).render(boss, yaw, partialTick, pose, buffers, light);
        }
    }

    /** Turned, and if it steps across the ground also placed, as when it took its pose. */
    private void renderHeld(
            Boss boss,
            Stance stance,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        float body = boss.yBodyRot;
        float bodyBefore = boss.yBodyRotO;
        float head = boss.yHeadRot;
        float headBefore = boss.yHeadRotO;
        float pitch = boss.getXRot();
        float pitchBefore = boss.xRotO;
        boss.yBodyRot = stance.bodyYaw();
        boss.yBodyRotO = stance.bodyYaw();
        boss.yHeadRot = stance.headYaw();
        boss.yHeadRotO = stance.headYaw();
        boss.setXRot(stance.pitch());
        boss.xRotO = stance.pitch();
        pose.pushPose();
        if (stance.stepsAcross()) {
            Vec3 off = stance.place().subtract(boss.getPosition(partialTick));
            pose.translate(off.x, off.y, off.z);
        }
        look(boss).render(boss, stance.bodyYaw(), partialTick, pose, buffers, light);
        pose.popPose();
        boss.yBodyRot = body;
        boss.yBodyRotO = bodyBefore;
        boss.yHeadRot = head;
        boss.yHeadRotO = headBefore;
        boss.setXRot(pitch);
        boss.xRotO = pitchBefore;
    }

    @Override
    public ResourceLocation getTextureLocation(Boss boss) {
        return look(boss).getTextureLocation(boss);
    }
}
