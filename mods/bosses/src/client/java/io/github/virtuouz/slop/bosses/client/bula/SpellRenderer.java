package io.github.virtuouz.slop.bosses.client.bula;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.bula.Spell;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws what Bula's attacks look like, each by its own painter. */
public final class SpellRenderer extends EntityRenderer<Spell> {
    /** Draws one kind of spell, by its age in ticks. */
    @FunctionalInterface
    interface Painter {
        void paint(Paint paint, Spell spell, Vec3 at, float age, float partialTick);
    }

    public SpellRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static Painter painter(Spell.Kind kind) {
        return switch (kind) {
            case GAZE -> GazePainter::paint;
            case VORTEX -> VortexPainter::paint;
        };
    }

    @Override
    public void render(
            Spell spell,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        Vec3 at = spell.getPosition(partialTick);
        Vec3 camera = entityRenderDispatcher.camera.getPosition();
        painter(spell.kind())
                .paint(
                        new Paint(buffers, pose.last(), spell, at, camera),
                        spell,
                        at,
                        spell.age() + partialTick,
                        partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(Spell spell) {
        return SlopBosses.id("textures/effect/bula_glow.png");
    }
}
