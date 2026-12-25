package io.github.virtuouz.slop.bosses.client.possession;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import org.joml.Vector3f;

/**
 * What tells a held body from its owner: a pallor with dark veins, eyes that glow in the caster's
 * color, and strings from head and hands up to a wooden cross that nobody holds. Nothing flashes.
 */
final class MarksLayer extends RenderLayer<Puppet, PuppetModel> {
    private static final ResourceLocation PALLOR = texture("pallor");
    private static final ResourceLocation EYES = texture("eyes");
    private static final ResourceLocation WHITE = texture("white");

    // In the model's own space, where up is minus: the neck is 0 and the head ends at -0.5.
    private static final float KNOT = -1.45F;

    MarksLayer(RenderLayerParent<Puppet, PuppetModel> parent) {
        super(parent);
    }

    private static ResourceLocation texture(String name) {
        return SlopBosses.id("textures/possession/" + name + ".png");
    }

    @Override
    public void render(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            Puppet puppet,
            float walkPosition,
            float walkSpeed,
            float partialTick,
            float age,
            float headYaw,
            float headPitch) {
        PuppetModel model = getParentModel();
        int color = 0xFF000000 | puppet.color();
        if (!puppet.isInvisible()) {
            model.renderToBuffer(
                    pose,
                    buffers.getBuffer(RenderType.entityTranslucent(PALLOR)),
                    light,
                    OverlayTexture.NO_OVERLAY,
                    -1);
        }
        model.renderToBuffer(
                pose,
                buffers.getBuffer(RenderType.eyes(EYES)),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                color);
        strings(pose, buffers, light, model, color);
    }

    private void strings(
            PoseStack pose, MultiBufferSource buffers, int light, PuppetModel model, int color) {
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        Vector3f[] ends = {
            anchor(model.head, 0, -8), anchor(model.rightArm, -1, 9), anchor(model.leftArm, 1, 9)
        };
        Vector3f[] knots = {
            new Vector3f(0, KNOT, -0.05F),
            new Vector3f(-0.42F, KNOT + 0.04F, 0),
            new Vector3f(0.42F, KNOT + 0.04F, 0)
        };
        int strong = FastColor.ARGB32.color(230, color);
        int faint = FastColor.ARGB32.color(110, color);
        for (int i = 0; i < ends.length; i++) {
            ribbon(pose, glow, ends[i], knots[i], 0.014F, strong, faint, LightTexture.FULL_BRIGHT);
        }
        // The strings of the unseen hand, up into the dark.
        ribbon(
                pose,
                glow,
                knots[0],
                new Vector3f(0, KNOT - 1.1F, 0),
                0.012F,
                faint,
                FastColor.ARGB32.color(0, color),
                LightTexture.FULL_BRIGHT);
        // Only now: a second buffer ends the first.
        VertexConsumer wood = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        int bar = 0xFF1C1512;
        ribbon(pose, wood, knots[1], knots[2], 0.045F, bar, bar, light);
        Vector3f front = new Vector3f(0, KNOT, -0.34F);
        Vector3f back = new Vector3f(0, KNOT, 0.24F);
        ribbon(pose, wood, front, back, 0.045F, bar, bar, light);
    }

    /** A point of a part, given in its pixels, in the model's space. */
    private static Vector3f anchor(ModelPart part, float x, float y) {
        PoseStack local = new PoseStack();
        part.translateAndRotate(local);
        return local.last().pose().transformPosition(new Vector3f(x / 16, y / 16, 0));
    }

    /** Two flat strips crossed, so that it shows from every side. */
    private static void ribbon(
            PoseStack pose,
            VertexConsumer buffer,
            Vector3f from,
            Vector3f to,
            float width,
            int fromColor,
            int toColor,
            int light) {
        Vector3f along = new Vector3f(to).sub(from).normalize();
        Vector3f other = Math.abs(along.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f side = new Vector3f(along).cross(other).normalize().mul(width);
        Vector3f across = new Vector3f(along).cross(side).normalize().mul(width);
        for (Vector3f half : new Vector3f[] {side, across}) {
            vertex(pose, buffer, new Vector3f(from).sub(half), fromColor, light);
            vertex(pose, buffer, new Vector3f(from).add(half), fromColor, light);
            vertex(pose, buffer, new Vector3f(to).add(half), toColor, light);
            vertex(pose, buffer, new Vector3f(to).sub(half), toColor, light);
        }
    }

    private static void vertex(
            PoseStack pose, VertexConsumer buffer, Vector3f at, int color, int light) {
        buffer.addVertex(pose.last(), at.x, at.y, at.z)
                .setColor(color)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose.last(), 0, -1, 0);
    }
}
