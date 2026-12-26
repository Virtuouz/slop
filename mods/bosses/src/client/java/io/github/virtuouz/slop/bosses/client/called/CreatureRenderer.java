package io.github.virtuouz.slop.bosses.client.called;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.called.CalledCreature;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * A plain figure for every called creature until they have their models: a black body on four
 * stubs, with an outline and eyes of its color.
 */
public final class CreatureRenderer extends EntityRenderer<CalledCreature> {
    private static final int DARK = 0x0d090c;
    private static final int STRUCK = 0xffffff;
    private static final float RIM = 0.05F;
    private static final int MARK_SIDES = 16;

    public CreatureRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            CalledCreature creature,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        float share = creature.stageShare(partialTick);
        float size = 1;
        float swollen = 0;
        int rim = creature.rim();
        switch (creature.stage()) {
            case CalledCreature.COMES -> size = Mth.clamp(share * 3 - 2, 0, 1);
            case CalledCreature.GOES -> size = 1 - share;
            case CalledCreature.WARNS -> {
                swollen = share;
                rim = Solid.blend(rim, STRUCK, 0.7F * share);
            }
            default -> {}
        }
        if (creature.hurtTime > 0) {
            rim = STRUCK;
        }
        pose.pushPose();
        if (creature.stage() == CalledCreature.COMES) {
            mark(new Solid(buffers, pose.last()), creature.getBbWidth(), share, rim);
        }
        if (size > 0) {
            pose.mulPose(
                    Axis.YP.rotationDegrees(
                            180 - Mth.rotLerp(partialTick, creature.yBodyRotO, creature.yBodyRot)));
            pose.scale(
                    size * (1 + 0.3F * swollen),
                    size * (1 + 0.15F * swollen),
                    size * (1 + 0.3F * swollen));
            body(creature, new Solid(buffers, pose.last()), partialTick, rim);
        }
        pose.popPose();
        super.render(creature, yaw, partialTick, pose, buffers, light);
    }

    private static void body(CalledCreature creature, Solid solid, float partialTick, int rim) {
        int in = Solid.color(DARK);
        int out = Solid.color(rim);
        float half = creature.getBbWidth() / 2;
        float high = creature.getBbHeight();
        float legs = high * 0.25F;
        // The stubs step in turn as it goes.
        float step = creature.walkAnimation.position(partialTick);
        float lift = legs * 0.5F * Math.min(1, creature.walkAnimation.speed(partialTick) * 2);
        for (int i = 0; i < 4; i++) {
            float x = (i % 2 == 0 ? -0.55F : 0.55F) * half;
            float z = (i < 2 ? -0.55F : 0.55F) * half;
            float up = lift * Math.max(0, Mth.sin(step + (i == 0 || i == 3 ? 0 : Mth.PI)));
            float thick = half * 0.22F;
            solid.outlined(
                    x - thick, up, z - thick, x + thick, up + legs, z + thick, RIM / 2, in, out);
        }
        solid.outlined(-half, legs, -half, half, high, half, RIM, in, out);
        // Its front is where z is least.
        float eye = half * 0.16F;
        float at = Mth.lerp(0.62F, legs, high);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * half * 0.45F;
            float z = -half - 0.01F;
            solid.face(
                    new float[] {x + eye, at - eye, z},
                    new float[] {x - eye, at - eye, z},
                    new float[] {x - eye, at + eye, z},
                    new float[] {x + eye, at + eye, z},
                    out);
        }
    }

    /** On the ground where it is about to come out: a ring that closes. */
    private static void mark(Solid solid, float width, float share, int rim) {
        float outer = width * Mth.lerp(share, 1.6F, 0.7F);
        float inner = outer - 0.08F;
        for (int i = 0; i < MARK_SIDES; i++) {
            float a = Mth.TWO_PI * i / MARK_SIDES;
            float b = Mth.TWO_PI * (i + 1) / MARK_SIDES;
            solid.face(
                    ground(outer, b),
                    ground(outer, a),
                    ground(inner, a),
                    ground(inner, b),
                    Solid.color(rim));
        }
    }

    private static float[] ground(float radius, float angle) {
        return new float[] {Mth.cos(angle) * radius, 0.03F, Mth.sin(angle) * radius};
    }

    @Override
    public ResourceLocation getTextureLocation(CalledCreature creature) {
        return SlopBosses.id("textures/effect/bula_plain.png");
    }
}
