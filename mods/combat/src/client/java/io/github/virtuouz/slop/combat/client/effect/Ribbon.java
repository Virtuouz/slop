package io.github.virtuouz.slop.combat.client.effect;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.effect.Wake.Mark;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the light behind an edge piece by piece, for swings, moves and bosses alike.
 *
 * @param life how many ticks a place of it lasts
 * @param own whether places are seen from the own eye, instead of in the world
 * @param near with all its lines
 */
public record Ribbon(
        VertexConsumer out,
        Vec3 eye,
        double now,
        double life,
        float opacity,
        double width,
        boolean own,
        Profile profile,
        boolean near) {
    /** A piece of a swing, whose light comes and goes around the moment it hits. */
    public void swing(Cut a, Cut b, double hit) {
        Vec3 step = b.tip().subtract(a.tip());
        double speed = step.length() / (b.time() - a.time());
        float bright = opacity * (float) Math.clamp((speed - .055) * 3.6, 0, 1);
        if (bright < .01F || speed > 15) return;
        strip(a, bright * around(a, hit), age(a), b, bright * around(b, hit), age(b), step);
    }

    private static float around(Cut cut, double hit) {
        return (float) Math.clamp((3.1 - Math.abs(cut.time() - hit)) * 1.4, 0, 1);
    }

    private float age(Cut cut) {
        return (float) Math.clamp((now - cut.time()) / life, 0, 1);
    }

    /** A piece of a move. Where the edge goes point first, a sheet would have no width. */
    public void move(Mark a, double ageA, Mark b, double ageB) {
        float sheetA = (float) (opacity * a.lit() * (1 - a.stabs()));
        float sheetB = (float) (opacity * b.lit() * (1 - b.stabs()));
        Vec3 step = b.cut().tip().subtract(a.cut().tip());
        if (Math.max(sheetA, sheetB) >= .01F) {
            strip(a.cut(), sheetA, (float) ageA, b.cut(), sheetB, (float) ageB, step);
        }
        if (Math.max(a.stabs(), b.stabs()) > 0) {
            stab(a, (float) ageA, b, (float) ageB, step);
        }
    }

    /** Three uneven strands within the drum. Both boundaries stay on the measured edge. */
    void drum(Mark a, double ageA, Mark b, double ageB) {
        double dt = b.cut().time() - a.cut().time();
        if (dt <= 0) return;
        double speed = b.cut().tip().distanceTo(a.cut().tip()) / dt;
        double force = Math.clamp((speed - .17) / 1.55, 0, 1);
        for (int i = 0; i < (near ? 3 : 1); i++) {
            strand(a, ageA, force, i, false);
            strand(b, ageB, force, i, true);
        }
    }

    private void strand(Mark mark, double age, double force, int index, boolean reverse) {
        Cut cut = mark.cut();
        double tear =
                .5
                        + .5
                                * Math.sin(cut.time() * 8 + index * 13)
                                * Math.sin(cut.time() * 3.7 + index);
        double fade = Math.max(0, 1 - age * (1 + .29 * index + .35 * tear));
        double edge = index == 0 ? .02 : index == 1 ? .46 : .87;
        double span = (index == 0 ? .4 : .095) * (.3 + .7 * force) * fade * (.65 + .35 * tear);
        Vec3 a = cut.tip().lerp(cut.inside(), edge).subtract(eye);
        Vec3 b = cut.tip().lerp(cut.inside(), edge + span).subtract(eye);
        float alpha =
                (float)
                        (opacity
                                * mark.lit()
                                * fade
                                * (.52 + .96 * force)
                                * (own ? clearAim(a, b) : 1));
        vertex(out, reverse ? b : a, (float) age, reverse ? .54F : 0, alpha);
        vertex(out, reverse ? a : b, (float) age, reverse ? 0 : .54F, alpha);
    }

    private void strip(
            Cut a, float brightA, float ageA, Cut b, float brightB, float ageB, Vec3 step) {
        int stripes = !near ? 1 : profile == Profile.CROWN ? 3 : profile == Profile.SPLIT ? 2 : 1;
        for (int stripe = 0; stripe < stripes; stripe++) {
            pair(brightA, ageA, a, false, Vec3.ZERO, stripe);
            pair(brightB, ageB, b, true, Vec3.ZERO, stripe);
        }
        // Seen edge on, the sheet disappears. Keep a thread of its first row on the tip.
        if (!near || profile == Profile.THREAD) return;
        double radius = own ? .0016 + .0025 * width : .003 + .007 * width;
        Vec3 rim = step.cross(a.tip().subtract(eye)).normalize().scale(radius);
        pair(brightA, ageA, a, false, rim, 0);
        pair(brightB, ageB, b, true, rim, 0);
    }

    /**
     * A thin streak off the point that faces the eye. The rarer weapons have one or two finer lines
     * beside it, which open behind the point.
     */
    private void stab(Mark a, float ageA, Mark b, float ageB, Vec3 step) {
        Vec3 side = step.cross(a.cut().tip().subtract(eye));
        if (side.lengthSqr() < 1e-12) return;
        side = side.normalize();
        double radius = (own ? .3 : 1) * (.007 + .016 * width);
        streak(a, ageA, b, ageB, side, 0, radius, 1);
        if (!near) return;
        double apart = 3.4 * radius;
        if (profile == Profile.SPLIT || profile == Profile.CROWN) {
            streak(a, ageA, b, ageB, side, apart, radius * .4, .75F);
        }
        if (profile == Profile.CROWN) {
            streak(a, ageA, b, ageB, side, -apart, radius * .4, .6F);
        }
    }

    /**
     * @param aside how far beside the point's way the streak ends
     * @param lasts how much of the time it is seen
     */
    private void streak(
            Mark a,
            float ageA,
            Mark b,
            float ageB,
            Vec3 side,
            double aside,
            double radius,
            float lasts) {
        end(a, ageA / lasts, side, aside, radius, false);
        end(b, ageB / lasts, side, aside, radius, true);
    }

    private void end(
            Mark mark, float age, Vec3 side, double aside, double radius, boolean reverse) {
        age = Math.min(age, 1);
        Vec3 middle = mark.cut().tip().subtract(eye).add(side.scale(aside * age));
        // As sharp as the point where it leaves it, widest right behind, and thin at its end.
        Vec3 half = side.scale(radius * Math.min(1, .2 + 5 * age) * (1 - age));
        float alpha = (float) (opacity * mark.lit() * mark.stabs() * (1 - age * age));
        Vec3 left = middle.subtract(half);
        Vec3 right = middle.add(half);
        if (own) alpha *= clearAim(left, right);
        vertex(out, reverse ? right : left, age, reverse ? 0 : .06F, alpha);
        vertex(out, reverse ? left : right, age, reverse ? .06F : 0, alpha);
    }

    // Fade an entire cross-section as it approaches the sight line in eye space.
    private static float clearAim(Vec3 a, Vec3 b) {
        Vec3 line = b.subtract(a);
        double square = line.x * line.x + line.y * line.y;
        double t = square < 1e-9 ? 0 : Math.clamp(-(a.x * line.x + a.y * line.y) / square, 0, 1);
        Vec3 p = a.lerp(b, t);
        double radius = Math.hypot(p.x, p.y) / Math.max(.01, Math.abs(p.z));
        return (float) Math.clamp((radius - .018) / .052, 0, 1);
    }

    private void line(
            Vec3 tip, Vec3 full, double from, double to, float age, float alpha, boolean reverse) {
        vertex(out, tip.lerp(full, reverse ? from : to), age, 0, alpha);
        vertex(out, tip.lerp(full, reverse ? to : from), age, .05F, alpha);
    }

    private void pair(float bright, float age, Cut cut, boolean reverse, Vec3 rim, int stripe) {
        float alpha = bright * (1 - age * age);
        Vec3 tip = cut.tip().subtract(eye);
        boolean thread = rim != Vec3.ZERO;
        Vec3 inner =
                thread
                        ? tip.subtract(rim)
                        : tip.lerp(cut.inside().subtract(eye), width * (1 - age * age * .42));
        if (thread) tip = tip.add(rim);
        if (own) alpha *= clearAim(inner, tip);
        float v =
                thread || profile == Profile.THREAD
                        ? .06F
                        : profile == Profile.EDGE
                                ? .18F
                                : profile == Profile.BAND && width < .4 ? .54F : 1;
        if (near && !thread && (profile == Profile.SPLIT || profile == Profile.CROWN)) {
            Vec3 full = inner;
            inner = tip.lerp(full, profile == Profile.SPLIT ? .56 : .62);
            if (stripe == 1) {
                line(tip, full, .74, .85, age, age < .86F ? alpha : 0, reverse);
                return;
            }
            if (stripe == 2) {
                line(tip, full, .94, 1, age, age < .64F ? alpha : 0, reverse);
                return;
            }
        }
        vertex(out, reverse ? tip : inner, age, reverse ? 0 : v, alpha);
        vertex(out, reverse ? inner : tip, age, reverse ? v : 0, alpha);
    }

    private static void vertex(VertexConsumer out, Vec3 v, float u, float t, float alpha) {
        out.addVertex((float) v.x, (float) v.y, (float) v.z)
                .setColor(1F, 1F, 1F, alpha)
                .setUv(u, t)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }
}
