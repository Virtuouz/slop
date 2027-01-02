package io.github.virtuouz.slop.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.impl.net.OpenMessage;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

public final class OpenSign {
    private static final WeakHashMap<LivingEntity, OpenSign> signs = new WeakHashMap<>();
    private int openUntil, fallenUntil;

    private OpenSign() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                OpenMessage.TYPE,
                (message, context) -> {
                    if (context.player().level().getEntity(message.entity())
                            instanceof LivingEntity mob) {
                        var sign = signs.computeIfAbsent(mob, k -> new OpenSign());
                        int end = mob.tickCount + message.left();
                        if (message.fallen()) sign.fallenUntil = end;
                        else sign.openUntil = end;
                    }
                });
    }

    public static float draw(
            LivingEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
        float carry = ShieldFrames.carry(entity, partial);
        if (carry > 0) {
            pose.translate(0, 1.501, 0);
            pose.mulPose(new Quaternionf().rotationX(-.56F * carry));
            pose.translate(0, -1.501, 0);
        }
        var sign = signs.get(entity);
        if (sign == null) return 0;
        float now = entity.tickCount + partial;
        float fall = sign.fallenUntil - now;
        if (fall > 0) {
            float angle = Math.min(1, Math.min(20 - fall, fall) / 3) * 1.34F;
            pose.translate(0, 1.501, 0);
            pose.mulPose(new Quaternionf().rotationX(-angle));
            pose.translate(0, -1.501, 0);
        }
        float left = sign.openUntil - now;
        if (left <= 0 || !ClientSettings.get().showOpen()) return 0;
        var vertices = buffers.getBuffer(RenderType.debugQuads());
        int alpha = Math.round(245 * Math.min(1, left / 30 * 1.45F));
        float flash = Math.clamp((left - 26) / 4, 0, 1);
        float thickness = .044F + .038F * flash;
        float radius = Math.max(.59F, entity.getBbWidth() * .88F);
        for (int n = 0; n < 72; n++) {
            if (n % 12 >= 9) continue;
            for (int corner = 0; corner < 4; corner++) {
                double angle = (n + (corner == 1 || corner == 2 ? 1 : 0)) * Math.PI / 36;
                float x = (float) Math.cos(angle) * radius, z = (float) Math.sin(angle) * radius;
                float y =
                        1.501F
                                - entity.getBbHeight() * .62F
                                + (corner < 2 ? -thickness : thickness);
                vertices.addVertex(pose.last().pose(), x, y, z)
                        .setColor(255, 244 + (int) (11 * flash), 196 + (int) (59 * flash), alpha);
            }
        }
        return Math.min(1, left / 7);
    }
}
