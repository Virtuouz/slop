package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.Locale;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A stationary block grid, a striped staff and a hollow target at the chosen reach. */
final class ReviewStage {
    static final int[] ANGLES = {0, 1, 4, 2, 5, 6};
    private static final String[] NAMES = {"SIDE", "REAR 3/4", "FRONT", "EYE", "LEGS", "ORTHO"};
    private static final float BLOCK = (float) (1 / Support.PIXEL);
    private static final float GAP = Float.parseFloat(System.getenv("SKETCH_REVIEW"));

    private static final float X =
            Float.parseFloat(System.getenv().getOrDefault("SKETCH_TARGET_X", "0"));
    private static final float SCALE = 3.8f;
    private static final int CENTRE = 202;

    private ReviewStage() {}

    static Vector3f project(Vector3f p, int view, int width) {
        boolean legs = view == 5;
        p.rotateY(
                switch (view) {
                    case 4 -> (float) Math.PI;
                    case 1 -> -.75f;
                    default -> (float) Math.PI / 2;
                });
        if (view != 6) p.rotateX(view == 1 ? -.29f : -.12f);
        float scale = legs ? 13 : SCALE;
        return new Vector3f(width / 2f - scale * p.x, (legs ? 80 : CENTRE) + scale * p.y, p.z);
    }

    /** Approximate the run-in with the opener's carry and the game's stepping cycle. */
    static final class Approach {
        private final Gait gait = new Gait();
        private final boolean sprint;
        private final int frames;
        private final double speed;

        Approach(String node) {
            sprint = node.endsWith("_sprint");
            frames = sprint ? 24 : node.endsWith("_forward") ? 12 : 0;
            speed = sprint ? .28 : .21;
        }

        String name() {
            return sprint ? "sprint" : "walk";
        }

        int frames() {
            return frames;
        }

        float advance() {
            return (float) (speed * BLOCK / 4);
        }

        Stance step(Stance carry, int frame) {
            if (frame % 4 == 0) gait.tick(0, speed, 0, 0, true, false, sprint);
            var step = gait.at(frame % 4 / 4.0);
            return carry.moved(0, (float) ((step.drop() - step.bounce()) * step.moving()), 0)
                    .feet(
                            foot(carry.mainFoot(), step.rear(), step.moving()),
                            foot(carry.otherFoot(), step.front(), step.moving()));
        }

        private static Stance.Foot foot(Stance.Foot foot, Vector3d step, double weight) {
            var to = new Vector3f(foot.sole().x, 24 - (float) step.y, -(float) step.z);
            return foot.mix(new Stance.Foot(to, foot.knee()), (float) weight);
        }
    }

    static void draw(Preview.Camera c, int angle, Vector3f root) {
        boolean eye = angle == 2;
        float unit = eye ? 1 : BLOCK;
        var base = new Vector3f(root).mul(-1 / BLOCK).add(0, 24 / BLOCK, 0);
        if (eye) {
            base.x = -base.x;
            base.y = root.y / BLOCK - 1.62f;
        }
        int x = Math.round(-base.x);
        int z = Math.round(-base.z);
        for (int i = x - 7; i <= x + 7; i++) {
            for (int j = z - 8; j <= z + 7; j++) {
                var a = new Vector3f(base).add(i, 0, j).mul(unit);
                c.face(
                        a,
                        new Vector3f(a).add(unit, 0, 0),
                        new Vector3f(a).add(unit, 0, unit),
                        new Vector3f(a).add(0, 0, unit),
                        (i + j) % 2 == 0 ? 0x445871 : 0x35465d);
            }
        }
        var target = base.add(eye ? -X : X, 0, -GAP).mul(unit);
        // Two crossing outlines leave the weapon visible inside the dummy.
        for (int i = 0; i < 2; i++) {
            var across = new Vector3f(i, 0, 1 - i).mul(unit);
            var up = new Vector3f(0, eye ? unit : -unit, 0);
            for (float side : new float[] {-.28f, .25f})
                bar(c, target, across, up, side, 0, .03f, 1.5f, 0xd28a50);
            for (float y : new float[] {.9f, 1.47f})
                bar(c, target, across, up, -.28f, y, .56f, .03f, 0xd28a50);
            bar(c, target, across, up, -.16f, 1.52f, .32f, .32f, 0xd28a50);
            for (int j = 0; j < 5; j++)
                bar(
                        c,
                        target,
                        across,
                        up,
                        i == 0 ? -1 : 1,
                        j,
                        .08f,
                        1,
                        j % 2 == 0 ? 0xe4eef6 : 0x469aa8);
        }
    }

    private static void bar(
            Preview.Camera c,
            Vector3f origin,
            Vector3f across,
            Vector3f up,
            float x,
            float y,
            float width,
            float height,
            int color) {
        var a = new Vector3f(origin).fma(x, across).fma(y, up);
        var b = new Vector3f(a).fma(width, across);
        c.face(a, b, new Vector3f(b).fma(height, up), new Vector3f(a).fma(height, up), color);
    }

    static void caption(
            Graphics2D g, int view, String node, double tick, Vector3f root, int w, int h) {
        if (ANGLES[view] == 6) {
            int floor = Math.round(CENTRE + SCALE * (15 - root.y));
            g.setColor(new Color(0x35465d));
            g.fillRect(0, floor, w, h);
            g.setColor(new Color(0x82abbc));
            g.drawLine(0, floor, w, floor);
            int step = Math.round(BLOCK * SCALE);
            for (int i = Math.round(w / 2f + SCALE * root.z) % step; i < w; i += step)
                g.drawLine(i, floor, i, floor + 10);
        }
        g.setColor(new Color(0x101723));
        g.fillRect(0, 0, w, 32);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        g.setColor(new Color(0xb3ebe3));
        g.drawString(NAMES[view], 12, 22);
        g.setColor(Color.WHITE);
        String text =
                node.equals("walk") || node.equals("sprint")
                        ? node + "   /   carry"
                        : String.format(Locale.ROOT, "%s   /   %.2f t", node, tick);
        g.drawString(text, 120, 22);
    }
}
