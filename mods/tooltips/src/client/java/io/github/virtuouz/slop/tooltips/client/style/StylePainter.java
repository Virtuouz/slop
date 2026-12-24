package io.github.virtuouz.slop.tooltips.client.style;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.tooltips.impl.style.TooltipStyle;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Draws a style's box and ornaments around a tooltip. */
public final class StylePainter {
    // Where vanilla draws its background.
    private static final int Z = 400;

    private StylePainter() {}

    /**
     * @param x left edge of the content, as vanilla counts it
     * @param divider height of the name, for a line under it, or 0 for none
     */
    public static void paint(
            GuiGraphics graphics,
            TooltipStyle style,
            int x,
            int y,
            int width,
            int height,
            int divider,
            boolean animate) {
        int left = x - 3;
        int top = y - 3;
        int right = x + width + 3;
        int bottom = y + height + 3;
        int fill = style.background().get(0);
        int fillEnd = style.background().get(1);
        graphics.fill(left, top - 1, right, top, Z, fill);
        graphics.fill(left, bottom, right, bottom + 1, Z, fillEnd);
        graphics.fillGradient(left - 1, top, right + 1, bottom, Z, fill, fillEnd);

        int edge = style.border().get(0);
        int edgeEnd = style.border().get(1);
        graphics.fill(left, top, right, top + 1, Z, edge);
        graphics.fill(left, bottom - 1, right, bottom, Z, edgeEnd);
        graphics.fillGradient(left, top + 1, left + 1, bottom - 1, Z, edge, edgeEnd);
        graphics.fillGradient(right - 1, top + 1, right, bottom - 1, Z, edge, edgeEnd);

        if (divider > 0 && style.divider().isPresent()) {
            int color = style.divider().get();
            int line = y + divider;
            int middle = x + width / 2;
            graphics.fill(x, line, x + width, line + 1, Z, color);
            graphics.fill(middle - 2, line - 1, middle + 2, line + 2, Z, color);
            graphics.fill(middle - 1, line, middle + 1, line + 1, Z, style.accent());
        }

        // The box reaches one pixel beyond the border.
        int boxX = x - 4;
        int boxY = y - 4;
        int boxWidth = width + 8;
        int boxHeight = height + 8;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Z);
        RenderSystem.enableBlend();
        style.frame()
                .ifPresent(frame ->
                        frame(graphics, style, frame, boxX, boxY, boxWidth, boxHeight, animate));
        style.crest()
                .ifPresent(piece ->
                        piece(
                                graphics,
                                style,
                                piece,
                                boxX + (boxWidth - piece.width()) / 2,
                                boxY - piece.rise(),
                                animate));
        style.foot()
                .ifPresent(piece ->
                        piece(
                                graphics,
                                style,
                                piece,
                                boxX + (boxWidth - piece.width()) / 2,
                                boxY + boxHeight + piece.rise() - piece.height(),
                                animate));
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    private static int shown(TooltipStyle.Art art, boolean animate) {
        return animate ? (int) (Util.getMillis() / (art.frameTicks() * 50L) % art.frames()) : 0;
    }

    private static void frame(
            GuiGraphics graphics,
            TooltipStyle style,
            TooltipStyle.Frame frame,
            int x,
            int y,
            int width,
            int height,
            boolean animate) {
        TooltipStyle.Art art = frame.art();
        int cell = frame.cell();
        int v = shown(art, animate) * cell * 3;
        layers(
                graphics,
                style,
                art,
                texture -> {
                    int left = x - frame.overhang();
                    int top = y - frame.overhang();
                    int right = x + width + frame.overhang() - cell;
                    int bottom = y + height + frame.overhang() - cell;
                    int sheetWidth = cell * 3;
                    int sheetHeight = cell * 3 * art.frames();
                    // Edges repeat between the corners; the last piece is cut to fit.
                    for (int at = left + cell; at < right; at += cell) {
                        int size = Math.min(cell, right - at);
                        graphics.blit(
                                texture, at, top, cell, v, size, cell, sheetWidth, sheetHeight);
                        graphics.blit(
                                texture,
                                at,
                                bottom,
                                cell,
                                v + 2 * cell,
                                size,
                                cell,
                                sheetWidth,
                                sheetHeight);
                    }
                    for (int at = top + cell; at < bottom; at += cell) {
                        int size = Math.min(cell, bottom - at);
                        graphics.blit(
                                texture,
                                left,
                                at,
                                0,
                                v + cell,
                                cell,
                                size,
                                sheetWidth,
                                sheetHeight);
                        graphics.blit(
                                texture,
                                right,
                                at,
                                2 * cell,
                                v + cell,
                                cell,
                                size,
                                sheetWidth,
                                sheetHeight);
                    }
                    graphics.blit(texture, left, top, 0, v, cell, cell, sheetWidth, sheetHeight);
                    graphics.blit(
                            texture, right, top, 2 * cell, v, cell, cell, sheetWidth, sheetHeight);
                    graphics.blit(
                            texture,
                            left,
                            bottom,
                            0,
                            v + 2 * cell,
                            cell,
                            cell,
                            sheetWidth,
                            sheetHeight);
                    graphics.blit(
                            texture,
                            right,
                            bottom,
                            2 * cell,
                            v + 2 * cell,
                            cell,
                            cell,
                            sheetWidth,
                            sheetHeight);
                });
    }

    private static void piece(
            GuiGraphics graphics,
            TooltipStyle style,
            TooltipStyle.Piece piece,
            int x,
            int y,
            boolean animate) {
        TooltipStyle.Art art = piece.art();
        int v = shown(art, animate) * piece.height();
        layers(
                graphics,
                style,
                art,
                texture ->
                        graphics.blit(
                                texture,
                                x,
                                y,
                                0,
                                v,
                                piece.width(),
                                piece.height(),
                                piece.width(),
                                piece.height() * art.frames()));
    }

    private interface Draw {
        void with(ResourceLocation texture);
    }

    private static void layers(
            GuiGraphics graphics, TooltipStyle style, TooltipStyle.Art art, Draw draw) {
        draw.with(art.texture());
        art.accent()
                .ifPresent(texture -> {
                    int color = style.accent();
                    graphics.setColor(
                            (color >> 16 & 0xFF) / 255F,
                            (color >> 8 & 0xFF) / 255F,
                            (color & 0xFF) / 255F,
                            1);
                    draw.with(texture);
                    graphics.setColor(1, 1, 1, 1);
                });
    }
}
