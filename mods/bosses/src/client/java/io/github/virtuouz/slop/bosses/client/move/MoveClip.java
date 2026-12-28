package io.github.virtuouz.slop.bosses.client.move;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;

/**
 * An animation as plain numbers, to be asked for any moment. GeckoLib plays a clip by a clock of its
 * own, but a move of the combat engine has to be seen exactly where it strikes.
 */
public final class MoveClip {
    /** One number over time: straight from key to key. */
    private record Line(float[] ticks, float[] values) {
        static Line of(List<Keyframe<MathValue>> keys) {
            float[] ticks = new float[keys.size()];
            float[] values = new float[keys.size()];
            double tick = 0;
            for (int i = 0; i < ticks.length; i++) {
                tick += keys.get(i).length();
                ticks[i] = (float) tick;
                values[i] = (float) keys.get(i).endValue().get();
            }
            return new Line(ticks, values);
        }

        float at(double tick) {
            int low = 0;
            int high = ticks.length - 1;
            if (tick <= ticks[0]) {
                return values[0];
            }
            if (tick >= ticks[high]) {
                return values[high];
            }
            while (high - low > 1) {
                int middle = (low + high) >>> 1;
                if (ticks[middle] <= tick) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            double part = (tick - ticks[low]) / (ticks[high] - ticks[low]);
            return (float) (values[low] + (values[high] - values[low]) * part);
        }
    }

    // Turn, place and size, three lines each, or null for what it leaves alone.
    private final Map<String, Line[]> bones = new HashMap<>();

    public MoveClip(Map<String, BoneAnimation> animation) {
        animation.forEach(
                (name, bone) -> {
                    Line[] lines = new Line[9];
                    put(lines, 0, bone.rotationKeyFrames());
                    put(lines, 3, bone.positionKeyFrames());
                    put(lines, 6, bone.scaleKeyFrames());
                    bones.put(name, lines);
                });
    }

    private static void put(Line[] lines, int first, KeyframeStack<Keyframe<MathValue>> keys) {
        if (!keys.xKeyframes().isEmpty()) {
            lines[first] = Line.of(keys.xKeyframes());
            lines[first + 1] = Line.of(keys.yKeyframes());
            lines[first + 2] = Line.of(keys.zKeyframes());
        }
    }

    public boolean isEmpty() {
        return bones.isEmpty();
    }

    /** How a bone stands at a tick, in GeckoLib's own numbers. */
    Joint at(String bone, double tick) {
        Line[] lines = bones.get(bone);
        Joint joint = new Joint();
        if (lines != null) {
            joint.turn(value(lines[0], tick), value(lines[1], tick), value(lines[2], tick));
            joint.place.set(value(lines[3], tick), value(lines[4], tick), value(lines[5], tick));
            if (lines[6] != null) {
                joint.size.set(lines[6].at(tick), lines[7].at(tick), lines[8].at(tick));
            }
        }
        return joint;
    }

    private static float value(@Nullable Line line, double tick) {
        return line == null ? 0 : line.at(tick);
    }
}
