package io.github.virtuouz.slop.events.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;

/** How the figures move: what each state adds to the pose of rest, by its age in ticks. */
final class FigurePoses {
    /** Turned by x, y, z in degrees, then moved by x, y, z in sixteenths of a block. */
    private final Map<String, float[]> bones = new HashMap<>();

    /**
     * @param age ticks in this state
     * @param time ticks the figure has been seen
     * @param stride how far it has walked, as the game counts it
     * @param pace how fast it walks, 0 to 1
     */
    record Moment(String look, String state, float age, float time, float stride, float pace) {}

    private void turn(String bone, double x, double y, double z) {
        var by = bones.computeIfAbsent(bone, name -> new float[6]);
        by[0] += (float) x;
        by[1] += (float) y;
        by[2] += (float) z;
    }

    private void move(String bone, double x, double y, double z) {
        var by = bones.computeIfAbsent(bone, name -> new float[6]);
        by[3] += (float) x;
        by[4] += (float) y;
        by[5] += (float) z;
    }

    static FigurePoses of(Moment now) {
        var poses = new FigurePoses();
        if (now.look.startsWith("lantern_bearer")) poses.bearer(now);
        else if (now.look.startsWith("buried_bell")) poses.bell(now);
        else if (now.look.equals("host")) poses.host(now);
        else poses.face(now);
        return poses;
    }

    /** From the one before to this one. */
    void apply(FigureModel model, FigurePoses before, float share) {
        float t = Mth.clamp(share, 0, 1);
        t = t * t * (3 - 2 * t);
        for (var from : before.bones.entrySet()) model.add(from.getKey(), times(from, 1 - t));
        for (var to : bones.entrySet()) model.add(to.getKey(), times(to, t));
    }

    private static float[] times(Map.Entry<String, float[]> bone, float by) {
        var result = bone.getValue().clone();
        for (int i = 0; i < 6; i++) result[i] *= by;
        return result;
    }

    private static double wave(double time, double length) {
        return Math.sin(time / length * 2 * Math.PI);
    }

    /** 0 before, 1 after, evenly in between. */
    private static double ramp(double at, double from, double to) {
        return Mth.clamp((at - from) / (to - from), 0, 1);
    }

    private static double soft(double at, double from, double to) {
        double t = ramp(at, from, to);
        return t * t * (3 - 2 * t);
    }

    // The swollen shoulder drags behind each step. Only the free hand reaches out.
    private void host(Moment now) {
        double step = Math.sin(now.stride * .65) * now.pace;
        double breath = wave(now.time, 51);
        double t = now.age;
        double lift = now.state.equals("reach") ? soft(t, 0, 7) - soft(t, 12, 24) : 0;
        double snap = now.state.equals("reach") ? soft(t, 7, 10) - soft(t, 11, 21) : 0;
        double fall = now.state.equals("dying") ? soft(t, 0, 17) : 0;
        turn("root", 0, 0, fall * 81);
        turn("leg_left", step * 38, 0, 0);
        turn("leg_right", -step * 38, 0, 0);
        turn(
                "body",
                breath * 2 + lift * 6 - snap * 20,
                step * 6 - lift * 12 + snap * 32,
                step * 4 - lift * 7);
        turn("head", -breath * 3 + snap * 12, 0, wave(now.time, 73) * 4);
        turn("arm_right", step * 14 - lift * 13, 0, 0);
        turn("arm_left", -step * 20 + lift * 30 + snap * 49, 0, -lift * 16 + snap * 20);
        move("belly", 0, wave(now.time - 3, 51) * .43, -.45 * breath);
        turn("hilt", wave(now.time - 5, 51) * 4, 0, step * 6);
    }

    private void bearer(Moment now) {
        boolean hooded = now.look.endsWith("b");
        double step = now.stride * 0.55;
        double pace = Math.min(1, now.pace * 1.6);
        double breath = wave(now.time, 74);
        // They hardly bob. Only the cloth and the lantern know that they walk.
        turn("body", breath * 0.8 - 2 * pace, 0, Math.sin(step) * 1.6 * pace);
        for (int side : new int[] {-1, 1}) {
            var name = side > 0 ? "right" : "left";
            double swing = Math.sin(step + (side > 0 ? 0 : Math.PI));
            turn("leg_" + name, swing * 21 * pace, 0, 0);
            turn("skirt_side_" + name, 0, 0, side * (2 + 1.8 * Math.sin(step * 2) * pace));
            if (hooded) turn("arm_" + name, -swing * 5 * pace, 0, side * breath);
        }
        turn("skirt_front", 4 * pace * (1 + Math.sin(step)), 0, 0);
        turn("skirt_back", -5 * pace * (1.4 - Math.sin(step)), 0, 0);
        turn(
                "lantern",
                6 * Math.sin(step - 0.8) * pace + 1.5 * breath,
                0,
                4 * Math.sin(step) * pace);
        if (hooded) move("flame", 0.18 * wave(now.time, 9), 0.22 * wave(now.time, 13), 0);
        switch (now.state) {
            case "arrive", "out" -> {
                double bow = now.state.equals("out") ? 1 : soft(now.age, 14, 40);
                turn("body", -22 * bow, 0, 0);
                turn("head", -14 * bow, 0, 0);
                turn("arm_right", 24 * bow, 0, 0);
                turn("lantern", -2 * bow, 0, 0);
            }
            case "dark" -> {
                // The arm sinks, and they stand quite straight.
                double down = soft(now.age, 0, 16);
                turn("arm_right", -52 * down, 0, 0);
                turn("lantern", 52 * down, 0, 0);
                turn("arm_left", -34 * down, 0, 0);
                turn("body", 6 * down, 0, 0);
            }
            default -> {}
        }
    }

