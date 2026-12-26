package io.github.virtuouz.slop.magic.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.magic.impl.trace.Course;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Draws lines on the screen at any angle and width, with soft edges, whatever the GUI scale. The
 * game itself only fills whole squares there.
 */
final class Strokes {
    private static final int CIRCLE = 40;

    private final GuiGraphics graphics;
    private final Matrix4f matrix;
    private final VertexConsumer buffer;
    // One pixel of the window.
    private final float pixel;

    Strokes(GuiGraphics graphics) {
        this.graphics = graphics;
        matrix = graphics.pose().last().pose();
        buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        pixel = (float) (1 / Minecraft.getInstance().getWindow().getGuiScale());
    }

    /** Has to be called when all is drawn. */
    void finish() {
        graphics.flush();
    }

    /** Where a drawing in the sigil's own measure is on the screen. */
    record Place(float x, float y, float scale) {
        float x(double inside) {
            return x + (float) inside * scale;
        }

        float y(double inside) {
            return y + (float) inside * scale;
        }
    }

    static int faded(int color, double alpha) {
        int whole = color >>> 24;
        return (int) Math.round(whole * Math.clamp(alpha, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    static int mixed(int from, int to, double share) {
        double part = Math.clamp(share, 0, 1);
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            mixed |= (int) Math.round(a + (b - a) * part) << shift;
        }
        return mixed;
    }

    /** The part of a line up to this share of it. */
    void line(Course line, Place place, double width, double share, IntUnaryOperator color) {
        int count = Math.min(line.size(), (int) Math.ceil(line.size() * share));
        float[] x = new float[count];
        float[] y = new float[count];
        for (int i = 0; i < count; i++) {
            x[i] = place.x(line.x(i));
            y[i] = place.y(line.y(i));
        }
        line(x, y, count, (float) width * place.scale(), color);
    }

    /**
     * A line through these points.
     *
     * @param color the color at each point
     */
    void line(float[] x, float[] y, int count, float width, IntUnaryOperator color) {
        if (count < 2) {
            return;
        }
        // Thinner than a pixel it would flicker.
        float half = Math.max(width, pixel) / 2;
        float outer = half + pixel;
        float[] sideX = new float[count];
        float[] sideY = new float[count];
        for (int i = 0; i < count; i++) {
            side(x, y, count, i, sideX, sideY);
        }
        for (int i = 1; i < count; i++) {
            int from = color.applyAsInt(i - 1);
            int to = color.applyAsInt(i);
            band(x, y, sideX, sideY, i, -outer, -half, from & 0xFFFFFF, from, to & 0xFFFFFF, to);
            band(x, y, sideX, sideY, i, -half, half, from, from, to, to);
            band(x, y, sideX, sideY, i, half, outer, from, from & 0xFFFFFF, to, to & 0xFFFFFF);
        }
    }

    /** The direction across the line at a point, longer at corners so that the width stays. */
    private static void side(float[] x, float[] y, int count, int i, float[] sideX, float[] sideY) {
        int before = Math.max(i - 1, 0);
        int after = Math.min(i + 1, count - 1);
        double inX = x[i] - x[before];
        double inY = y[i] - y[before];
        double outX = x[after] - x[i];
        double outY = y[after] - y[i];
        double in = Math.hypot(inX, inY);
        double out = Math.hypot(outX, outY);
        // At the ends, and where two points are one, the other side's direction.
        if (in < 1.0E-4) {
            inX = outX;
            inY = outY;
            in = out;
        }
        if (out < 1.0E-4) {
            outX = inX;
            outY = inY;
            out = in;
        }
        if (in < 1.0E-4) {
            return;
        }
        double acrossX = -(inY / in + outY / out);
        double acrossY = inX / in + outX / out;
        double length = Math.hypot(acrossX, acrossY);
        if (length < 0.1) {
            // Straight back.
            sideX[i] = (float) (-inY / in);
            sideY[i] = (float) (inX / in);
            return;
        }
        // Half the length is the cosine of half the turn.
        double corner = Math.min(2, 2 / length);
        sideX[i] = (float) (acrossX / length * corner);
        sideY[i] = (float) (acrossY / length * corner);
    }

    private void band(
            float[] x,
            float[] y,
            float[] sideX,
            float[] sideY,
            int i,
            float near,
            float far,
            int fromNear,
            int fromFar,
            int toNear,
            int toFar) {
        quad(
                x[i - 1] + sideX[i - 1] * near,
                y[i - 1] + sideY[i - 1] * near,
                fromNear,
                x[i - 1] + sideX[i - 1] * far,
                y[i - 1] + sideY[i - 1] * far,
                fromFar,
                x[i] + sideX[i] * far,
                y[i] + sideY[i] * far,
                toFar,
                x[i] + sideX[i] * near,
                y[i] + sideY[i] * near,
                toNear);
    }

    /** A filled circle. */
    void dot(float x, float y, float radius, int color) {
        float outer = radius + pixel;
        int clear = color & 0xFFFFFF;
        for (int i = 0; i < CIRCLE; i++) {
            double a = Math.PI * 2 * i / CIRCLE;
            double b = Math.PI * 2 * (i + 1) / CIRCLE;
            float ax = (float) Math.cos(a);
            float ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b);
            float by = (float) Math.sin(b);
            quad(
                    x,
                    y,
                    color,
                    x,
                    y,
                    color,
                    x + bx * radius,
                    y + by * radius,
                    color,
                    x + ax * radius,
                    y + ay * radius,
                    color);
            quad(
                    x + ax * radius,
                    y + ay * radius,
                    color,
                    x + bx * radius,
                    y + by * radius,
                    color,
                    x + bx * outer,
                    y + by * outer,
                    clear,
                    x + ax * outer,
                    y + ay * outer,
                    clear);
        }
    }

    /**
     * A circle, or the part of one that is left of a full turn, from the top clockwise.
     *
     * @param share from 0 to 1
     */
    void ring(float x, float y, float radius, float width, double share, int color) {
        int count = (int) Math.ceil(CIRCLE * Math.clamp(share, 0, 1)) + 1;
        float[] ringX = new float[count];
        float[] ringY = new float[count];
        for (int i = 0; i < count; i++) {
            double angle = -Math.PI / 2 + Math.PI * 2 * share * i / Math.max(1, count - 1);
            ringX[i] = x + (float) Math.cos(angle) * radius;
            ringY[i] = y + (float) Math.sin(angle) * radius;
        }
        line(ringX, ringY, count, width, i -> color);
    }

    private void quad(
            float ax,
            float ay,
            int a,
            float bx,
            float by,
            int b,
            float cx,
            float cy,
            int c,
            float dx,
            float dy,
            int d) {
        // The game leaves out what is seen from behind.
        if ((cx - ax) * (dy - by) - (cy - ay) * (dx - bx) < 0) {
            corner(ax, ay, a);
            corner(bx, by, b);
            corner(cx, cy, c);
            corner(dx, dy, d);
        } else {
            corner(dx, dy, d);
            corner(cx, cy, c);
            corner(bx, by, b);
            corner(ax, ay, a);
        }
    }

    private void corner(float x, float y, int color) {
        buffer.addVertex(matrix, x, y, 0).setColor(color);
    }
}
