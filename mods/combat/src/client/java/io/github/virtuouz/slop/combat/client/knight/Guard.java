package io.github.virtuouz.slop.combat.client.knight;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Measurements of wide/upright.py. Positive lead means left foot forward. */
enum Guard {
    KNIGHT(.830, .290, 58, 67, 74, 53.25);
    final double span, belt, chest, turn, walk, height;
    final Vec3 front;
    final int lead;
    KnightMotion.Pose rest;

    Guard(double span, double cross, double belt, double chest, double turn, double walk) {
        this.span = span;
        lead = 1;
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
            // #1184 stores DART, DAGGER and SWORD before KNIGHT.
            in.skipNBytes(3L * (16 * 3 + 5 * 4) * Float.BYTES);
            var a = new Vec3[19];
            java.util.Arrays.fill(a, Vec3.ZERO);
            for (int i : new int[] {0, 1, 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 15, 16, 18})
                a[i] = new Vec3(in.readFloat(), in.readFloat(), in.readFloat());
            var q = KnightMotion.at("Raise", 0).rotations().clone();
            for (int i : new int[] {0, 1, -1, 4, 5}) {
                var turn =
                        new Quaternionf(
                                in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
                if (i >= 0) q[i] = turn.normalize();
            }
            // Use the approved weapon grips relative to the shared shoulders.
            var drawn = KnightMotion.at("Raise", 0).points();
            for (int base : new int[] {4, 11})
                for (int j = base + 1; j <= base + 2; j++)
                    a[j] = a[base].add(drawn[j].subtract(drawn[base]));
            a[10] = a[6];
            a[17] = a[13].add(drawn[17].subtract(drawn[13]));
            KNIGHT.rest = new KnightMotion.Pose(a, q);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
