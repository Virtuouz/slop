package io.github.virtuouz.slop.bosses.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.sky.EarlyClouds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws what attacks look like, each kind of effect by its own painter. */
public final class AttackEffectRenderer extends EntityRenderer<AttackEffect> {
    /** Draws one kind of effect, by its age in ticks. */
    @FunctionalInterface
    public interface Painter {
        void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick);
    }

    private static final Map<String, Painter> PAINTERS = new HashMap<>();

    public AttackEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** While the game starts. */
    public static void register(ResourceLocation kind, Painter painter) {
        if (PAINTERS.putIfAbsent(kind.toString(), painter) != null) {
            throw new IllegalStateException(kind + " has two painters");
        }
    }

    @Override
    public void render(
            AttackEffect effect,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        Painter painter = PAINTERS.get(effect.kind());
        if (painter == null) {
            return;
        }
        EarlyClouds.want();
        Vec3 at = effect.getPosition(partialTick);
        Vec3 camera = entityRenderDispatcher.camera.getPosition();
        painter.paint(
                new Paint(buffers, pose.last(), effect, at, camera),
                effect,
                at,
                effect.age() + partialTick,
                partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(AttackEffect effect) {
        // Each brush has its own picture.
        return SlopBosses.id("textures/effect/bula_plain.png");
    }
}
