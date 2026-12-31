package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S013–014. Absolute picture numbers, model pixels from the departure mark, Y down, Z back. */
final class VerticalWheel {
    static final int RELEASE = 442, CATCH = 475;
    static final float PIXEL = .9375f / 16;

    record Player(Limb chest, Limb head, Limb right, Limb left, Limb front, Limb rear) {}

    record Frame(Player lead, Player knight, Limb hook, Limb cyan, Limb twin, Limb warm) {}

    private final float f;

    VerticalWheel(float frame) {
        f = frame;
    }

    private float ramp(float start, float end) {
        float u = Math.clamp((f - start) / (end - start), 0f, 1f);
        return u * u * (3 - 2 * u);
    }

    private float pulse(float a, float b, float c, float d) {
        return ramp(a, b) - ramp(c, d);
    }

    // Unwrapped angles. The long hook is directed, including through the edge-on pass.
    private float line(float... keys) {
        for (int i = 2; i < keys.length; i += 2) {
            if (f <= keys[i]) {
                float u = Math.max(0, (f - keys[i - 2]) / (keys[i] - keys[i - 2]));
                return keys[i - 1] + u * (keys[i + 1] - keys[i - 1]);
            }
        }
        return keys[keys.length - 1];
    }

    private static Quaternionf turn(float yaw, float pitch, float roll) {
        return new Quaternionf()
                .rotationYXZ(
                        (float) Math.toRadians(yaw),
                        (float) Math.toRadians(pitch),
                        (float) Math.toRadians(roll));
    }

    private static Limb mount(Vector3f at, Quaternionf turn) {
        return new Limb(at, turn, Bend.NONE);
    }

    private static Limb torso(Vector3f hips, Quaternionf q) {
        return mount(q.transform(new Vector3f(0, -12, 0)).add(hips), q);
    }

    private static Limb reach(Limb chest, int side, Vector3f to) {
        return Limb.reach(
                chest.point(new Vector3f(5 * side, 2, 0)),
                to,
                Skeleton.ARM,
                4,
                true,
                chest.turn().transform(new Vector3f(side, .8f, 1)),
                side);
    }

    private static Limb stride(Vector3f hip, float yaw, float pitch, float roll, float knee) {
        return new Limb(hip, turn(yaw, pitch, roll), new Bend((float) Math.toRadians(knee), 6, 0));
    }

    private Player caster() {
        float lift = pulse(425, 437, 438, 443);
        float curl = pulse(438, 444, 470, 479);
        float sweep = pulse(475, 480, 481, 487);
        float high = pulse(480, 484, 485, 490);
        float aim = ramp(445, 456);
        var hip =
                new Vector3f(
                        2 + lift * 3 - aim * 3,
                        -37 - 18 * lift + 5 * curl + 3 * sweep - 3 * high,
                        102 + 5 * lift - 4 * curl);
        float yaw = -72 * lift + 37 * aim - 30 * sweep;
        var chest =
                torso(
                        hip,
                        turn(
                                yaw,
                                -58 * lift + 39 * curl + 22 * sweep - 13 * high,
                                -8 - 15 * lift + 12 * curl + 22 * high));
        var head =
                mount(
                        chest.at(),
                        turn(8 + 27 * aim - 42 * lift, 12 - 28 * lift, -12 * lift + 9 * sweep));
        float open = pulse(RELEASE, 446, 469, CATCH);
        var grip =
                chest.point(
                        new Vector3f(
                                -5 + 3 * lift - 2 * sweep,
                                10
                                        - 8 * lift
                                        - 6 * curl
                                        + 5 * open
                                        - 11 * high
                                        - 6 * pulse(469, 475, 475, 480),
                                -4 - 3 * lift - 4 * curl + 5 * open - 3 * sweep));
        var right = reach(chest, -1, grip);
        var support = chest.point(new Vector3f(7 + 2 * open, 9 - 6 * curl, -3 - 2 * curl));
        support.lerp(
                Skeleton.fist(right, -1).add(shaft().transform(new Vector3f(0, -7, 0))),
                pulse(423, 429, 435, 441));
        var left = reach(chest, 1, support);
        var pelvis = turn(yaw, 0, 0);
        var front =
                stride(
                        pelvis.transform(new Vector3f(-2, 0, 0)).add(hip),
                        yaw,
                        -28 - 66 * lift - 81 * curl - 20 * high,
                        14,
                        42 + 53 * lift + 73 * curl);
        var rear =
                stride(
                        pelvis.transform(new Vector3f(2, 0, 0)).add(hip),
                        yaw,
                        6 - 28 * lift - 84 * curl,
                        -17 - 48 * lift,
                        14 + 81 * curl);
        return new Player(chest, head, right, left, front, rear);
    }

