package io.github.virtuouz.slop.testbed;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Absolute film frames. Freeze both endpoints on release so the flight survives a turn or cut. */
final class SkyLanes {
    static final int BREAK = 1172;
    static final int GONE = 1177;
    static final List<Shot> SHOTS = shots();

    record Shot(int side, int release, int impact, Vec3 start, Vec3 end) {
        int expiry() {
            return impact + 10;
        }

        Vec3 at(double frame) {
            return start.lerp(end, (frame - release) / (impact - release));
        }
    }

    private static List<Shot> shots() {
        var result = new ArrayList<Shot>();
        for (int side : new int[] {-1, 1}) {
            for (int f = side > 0 ? 1116 : 1118; f <= 1163; f += 5) {
                result.add(new Shot(side, f, f + 14, mouth(f, side), target(f, side)));
            }
        }
        return List.copyOf(result);
    }

    static double ease(double f, double start, double end) {
        double u = Math.clamp((f - start) / (end - start), 0, 1);
        return u * u * (3 - 2 * u);
    }

    static double orbit(double f) {
        return .0098 * Math.clamp(f - 1121, 0, 61);
    }

    static Vec3 runner(double f) {
        double x = -.8 - .42 * ease(f, 1118, 1132) + .11 * ease(f, 1176, 1183);
        return new Vec3(x, 0, 7.08).yRot((float) -orbit(f));
    }

    static Vec3 mouth(double f, int side) {
        if (f == 1073) return new Vec3(side * .96, 1.45, 0);
        double spread = ease(f, 1080, 1109);
        double rise = ease(f, 1083, 1096);
        double fall = ease(f, 1096, 1117);
        double free = ease(f, 1172, 1184);
        double phase = (f - 1118) * .116 + side;
        double x = side * (.95 + .97 * spread - .36 * fall + .46 * free);
        double y = side > 0 ? 4.43 + .97 * rise - .94 * fall : 4.83 - .38 * rise + .52 * fall;
        return new Vec3(
                        x + .09 * Math.sin(phase),
                        y + .09 * Math.cos(phase) - .33 * free,
                        .22 + .18 * side + .8 * free)
                .yRot((float) (-.44 * orbit(f)));
    }

    static Vec3 target(double f, int side) {
        double x = .48 + .34 * side + .35 * Math.sin(.36 * f + side);
        return new Vec3(x, .11, 8.66 + .28 * Math.sin(.5 * f)).yRot((float) -orbit(f));
    }

    private SkyLanes() {}
}
