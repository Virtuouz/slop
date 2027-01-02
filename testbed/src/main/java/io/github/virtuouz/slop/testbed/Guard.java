package io.github.virtuouz.slop.testbed;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Measurements of wide/upright.py. Positive lead means left foot forward. */
enum Guard {
    DART(.765, .230, 61, 70, 78, 59),
    DAGGER(.730, .240, 57, 66, 72, 56),
    SWORD(.750, .180, 62, 71, 81, 56),
    KNIGHT(.830, .290, 58, 67, 74, 53.25),
    STAFF(.680, .190, 56, 65, 71, 61),
    HAMMER(.845, .295, 59, 69, 80, 63),
    SCYTHE(.825, .245, 65, 75, 87, 71),
    LONG(.79, .25, 64, 74, 83, 69);
    final double span, belt, chest, turn, walk, height;
    final Vec3 front;
    final int lead;
    DartMotion.Pose rest;
    private static final DartMotion.Pose[] cuts = new DartMotion.Pose[185];

    Guard(double span, double cross, double belt, double chest, double turn, double walk) {
        this.span = span;
        lead = name().equals("STAFF") ? -1 : 1;
        this.belt = -lead * Math.toRadians(belt);
        this.chest = -lead * Math.toRadians(chest);
        this.turn = -lead * Math.toRadians(turn);
        this.walk = -lead * Math.toRadians(walk);
        front = new Vec3(lead * cross / 2, 0, Math.sqrt(span * span - cross * cross) / 2);
        height =
                Footwork.ANKLE
                        + Math.sqrt(
                                .606 * .606
                                        - front.distanceToSqr(
                                                new Vec3(lead * Footwork.SOCKET, 0, 0)
                                                        .yRot((float) this.belt)));
    }

    static {
        try (var in =
                new DataInputStream(
                        new BufferedInputStream(Guard.class.getResourceAsStream("/guards.bin")))) {
            for (var guard : values()) if (guard != LONG) guard.rest = read(in);
            LONG.rest = DART.rest;
            for (int i = 0; i < cuts.length; i++) cuts[i] = read(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static DartMotion.Pose read(DataInputStream in) throws IOException {
        Vec3[] a = new Vec3[44];
        java.util.Arrays.fill(a, Vec3.ZERO);
        for (int i : new int[] {0, 1, 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 15, 16, 18})
            a[i] = new Vec3(in.readFloat(), in.readFloat(), in.readFloat());
        Quaternionf[] q = new Quaternionf[5];
        for (int i = 0; i < 5; i++)
            q[i] =
                    new Quaternionf(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat())
                            .normalize();
        a[19] = a[13];
        a[24] = a[6];
        return new DartMotion.Pose(a, q);
    }

    // Long and Short share the one exported dart armature.
    double restChest() {
        return this == LONG ? DART.chest : chest;
    }

    void arms(Vec3[] a, double w, double beat, double clock) {
        // Turn the complete arm about the shoulder. The two-handed weapons
        // share one grip axis so their hands must stay together.
        if (this != Guard.HAMMER && this != Guard.SCYTHE) {
            for (int j : new int[] {4, 11}) {
                double swing = (j == 4 ? -1 : 1) * .13 * w * beat;
                if (j == 4 && (this == Guard.DART || this == Guard.LONG))
                    swing += .12 * Math.sin(clock * Math.PI / 5);
                var rotation = new Quaternionf().rotationX((float) swing);
                for (int n = j + 1; n <= j + 2; n++)
                    a[n] = a[j].add(new Vec3(rotation.transform(a[n].subtract(a[j]).toVector3f())));
            }
        }
        if (this == Guard.DART || this == Guard.LONG) {
            double t = clock * Math.PI / 5;
            var d = new Vec3(-.13, -.69 * Math.cos(t), -.69 * Math.sin(t));
            var tangent = new Vec3(0, Math.sin(t), -Math.cos(t));
            for (int i = 0; i < 5; i++)
                a[19 + i] =
                        a[13].lerp(a[6], i / 5.)
                                .add(new Vec3(-.11, -.04, 0).scale(Math.sin(i * Math.PI / 5)));
            for (int i = 0; i <= 18; i++)
                a[24 + i] =
                        a[6].add(d.scale(i / 18.))
                                .subtract(tangent.scale(.065 * Math.sin(i * Math.PI / 18)));
            a[18] = a[42].add(tangent.scale(.42));
        }
    }

    // wide has the tip and both grips but no intermediate rope points.
    // Carry the previous routing between the three newly drawn anchors.
    static DartMotion.Pose cut(double t, DartMotion.Pose rope) {
        double f = Math.clamp(t * 4, 0, 184);
        int j = (int) f;
        var body = j == f ? cuts[j] : cuts[j].mix(cuts[j + 1], f - j);
        var a = body.points().clone();
        var old = rope.points();
        for (int i = 19; i <= 42; i++) {
            var d =
                    i <= 24
                            ? a[13].subtract(old[13]).lerp(a[6].subtract(old[6]), (i - 19) / 5.)
                            : a[6].subtract(old[6]).lerp(a[18].subtract(old[18]), (i - 24) / 18.);
            a[i] = old[i].add(d);
        }
        a[43] = old[43];
        return new DartMotion.Pose(a, body.rotations());
    }
}