    private Quaternionf shaft() {
        float spin =
                line(
                        419, 127, 426, 121, 434, 140, 438, 115, 442, 10, 445, 174, 446, 215, 465,
                        1690, 467, 1820, 471, 2110, 473, 2200, 475, 2220, 477, 2240, 480, 2310, 482,
                        2380, 485, 2490, 488, 2540, 491, 2620, 495, 2652);
        float plane =
                line(
                        420, 69, 431, 78, 437, 54, 442, 0, 468, 0, 475, 75, 480, 96, 487, 113, 495,
                        83);
        // Keep the flat in the wheel plane. Local Z is the axle.
        return turn(plane, spin, 180).rotateY((float) (Math.PI / 2));
    }

    private Limb wheel(Player knight) {
        var hand = Skeleton.fist(knight.right, -1);
        float free = pulse(RELEASE, 445, 470, CATCH);
        var hub =
                new Vector3f(
                        -8,
                        -33 + 2 * ramp(446, 455) - 7 * ramp(464, 473),
                        line(
                                442, 81, 444, 39, 446, -12, 449, -13, 454, -14, 462, -14, 465, -6,
                                469, 8, 473, 77, 475, 96));
        return mount(hand.lerp(hub, free), shaft());
    }

    private Player runner() {
        float shift = ramp(443, 449);
        float low = pulse(443, 447, 451, 460);
        float slide = pulse(443, 449, 451, 457);
        float face = ramp(448, 467);
        float spring = ramp(493, 496);
        float yaw = 180 + 42 * face + 79 * slide;
        var hip =
                new Vector3f(
                        -72 * shift - 5 * pulse(444, 447, 449, 453) + 3 * spring,
                        -11.9f + 4.9f * low + 1.5f * spring,
                        21 * shift + 4 * spring);
        var chest = torso(hip, turn(yaw, -14 * slide + 20 * spring, 4 + 6 * low));
        var head = mount(chest.at(), turn(180 + 48 * face + 62 * slide, -7 + 12 * slide, 3 * low));
        var right =
                reach(
                        chest,
                        -1,
                        chest.point(new Vector3f(-6, 10 - 5 * low, 3 + 3 * low - 8 * spring)));
        var left =
                reach(
                        chest,
                        1,
                        chest.point(new Vector3f(6 + 4 * slide, 10 - 3 * slide, 1 - 7 * slide)));
        var pelvis = turn(yaw, 0, 0);
        var front =
                stride(
                        pelvis.transform(new Vector3f(-2, 0, 0)).add(hip),
                        yaw,
                        -15 - 75 * low - 30 * spring,
                        7,
                        17 + 76 * low);
        var rear =
                stride(
                        pelvis.transform(new Vector3f(2, 0, 0)).add(hip),
                        yaw,
                        6 - 98 * low,
                        -9 - 22 * low,
                        9 + 47 * low);
        return new Player(chest, head, right, left, front, rear);
    }

    Frame sample() {
        Player p = runner(), s = caster();
        float low = pulse(443, 448, 452, 465);
        float face = ramp(449, 468);
        float spring = ramp(493, 496);
        var cyan =
                mount(
                        Skeleton.fist(p.left, 1),
                        turn(-26 + 7 * face + 83 * low, -62 - 47 * low - 31 * spring, 0));
        var twin =
                mount(
                        Skeleton.fist(p.right, -1),
                        turn(-10 + 24 * face + 64 * low, -61 - 60 * low - 32 * spring, 0));
        var warm =
                mount(
                        p.chest.point(new Vector3f(-1, 6, 4)),
                        turn(-32 + 12 * face + 59 * low, -66 - 18 * low, 0));
        return new Frame(p, s, wheel(s), cyan, twin, warm);
    }
}