    private void bell(Moment now) {
        double sway = wave(now.time, 58);
        double knock = 0;
        turn("body", sway * 1.5, 0, wave(now.time, 91) * 2);
        turn("head", sway * 3, 0, wave(now.time, 47) * 5);
        turn("arm_right", 0, 0, sway * 1.5);
        turn("arm_left", 0, 0, -sway * 1.5);
        double age = now.age;
        switch (now.state) {
            case "rise" -> {
                double up = 1 - Math.pow(1 - ramp(age, 0, 9), 3);
                move("body", 0, -40 * (1 - up), 0);
                move("mound", 0, -7 * (1 - ramp(age, 0, 5)), 0);
                double reach = 1 - soft(age, 8, 22);
                turn("arm_right", 118 * reach, 0, 10 * reach);
                turn("arm_left", 118 * reach, 0, -10 * reach);
                turn("fore_right", -30 * reach, 0, 0);
                turn("fore_left", -30 * reach, 0, 0);
                turn("body", 24 * reach, 0, 0);
                knock = 30 * reach;
            }
            case "slam" -> {
                double lift = soft(age, 0, 15) * (1 - ramp(age, 16, 18));
                double down = ramp(age, 16, 18) * (1 - soft(age, 40, 52));
                turn("body", 20 * lift - 30 * down, 0, 0);
                turn("neck", 12 * lift - 14 * down, 0, 0);
                for (int side : new int[] {-1, 1}) {
                    var name = side > 0 ? "right" : "left";
                    turn("arm_" + name, 128 * lift + 34 * down, 0, side * (-14 * lift - 18 * down));
                    turn("fore_" + name, 12 * lift - 34 * down, 0, side * 16 * down);
                }
                // It pulls at its hands, which are stuck in the ground.
                double pull = down * ramp(age, 22, 26);
                turn("body", pull * 5 * wave(age, 9), 0, pull * 5 * wave(age, 13));
                knock = 26 * lift + 40 * down * Math.exp(-(age - 18) / 12) * Math.cos(age - 18);
            }
            case "dive" -> {
                double gone = ramp(age, 4, 24);
                move("body", 0, -44 * gone * gone, 0);
                move("mound", 0, -5 * ramp(age, 18, 26), 0);
                turn("arm_right", 95 * soft(age, 0, 8), 0, 24 * wave(age, 7));
                turn("arm_left", 95 * soft(age, 0, 8), 0, 24 * wave(age, 7));
            }
            case "dying" -> {
                double fall = soft(age, 0, 13);
                turn("body", -52 * fall, 0, 14 * fall);
                turn("head", -34 * fall, 0, 20 * fall);
                turn("arm_right", 26 * fall, 0, 20 * fall);
                turn("arm_left", 40 * fall, 0, -26 * fall);
                move("body", 0, -10 * ramp(age, 12, 20), 0);
            }
            default -> {}
        }
        turn("clapper", knock + 9 * wave(now.time - 6, 58), 0, 7 * wave(now.time - 5, 47));
    }

    private void face(Moment now) {
        double step = now.stride * 0.6;
        double pace = Math.min(1, now.pace * 1.5);
        double age = now.age;
        turn("body", -7 * pace + wave(now.time, 64), 0, Math.sin(step) * 3 * pace);
        turn("head", 0, 0, 9 + 5 * wave(now.time, 83));
        for (int side : new int[] {-1, 1}) {
            var name = side > 0 ? "right" : "left";
            double swing = Math.sin(step + (side > 0 ? 0 : Math.PI));
            turn("leg_" + name, swing * 36 * pace, 0, 0);
            // The arms take no part in the walk.
            turn("arm_" + name, 4 * wave(now.time + side * 9, 70), 0, side * 2);
        }
        switch (now.state) {
            case "wind" -> {
                double back = soft(age, 0, 13);
                move("root", 0, 0, 2 * back);
                turn("body", -38 * back, 0, 2 * back * wave(age, 3));
                turn("head", 34 * back, 0, 0);
                turn("arm_right", -52 * back, 0, 26 * back);
                turn("arm_left", -52 * back, 0, -26 * back);
                move("body", 0, -3 * back, 0);
                turn("leg_right", 26 * back, 0, 0);
                turn("leg_left", -22 * back, 0, 0);
            }
            case "lunge" -> {
                // No lower, or it would dive below the view of whoever it leaps at.
                turn("body", -24, 0, 0);
                turn("head", 16, 0, 0);
                turn("arm_right", 120, 0, 10);
                turn("arm_left", 120, 0, -10);
                turn("leg_right", -34, 0, 0);
                turn("leg_left", 14, 0, 0);
            }
            case "recover" -> {
                double low = 1 - soft(age, 8, 24);
                turn("body", -24 * low, 0, 0);
                turn("head", 12 * low, 0, 0);
                turn("arm_right", 50 * low, 0, 8 * low);
                turn("arm_left", 36 * low, 0, -8 * low);
                move("body", 0, -3 * low, 0);
            }
            case "stagger" -> {
                double off = soft(age, 0, 5) * (1 - soft(age, 38, 50));
                turn("body", 30 * off, 0, 9 * off * wave(age, 18));
                turn("head", 26 * off, 0, 16 * off * wave(age, 14));
                turn("arm_right", -10 * off, 0, 58 * off);
                turn("arm_left", -10 * off, 0, -58 * off);
            }
            case "dying" -> {
                double fall = soft(age, 0, 14);
                move("root", 0, -13 * fall, 0);
                turn("leg_right", -76 * fall, 0, 0);
                turn("leg_left", -76 * fall, 0, 0);
                turn("body", -62 * soft(age, 7, 19), 0, 0);
                turn("head", -30 * soft(age, 10, 19), 0, 0);
            }
            default -> {}
        }
    }
}
