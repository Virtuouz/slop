package io.github.virtuouz.slop.combat.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import net.minecraft.world.phys.Vec3;

/** Cross sections of the swept weapon. Fractions run from its outer tip back to its heel. */
public final class SweptEdge {
    private final VertexConsumer out;
    private final PoseStack.Pose pose;
    private final Vec3 eye;
    private final Style style;
    private final double strength;
    // Two vertices (xyz, alpha) per band from the preceding cross section.
    private final float[] pairs = new float[48];

    public SweptEdge(
            VertexConsumer out, PoseStack.Pose pose, Vec3 eye, Style style, double strength) {
        this.out = out;
        this.pose = pose;
        this.eye = eye;
        this.style = style;
        this.strength = strength;
    }

    public void section(
            Vec3 tip,
            Vec3 heel,
            double time,
            double age,
            double light,
            boolean reverse,
            boolean contact) {
        Profile profile = style.profile();
        boolean crown = profile == Profile.CROWN;
        boolean split = profile == Profile.SPLIT;
        boolean edge = profile == Profile.EDGE;
        double tooth = .5 + .5 * Math.sin(11.7 * time) * Math.cos(4.8 * time);
        double fade = Math.clamp(1 - age, 0, 1);
        double alpha = strength * Math.sqrt(light * fade);
        double body = alpha * style.opacity();
        double width = style.width() * (.45 + .55 * light) * (.64 + .36 * fade);
        double end = width * (1 - (.12 + .5 * age) * tooth);
        if (edge) end = width * 1.14;
        if (crown && contact) end = Math.min(1, end * 1.46);
        double rim = width * (edge ? .72 : crown ? .19 : split ? .15 : .12);
        int core = crown ? 0x100b16 : split ? 0x161323 : edge ? 0xb2ebf2 : 0x406891;
        int hot = crown ? 0xff591e : split ? 0xd5bbff : 0xd3f8ff;
        band(
                0,
                tip,
                heel,
                reverse,
                rim,
                end,
                0,
                core,
                body * 2,
                body * (crown || split ? 1.6 : .85));
        band(8, tip, heel, reverse, 0, rim, 0, hot, alpha, alpha * .79);
        if (edge) return;
        band(
                16,
                tip,
                heel,
                reverse,
                0,
                rim * .37,
                0,
                crown ? 0xffe697 : 0xffffff,
                alpha,
                alpha * .92);
        double fringe = Math.min(.97, end + width * (.08 + .18 * tooth));
        double drop = split ? -.56 * age * age : crown ? .21 * age * age : 0;
        band(
                24,
                tip,
                heel,
                reverse,
                fringe,
                Math.min(1, fringe + width * .24 * tooth),
                drop,
                crown ? 0xff8431 : split ? 0xb39dda : 0xa9e1ff,
                alpha * Math.max(0, 2 * tooth - .4),
                alpha * tooth * .6);
        if (crown) {
            // A single bright cross section at the contact leaves a fading blade print.
            band(
                    32,
                    tip,
                    heel,
                    reverse,
                    0,
                    1,
                    0,
                    0xffb365,
                    contact ? alpha : 0,
                    contact ? alpha * .58 : 0);
            double ember = Math.max(0, (tooth - .55) * 2.3);
            band(
                    40,
                    tip,
                    heel,
                    reverse,
                    .24,
                    .24 + ember * .075,
                    age * .38,
                    0xffb34e,
                    alpha * ember,
                    alpha * ember);
        }
    }

    private void band(
            int index,
            Vec3 tip,
            Vec3 heel,
            boolean reverse,
            double a,
            double b,
            double drop,
            int rgb,
            double outer,
            double inner) {
        if (reverse) {
            emit(index, rgb);
            emit(index + 4, rgb);
        }
        point(index, reverse, tip, heel, reverse ? b : a, drop, rgb, reverse ? inner : outer);
        point(index + 4, reverse, tip, heel, reverse ? a : b, drop, rgb, reverse ? outer : inner);
    }

    private void point(
            int i, boolean reverse, Vec3 a, Vec3 b, double t, double drop, int rgb, double alpha) {
        pairs[i] = (float) (a.x + (b.x - a.x) * t - eye.x);
        pairs[i + 1] = (float) (a.y + (b.y - a.y) * t + drop - eye.y);
        pairs[i + 2] = (float) (a.z + (b.z - a.z) * t - eye.z);
        pairs[i + 3] = (float) Math.clamp(alpha, 0, 1);
        if (reverse) emit(i, rgb);
    }

    private void emit(int i, int rgb) {
        out.addVertex(pose, pairs[i], pairs[i + 1], pairs[i + 2])
                .setColor(rgb >> 16, rgb >> 8 & 255, rgb & 255, (int) (255 * pairs[i + 3]));
    }
}
