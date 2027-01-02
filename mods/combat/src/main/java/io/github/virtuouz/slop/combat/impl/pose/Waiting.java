package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import java.io.DataInputStream;
import java.io.IOException;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The same sampling path is used by the renderer and the row audit. */
public final class Waiting {
    private Waiting() {}

    // A short shove can cross both the walk and airborne thresholds during recovery.
    public static boolean keepsGrip(String item) {
        return item.equals("slop_weapons:harpoon") || item.equals("slop_weapons:glaive");
    }

    public static int row(String name) {
        return switch (name) {
            case "rope_dart" -> 0;
            case "dagger" -> 1;
            case "sword" -> 2;
            case "shield" -> 3;
            case "staff" -> 4;
            case "hammer", "great_hammer" -> 5;
            case "scythe" -> 6;
            default -> -1;
        };
    }

    public static Stance read(DataInputStream in, int row, int side) throws IOException {
        in.skipNBytes(68L * 4 * row);
        var a = new Vector3f[19];
        for (int i : new int[] {0, 1, 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 15, 16, 18})
            a[i] =
                    new Vector3f(in.readFloat() * side, -in.readFloat(), -in.readFloat())
                            .mul(16 / .9375f)
                            .add(0, 24.016f, 0);
        var q = new Quaternionf[5];
        for (int i = 0; i < 5; i++)
            q[i] =
                    new Quaternionf(
                                    in.readFloat(),
                                    -side * in.readFloat(),
                                    -side * in.readFloat(),
                                    in.readFloat())
                            .normalize();
        var direction =
                row >= 4 ? new Vector3f(a[6]).sub(a[13]) : new Vector3f(-.2f * side, -.6f, -1);
        var sword = Stance.turned(direction, new Vector3f(0, -1, 0));
        return new Stance(
                a[0],
                q[2],
                q[1],
                q[0],
                new Stance.Hand(a[6], pole(a, 5), sword),
                new Stance.Hand(a[13], pole(a, 12), sword),
                new Stance.Foot(a[9].add(0, 1.2f, 0), pole(a, 8)),
                new Stance.Foot(a[16].add(0, 1.2f, 0), pole(a, 15)));
    }

    private static Vector3f pole(Vector3f[] a, int i) {
        var v = new Vector3f(a[i]).sub(new Vector3f(a[i - 1]).lerp(a[i + 1], .5f));
        return v.lengthSquared() < .0001f ? new Vector3f(0, 0, -1) : v.normalize();
    }

    public static Stance opening(Clip clip, int side) {
        if (clip == null || clip.take() == null) return null;
        var p = clip.take().pose(0, side < 0);
        var item = clip.take().item(p, 0, side < 0);
        return new Stance(
                p.hips(),
                item.pelvis(),
                p.chest(),
                p.head(),
                Stance.hand(p.main(), -side, item.main().weapon()),
                item.other(),
                item.mainFoot(),
                item.otherFoot());
    }

    private static float ease(float x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    public static Stance sample(Stance ready, int side, float combat, double time) {
        var knee = new Vector3f(0, 0, -1);
        var calm =
                new Stance(
                        new Vector3f(0, 12.55f, 0),
                        new Quaternionf(),
                        new Quaternionf(),
                        new Quaternionf(),
                        ready.main()
                                .holding(new Vector3f(-5 * side, 10, -4), ready.main().weapon()),
                        ready.other()
                                .holding(new Vector3f(5 * side, 11, -1), ready.other().weapon()),
                        new Stance.Foot(new Vector3f(-3.7f * side, 24, 1), knee),
                        new Stance.Foot(new Vector3f(3.7f * side, 24, -1), knee));
        var pose = calm.mix(ready, ease(combat));
        // Only the swinging foot leaves its plant. Reversing the clock retraces that step.
        var a = calm.mix(ready, ease(combat * 2)).mainFoot();
        var b = calm.mix(ready, ease(combat * 2 - 1)).otherFoot();
        var hips = new Vector3f(pose.hips()).add(0, .11f * (float) Math.sin(time * .105), 0);
        return new Stance(
                hips, pose.pelvis(), pose.chest(), pose.head(), pose.main(), pose.other(), a, b);
    }
}
