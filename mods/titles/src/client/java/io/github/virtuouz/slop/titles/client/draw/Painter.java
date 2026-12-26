package io.github.virtuouz.slop.titles.client.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.titles.impl.data.CardLook;
import io.github.virtuouz.slop.titles.impl.data.Picture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Draws parts of pictures, tinted, cut off and see-through. Parts of the same picture go to the
 * graphics card together, so {@link #flush} has to come before anything else is drawn.
 */
final class Painter {
    static final int WHITE = 0xFFFFFFFF;
    private static final int FAR = 100_000;

    final GuiGraphics graphics;

    /** Goes for everything that follows. */
    float alpha = 1;

    private int left = -FAR;
    private int top = -FAR;
    private int right = FAR;

    @Nullable private BufferBuilder quads;
    @Nullable private ResourceLocation texture;

    Painter(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    /** Only what lies between these is drawn. */
    void clip(int left, int top, int right) {
        this.left = left;
        this.top = top;
        this.right = right;
    }

    void noClip() {
        clip(-FAR, -FAR, FAR);
    }

    void picture(Picture picture, int x, int y, double age, boolean still) {
        int height = picture.height();
        part(
                picture.texture(),
                x,
                y,
                picture.width(),
                height,
                0,
                picture.stage(age, still) * height,
                picture.width(),
                height * picture.stages(),
                WHITE,
                false);
    }

    /**
     * @param u where the part begins in its picture, and {@code v} the same downwards
     * @param wide how large the whole picture is
     * @param mirrored left and right change places
     */
    void part(
            ResourceLocation from,
            int x,
            int y,
            int width,
            int height,
            int u,
            int v,
            int wide,
            int high,
            int color,
            boolean mirrored) {
        int x0 = Math.max(x, left);
        int x1 = Math.min(x + width, right);
        int y0 = Math.max(y, top);
        int y1 = y + height;
        float opacity = (color >>> 24) / 255F * alpha;
        if (x0 >= x1 || y0 >= y1 || opacity <= 0.004F) {
            return;
        }
        float u0 = u + (mirrored ? width - (x0 - x) : x0 - x);
        float u1 = u + (mirrored ? width - (x1 - x) : x1 - x);
        float v0 = v + (y0 - y);
        float v1 = v + height;
        start(from);
        corner(x0, y0, u0 / wide, v0 / high, color, opacity);
        corner(x0, y1, u0 / wide, v1 / high, color, opacity);
        corner(x1, y1, u1 / wide, v1 / high, color, opacity);
        corner(x1, y0, u1 / wide, v0 / high, color, opacity);
    }

    /** A box of one color, or of two from top to bottom. */
    void box(int x, int y, int width, int height, int above, int below) {
        int x0 = Math.max(x, left);
        int x1 = Math.min(x + width, right);
        int y0 = Math.max(y, top);
        int y1 = y + height;
        if (x0 >= x1 || y0 >= y1) {
            return;
        }
        start(null);
        float upper = (above >>> 24) / 255F * alpha;
        float lower = (below >>> 24) / 255F * alpha;
        corner(x0, y0, 0, 0, above, upper);
        corner(x0, y1, 0, 0, below, lower);
        corner(x1, y1, 0, 0, below, lower);
        corner(x1, y0, 0, 0, above, upper);
    }

    private void start(@Nullable ResourceLocation from) {
        if (quads != null && java.util.Objects.equals(texture, from)) {
            return;
        }
        flush();
        texture = from;
        quads =
                Tesselator.getInstance()
                        .begin(
                                VertexFormat.Mode.QUADS,
                                from == null
                                        ? DefaultVertexFormat.POSITION_COLOR
                                        : DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private void corner(int x, int y, float u, float v, int color, float opacity) {
        Matrix4f pose = graphics.pose().last().pose();
        var at = quads.addVertex(pose, x, y, 0);
        if (texture != null) {
            at.setUv(u, v);
        }
        at.setColor(
                (color >> 16 & 0xFF) / 255F,
                (color >> 8 & 0xFF) / 255F,
                (color & 0xFF) / 255F,
                opacity);
    }

    void flush() {
        if (quads == null) {
            return;
        }
        // What the game has collected so far belongs below this.
        graphics.flush();
        if (texture == null) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        } else {
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferUploader.drawWithShader(quads.buildOrThrow());
        RenderSystem.disableBlend();
        quads = null;
        texture = null;
    }

    /** The frame around a box that begins at (x, y). */
    void frame(
            CardLook.Frame frame, int x, int y, int width, int height, double age, boolean still) {
        Picture sheet = frame.picture();
        int l = frame.slice().get(0);
        int t = frame.slice().get(1);
        int r = frame.slice().get(2);
        int b = frame.slice().get(3);
        int x0 = x - frame.reach().get(0);
        int y0 = y - frame.reach().get(1);
        int x1 = x + width + frame.reach().get(2);
        int y1 = y + height + frame.reach().get(3);
        int v = sheet.stage(age, still) * sheet.height();
        int across = Math.max(1, sheet.width() - l - r);
        int down = Math.max(1, sheet.height() - t - b);
        // The edges first, so that the corners lie over their ends.
        int middle = (x0 + l + x1 - r) / 2;
        for (int at = x0 + l; at < middle; at += across) {
            int size = Math.min(across, middle - at);
            piece(sheet, at, y0, size, t, l, v, false);
            piece(sheet, at, y1 - b, size, b, l, v + sheet.height() - b, false);
        }
        for (int at = x1 - r; at > middle; at -= across) {
            int size = Math.min(across, at - middle);
            piece(sheet, at - size, y0, size, t, l, v, true);
            piece(sheet, at - size, y1 - b, size, b, l, v + sheet.height() - b, true);
        }
        for (int at = y0 + t; at < y1 - b; at += down) {
            int size = Math.min(down, y1 - b - at);
            piece(sheet, x0, at, l, size, 0, v + t, false);
            piece(sheet, x1 - r, at, r, size, sheet.width() - r, v + t, false);
        }
        piece(sheet, x0, y0, l, t, 0, v, false);
        piece(sheet, x1 - r, y0, r, t, sheet.width() - r, v, false);
        piece(sheet, x0, y1 - b, l, b, 0, v + sheet.height() - b, false);
        piece(sheet, x1 - r, y1 - b, r, b, sheet.width() - r, v + sheet.height() - b, false);
    }

    private void piece(
            Picture sheet, int x, int y, int width, int height, int u, int v, boolean mirrored) {
        part(
                sheet.texture(),
                x,
                y,
                width,
                height,
                u,
                v,
                sheet.width(),
                sheet.height() * sheet.stages(),
                WHITE,
                mirrored);
    }
}
