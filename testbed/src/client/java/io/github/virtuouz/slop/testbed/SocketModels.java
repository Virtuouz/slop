package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.testbed.SocketKit.Part;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Player pixels about the grip. Edges run up (-Y), shield faces forward (-Z). */
public final class SocketModels {
    private static final RenderType FINISH =
            RenderType.entityCutoutNoCull(
                    ResourceLocation.fromNamespaceAndPath("slop_testbed", "textures/fitting.png"));
    private static final int IRON = 0x343040, EBONY = 0x1b1924, BRASS = 0xe5a141, BONE = 0xfff0d5;
    private static final EnumMap<Part, SocketModels> MODELS = new EnumMap<>(Part.class);
    static final SocketModels PORT = mark(0xff80ff44);
    static final SocketModels STARBOARD = mark(0xffff42bc);

    private record Block(ModelPart.Cube cube, int color) {}

    private final List<Block> blocks = new ArrayList<>();

    private SocketModels() {}

    private void box(int color, double x, double y, double z, double w, double h, double d) {
        blocks.add(
                new Block(
                        new ModelPart.Cube(
                                0,
                                0,
                                (float) (x - w / 2),
                                (float) (y - h / 2),
                                (float) (z - d / 2),
                                (float) w,
                                (float) h,
                                (float) d,
                                0,
                                0,
                                0,
                                false,
                                64,
                                64,
                                EnumSet.allOf(Direction.class)),
                        color));
    }

    /** May also be drawn at a world socket for a planted arrow. */
    public static void draw(Part part, PoseStack pose, MultiBufferSource buffers, int light) {
        MODELS.computeIfAbsent(part, SocketModels::make).render(pose, buffers, light);
    }

    void render(PoseStack pose, MultiBufferSource buffers, int light) {
        var ink = buffers.getBuffer(FINISH);
        for (var b : blocks)
            b.cube.compile(
                    pose.last(),
                    ink,
                    b.color < 0 ? LightTexture.FULL_BRIGHT : light,
                    OverlayTexture.NO_OVERLAY,
                    0xff000000 | b.color);
    }

    private static SocketModels mark(int tint) {
        var model = new SocketModels();
        model.box(tint, 0, 0, 0, 8, .55, .55);
        model.box(tint, 0, 0, 0, .55, 8, .55);
        model.box(tint, 0, 0, 0, .55, .55, 11);
        return model;
    }

    private static SocketModels make(Part part) {
        var model = new SocketModels();
        switch (part) {
            case OBLONG, RIM -> model.shield(part == Part.OBLONG);
            case CYAN -> model.sword(15, 3, 0x169aa4, 0xff92fbff, 0);
            case AMBER -> model.sword(15, 3, 0xdd601c, 0xffffce49, 0);
            case ARC_HIGH, ARC_LOW ->
                    model.sword(27, 1.7, 0x3154bc, 0xff8effff, part == Part.ARC_HIGH ? 1 : -1);
            case DARK -> model.sword(16, 2.5, IRON, 0xa3a1b5, 0);
            case DARK_SHORT -> model.sword(14, 2.5, IRON, 0x827b96, 0);
            case LONG -> model.sword(29, 2, EBONY, 0x505367, 0);
            case GOLD -> model.sword(17, 3, 0xac5b18, 0xffdf56, 0);
            case CASE -> model.quiver();
            case WARM -> {
                model.box(0x573c9d, 0, -7, 0, 1.3, 16, 1.3);
                model.box(0x9786ff, 0, -8, -.69, .5, 14, .15);
                model.box(BRASS, 0, -15, 0, 2, 2, 2);
                model.box(0xffffe799, 0, -17, 0, 1.8, 2, 1.8);
                model.box(0xffffffff, 0, -18.5, 0, 1, 1, 1);
            }
            case BRACER -> {
                model.box(0x9b4b20, 0, 0, 0, 5, 5, 5);
                for (int side : new int[] {-1, 1}) model.box(BRASS, 0, side * 2, 0, 5.5, 1, 5.5);
                model.box(0xffe178, 0, 0, -2.6, 2.5, 3, .5);
                model.box(0x713223, 0, 0, -3, 1, 1, .5);
            }
            case BOW -> {
                model.box(EBONY, 0, 0, 0, 1.4, 5, 1.4);
                for (int side : new int[] {-1, 1}) {
                    model.box(0x834128, 0, side * 5, 0, 1.5, 5, 1.5);
                    model.box(0xb86430, 0, side * 8, 1, 1.25, 2, 3);
                    model.box(BRASS, 0, side * 9, 3, 1, 1, 2);
                }
                model.box(BONE, 0, 0, 4, .18, 18, .18);
            }
            case ARROW -> {
                model.box(0xb78b62, 0, -5, 0, .4, 16, .4);
                model.box(IRON, 0, -13, 0, 1, 2, 1);
                for (int side : new int[] {-1, 1}) {
                    model.box(0xffffffff, side * .85, 3, 0, 1.5, 2, .3);
                    model.box(0xffffffff, 0, 3, side * .85, .3, 2, 1.5);
                }
            }
        }
        return model;
    }

    private void sword(int length, double width, int core, int edge, int curve) {
        box(0x522f37, 0, 0, 0, 1.3, 6, 1.3);
        box(IRON, 0, -2.7, 0, width + 4, 1.3, 1.5);
        box(edge, 0, 3, 0, 1.6, 1, 1.6);
        for (int i = 3; i < length; i++) {
            double x = curve * Math.max(0, i - 13) * Math.max(0, i - 13) / 65.;
            double w = width * Math.min(1, (length - i) / 3.);
            box(core, x, -i - .5, 0, w, 1, .75);
            box(edge, x + (w - .45) / 2, -i - .5, 0, .48, 1, .85);
            if (i % 4 == 0) box(edge, x - .3, -i - .5, 0, .45, .8, .8);
        }
    }

    private void shield(boolean black) {
        int rim = black ? BRASS : 0x665964;
        box(0x542d21, 0, 0, 0, 1, 9, 1);
        for (int side : new int[] {-1, 1}) box(IRON, 0, side * 4, -1.5, 1, 1, 3);
        box(rim, 0, 0, -3.5, 14, 23, 1.5);
        for (int i = -2; i <= 2; i++)
            box(black ? EBONY : (i % 2 == 0 ? 0x854727 : 0x633422), i * 2.4, 0, -4.3, 2.35, 21, .5);
        if (black) {
            box(BRASS, 0, 0, -4.6, 1.4, 15, .5);
            for (int side : new int[] {-1, 1}) {
                box(BRASS, side * 2, -1, -4.6, 2.7, 1.5, .5);
                box(BRASS, side * 3, -3, -4.6, 1, 3, .5);
            }
            box(0xffdb77, 0, -1, -5, 2.5, 2.5, .6);
        } else {
            for (int side : new int[] {-1, 1}) box(rim, 0, side * 7, -4.7, 13, 1, .5);
            box(IRON, 0, 0, -5, 4, 4, 1.5);
        }
    }

    private void quiver() {
        box(0x843820, 0, 0, 0, 4, 15, 3);
        box(0xb35730, -1, 0, 1.5, 1.6, 14, .5);
        for (int side : new int[] {-1, 1}) box(0x4f2822, 0, side * 7, 0, 4.5, 1.5, 3.5);
        for (int i = -1; i <= 1; i++) {
            box(0xb58352, i, -9, 0, .5, 4, .5);
            box(BONE, i, -10 + i * .5, 0, .8, 2.5, 1.5);
        }
    }
}
