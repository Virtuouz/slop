package io.github.virtuouz.slop.metals.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.metals.client.mixin.ItemRendererAccessor;
import io.github.virtuouz.slop.metals.impl.anvil.Rhythm;
import io.github.virtuouz.slop.metals.impl.anvil.Workpiece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Hot metal on an anvil. It is the picture of what it becomes, pressed together into a thick,
 * crooked bar at first, and each blow draws it out further. So any item works, without a picture of
 * its own for this. The heat runs from both ends to the middle and is there on the beat.
 */
final class WorkpieceRenderer extends EntityRenderer<Workpiece> {
    private static final int INTS = 8;
    private static final float ROOT = Mth.SQRT_OF_TWO;

    // The first bar next to the finished piece.
    private static final float SHORT = 0.42F;
    private static final float WIDE = 0.8F;
    private static final float HIGH = 0.13F;
    private static final float CROOKED = 0.16F;

    private static final float LONGEST = 0.98F;
    private static final float USUAL = 0.85F;

    // How long a blow takes to go through the metal, in ticks.
    private static final double SPREADS = 5;

    // As it glows, the coldest first: red, orange, yellow, nearly white.
    private static final float[][] GLOW = {
        {0.16F, 0.02F, 0.02F},
        {0.62F, 0.09F, 0.03F},
        {1, 0.38F, 0.06F},
        {1, 0.76F, 0.26F},
        {1, 0.96F, 0.78F}
    };

    WorkpieceRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Workpiece piece) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    /** One picture in one moment. */
    private static final class Shape {
        // Half of the picture's length and where its middle is, along its diagonal and across.
        private float half = 0.01F;
        private float along;
        private float across;
        // Its lowest point and how thick it is.
        private float low;
        private float deep;

        private float size;
        private float length;
        private float width;
        private float thickness;
        private float crooked;
        // Where the last blow fell, -1 to 1, and how much of its dent is left.
        private float struck;
        private float dent;

        private float heat;
        private float beat;
        private double time;
    }

    @Override
    public void render(
            Workpiece piece,
            float yaw,
            float partial,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        ItemStack stack = piece.result();
        if (stack.isEmpty()) {
            return;
        }
        ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        BakedModel model = items.getModel(stack, piece.level(), null, piece.getId());
        List<BakedQuad> quads = quads(model);
        if (quads.isEmpty()) {
            return;
        }
        Shape shape = shape(piece, partial, quads);
        poseStack.pushPose();
        // The picture's length lies along the anvil, its face up.
        poseStack.mulPose(Axis.YP.rotationDegrees(-90 - piece.getYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(-90));
        VertexConsumer out =
                buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        var colors = ((ItemRendererAccessor) items).slop_metals$colors();
        for (BakedQuad quad : quads) {
            int tint = quad.isTinted() ? colors.getColor(stack, quad.getTintIndex()) : -1;
            draw(quad, tint, shape, poseStack.last(), out, light);
        }
        poseStack.popPose();
        super.render(piece, yaw, partial, poseStack, buffers, light);
    }

    private static List<BakedQuad> quads(BakedModel model) {
        List<BakedQuad> quads = new ArrayList<>();
        RandomSource random = RandomSource.create(42);
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(null, side, random));
        }
        quads.addAll(model.getQuads(null, null, random));
        return quads;
    }

    private static Shape shape(Workpiece piece, float partial, List<BakedQuad> quads) {
        Shape shape = new Shape();
        float[] ends = {9, -9, 9, -9, 9, -9};
        for (BakedQuad quad : quads) {
            for (int i = 0; i < 4; i++) {
                float x = number(quad, i, 0);
                float y = number(quad, i, 1);
                ends[0] = Math.min(ends[0], (x + y) / ROOT);
                ends[1] = Math.max(ends[1], (x + y) / ROOT);
                ends[2] = Math.min(ends[2], (y - x) / ROOT);
                ends[3] = Math.max(ends[3], (y - x) / ROOT);
                ends[4] = Math.min(ends[4], number(quad, i, 2));
                ends[5] = Math.max(ends[5], number(quad, i, 2));
            }
        }
        shape.half = Math.max(0.01F, (ends[1] - ends[0]) / 2);
        shape.along = (ends[0] + ends[1]) / 2;
        shape.across = (ends[2] + ends[3]) / 2;
        shape.low = ends[4];
        shape.deep = Math.max(0.01F, ends[5] - ends[4]);
        shape.size = Math.min(USUAL, LONGEST / (2 * shape.half));

        // A blow goes through the metal at once and swings out a little.
        double since = piece.sinceBlow(partial);
        float through = (float) Math.min(1, since / SPREADS);
        float eased = 1 - (1 - through) * (1 - through) * (1 - through);
        int shown = piece.shown();
        float before = piece.landedWell() ? Math.max(0, shown - 1) : shown;
        float done = Mth.lerp(eased, before, shown) / piece.blows();
        shape.length = Mth.lerp(done, SHORT, 1);
        shape.width = Mth.lerp(done, WIDE, 1);
        shape.thickness = Mth.lerp(done, HIGH / (shape.deep * shape.size), 1);
        shape.crooked = CROOKED * (1 - done) * (shown % 2 == 0 ? 1 : -0.7F);
        shape.struck = 0.5F * Mth.sin(shown * 2.4F);
        shape.dent =
                (float) (Math.exp(-since / 3) * Math.cos(since * 1.7))
                        * (piece.landedWell() ? 0.045F : 0.014F);

        double finished = piece.sinceFinished(partial);
        shape.time = piece.tickCount + partial;
        if (finished >= 0) {
            shape.heat = (float) Math.max(0, 0.85 - finished / (Workpiece.COOLS - 2.0));
            shape.beat = -1;
        } else {
            double waits = piece.sinceLanding(partial);
            // It loses heat while nobody strikes, but never goes out.
            shape.heat = (float) (0.62 + 0.12 * Math.exp(-waits / 40));
            shape.heat += (float) (0.2 * Math.pow(Rhythm.near(waits), 3));
            double part = waits / Rhythm.BEAT;
            shape.beat = (float) (1 - (part - Math.floor(part)));
        }
        return shape;
    }

    private static float number(BakedQuad quad, int corner, int which) {
        return Float.intBitsToFloat(quad.getVertices()[corner * INTS + which]);
    }

    private static void draw(
            BakedQuad quad,
            int tint,
            Shape shape,
            PoseStack.Pose pose,
            VertexConsumer out,
            int light) {
        var side = quad.getDirection().getNormal();
        Vector3f normal =
                new Vector3f(
                        (side.getX() + side.getY()) / ROOT,
                        (side.getY() - side.getX()) / ROOT,
                        side.getZ());
        for (int i = 0; i < 4; i++) {
            float x = number(quad, i, 0);
            float y = number(quad, i, 1);
            float along = ((x + y) / ROOT - shape.along) / shape.half;
            float across = (y - x) / ROOT - shape.across;
            float deep = number(quad, i, 2) - shape.low;

            float u = along * shape.half * shape.size * shape.length;
            float v = across * shape.size * shape.width;
            v += shape.crooked * (along * along - 0.4F) * shape.half;
            // It lies on the anvil, and where the hammer fell it gives and the ends spring up.
            float w = deep * shape.size * shape.thickness;
            float from = along - shape.struck;
            w += shape.dent * (from * from - 0.25F * (float) Math.exp(-from * from * 12));
            w = Math.max(w, 0.002F + 0.02F * deep);

            float heat = heat(shape, along, across);
            int color = quad.getVertices()[i * INTS + 3];
            float[] cold = {
                (color & 255) / 255F * (tint >> 16 & 255) / 255F,
                (color >> 8 & 255) / 255F * (tint >> 8 & 255) / 255F,
                (color >> 16 & 255) / 255F * (tint & 255) / 255F
            };
            float shade = 0.72F + 0.4F * (cold[0] + cold[1] + cold[2]) / 3;
            float glows = Mth.clamp((heat - 0.05F) / 0.4F, 0, 1);
            float step = Mth.clamp(heat, 0, 0.999F) * (GLOW.length - 1);
            float[] low = GLOW[(int) step];
            float[] high = GLOW[(int) step + 1];
            float[] all = new float[3];
            for (int n = 0; n < 3; n++) {
                float hot = Mth.lerp(step - (int) step, low[n], high[n]) * shade;
                all[n] = Mth.clamp(Mth.lerp(glows, cold[n], hot), 0, 1);
            }
            int block = Math.max(LightTexture.block(light), Math.round(15 * glows));
            out.addVertex(pose, u, v, w)
                    .setColor(all[0], all[1], all[2], 1)
                    .setUv(number(quad, i, 4), number(quad, i, 5))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.pack(block, LightTexture.sky(light)))
                    .setNormal(pose, normal.x, normal.y, normal.z);
        }
    }

    /** Never still: it wanders in the metal, and its edge cools first. */
    private static float heat(Shape shape, float along, float across) {
        float heat = shape.heat;
        heat += 0.05F * Mth.sin((float) (along * 9 + shape.time * 0.31));
        heat += 0.04F * Mth.sin((float) (along * 17 - across * 23 - shape.time * 0.47));
        heat -= 0.1F * along * along;
        if (shape.beat >= 0) {
            float off = Math.abs(along) - shape.beat;
            heat += 0.22F * (float) Math.exp(-off * off * 30);
        }
        return heat;
    }
}
