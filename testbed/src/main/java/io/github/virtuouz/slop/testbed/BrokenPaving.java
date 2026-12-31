package io.github.virtuouz.slop.testbed;

import java.util.List;

/** S13. Absolute frame numbers at 30 Hz. Feet in blocks, joint offsets in player pixels. */
final class BrokenPaving {
    record Slip(int leave, int echo, int returnAt, int fade, int direction) {
        boolean hidden(double frame) {
            return frame >= leave && frame < returnAt;
        }

        boolean visible(double frame) {
            return frame >= echo && frame < fade;
        }
    }

    static final List<Slip> SLIPS =
            List.of(
                    new Slip(1183, 1184, 1187, 1214, 1),
                    new Slip(1214, 1216, 1219, 1243, 1),
                    new Slip(1243, 1244, 1246, 1271, -1));

    // Frame, x, z, facing from north toward east, hip height, bank toward right,
    // forward lean, right and left foot offsets forward, sword trail, cape lift.
    private static final double[][] RUNNER = {
        {1177, -4, 9.8, 21, 11, 2, 9, 3, -3, .1, 22},
        {1183, -3.5, 9.8, 18, 11, 3, 6, 1, -1, 0, 13},
        {1187, -.85, 9.7, 50, 6, 37, 32, 6, -8, 1, 56},
        {1190, -.3, 9.65, 46, 7, 31, 29, 3, -6, .94, 66},
        {1193, .04, 9.6, 31, 8, 23, 22, -2, 1, .8, 53},
        {1197, .26, 9.55, 10, 9.5, 7, 18, -4, 4, .52, 36},
        {1202, .35, 9.5, -3, 10.5, -6, 9, 1, -1, .21, 21},
        {1208, .35, 9.5, -5, 11.5, 0, 3, 1, -1, 0, 8},
        {1214, .35, 9.5, -4, 11, 3, 7, 1, -1, .04, 12},
        {1219, 3.25, 9.15, 39, 6.5, 38, 29, 6, -7, 1, 58},
        {1222, 3.65, 9, 21, 7.5, 25, 23, 3, -6, .92, 64},
        {1226, 3.86, 8.9, -9, 9.5, 8, 14, -3, 3, .57, 39},
        {1230, 3.9, 8.85, -30, 10.8, -3, 6, -2, 2, .18, 19},
        {1234, 3.86, 8.78, -34, 11, 0, 6, -3, 3, .08, 10},
        {1238, 3.62, 8.44, -36, 10, 4, 11, 4, -4, .23, 17},
        {1243, 3.3, 8.04, -38, 11, -4, 7, -3, 3, .12, 14},
        {1246, .9, 8, -64, 6, -38, 28, -8, 6, 1, 52},
        {1249, .3, 8, -48, 6.5, -34, 33, -6, 4, 1, 68},
        {1252, -.05, 7.95, -29, 8, -24, 25, 2, -2, .82, 59},
        {1256, -.31, 7.9, -9, 10, -7, 14, 4, -3, .45, 32},
        {1260, -.36, 7.67, 6, 11, 3, 6, 0, 2, .17, 19},
        {1263, -.32, 7.33, 10, 10, 4, 10, -4, 4, .29, 22},
        {1265, -.27, 7.15, 16, 9, 6, 12, -5, 5, .38, 25},
        {1270, -.22, 7.1, 34, 9, 8, 14, -5, 5, .76, 21}
    };

    // Frame, x, y, z, facing from south toward east, lean, bank, hip height,
    // shaft angle clockwise from overhead, grip offset from shoulder, knee tuck.
    private static final double[][] KNIGHT = {
        {1177, -1, 1.8, 1, -24, 55, 8, 10, 54, -3, 0, -6, 5},
        {1183, -.85, 1.48, 1.5, -19, 72, 14, 9, 28, 1, -3, -6, 7},
        {1188, -.54, .66, 2.9, -8, 58, 23, 9, -49, -3, 0, -7, 6},
        {1191, -.38, .16, 3.8, -3, 43, 15, 9, -105, -5, 3, -6, 4},
        {1193, -.23, 0, 4.18, 5, 37, 7, 8, -131, -4, 5, -6, 0},
        {1195, -.08, .87, 4.42, 12, 2, -8, 10, -61, -3, -2, -7, 3},
        {1197, .08, 1.72, 4.3, 19, -24, -15, 11, 19, 2, -6, -5, 6},
        {1200, .13, 2.24, 4, 15, -29, -8, 11, 43, 4, -4, -6, 8},
        {1205, .12, 2.55, 3.65, 7, -13, 2, 10, 35, 3, -2, -7, 9},
        {1210, .06, 2.18, 3.62, 1, 6, 8, 9, 10, 2, -1, -6, 8},
        {1214, .03, 1.77, 3.74, 4, 24, 12, 8, -45, 1, 0, -7, 7},
        {1216, 0, 1.12, 3.88, 11, 36, 9, 8, -120, -1, 2, -7, 5},
        {1218, 0, 0, 4, 19, 55, 7, 7, -164, -2, 4, -6, 0},
        {1221, 0, 0, 4, 22, 64, 8, 6, -159, -2, 3, -5, 0},
        {1228, 0, 0, 4, 26, 52, 7, 7, -163, -2, 4, -6, 0},
        {1237, 0, 0, 4, 31, 42, 6, 8, -166, -2, 5, -6, 0},
        {1243, 0, 0, 4, 33, 35, 3, 9, -168, -2, 5, -6, 0},
        {1250, 0, 0, 4, 23, 26, -4, 10, -171, -2, 6, -5, 0},
        {1258, 0, 0, 4, 7, 15, -6, 11, -175, -2, 6, -5, 0},
        {1265, 0, .08, 4, -8, 4, -8, 11, -148, -4, 4, -6, 2},
        {1270, 0, .42, 4, -33, -6, -15, 10, -93, -5, 2, -5, 4}
    };

    static double[] sample(boolean knight, double frame) {
        var keys = knight ? KNIGHT : RUNNER;
        int i = 0;
        while (i + 2 < keys.length && frame > keys[i + 1][0]) i++;
        var a = keys[i];
        var b = keys[i + 1];
        double u = Math.clamp((frame - a[0]) / (b[0] - a[0]), 0, 1);
        double[] result = new double[a.length];
        for (int j = 0; j < a.length; j++) result[j] = a[j] + u * (b[j] - a[j]);
        return result;
    }

    static double heave(double frame, int index) {
        double age = frame - 1217.75 - index % 3 * .42;
        if (age < 0 || age >= 16 + index) return 0;
        double peak = 2.5 + index % 3;
        double u = age < peak ? (peak - age) / peak : (age - peak) / (16 + index - peak);
        return (.54 + .1 * (index % 5)) * (1 - u * u);
    }
}
