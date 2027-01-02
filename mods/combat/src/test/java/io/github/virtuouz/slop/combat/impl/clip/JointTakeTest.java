package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class JointTakeTest {
    @Test
    void secondGripPrecedesTravelOnlyForPairedTakes() throws IOException {
        for (int count : new int[] {19, 20}) {
            var data = ByteBuffer.allocate(2 * (7 * count + 3) * Float.BYTES);
            for (int frame = 0; frame < 2; frame++) {
                for (int joint = 0; joint < count; joint++) {
                    data.putFloat(joint).putFloat(0).putFloat(0);
                    data.putFloat(0).putFloat(0).putFloat(0).putFloat(1);
                }
                data.putFloat(frame).putFloat(0).putFloat(0);
            }
            var input = new java.io.DataInputStream(new ByteArrayInputStream(data.array()));
            var take = JointTake.read(input, .25f, false, count);
            assertEquals(count == 20, take.paired());
            assertEquals(18f, take.position(18, 0, false).x);
            if (take.paired()) assertEquals(-19f, take.position(19, 0, true).x);
            assertEquals(1f, take.position(count, .25, false).x);
            assertEquals(-1, input.read());
        }
    }

    // Independent reader and double-precision Hermite reference for the Blender
    // samples. Do not use the runtime loader or sampler to predict its own output.
    private static final class Reference {
        final float[][] frames;

        Reference(String json) throws IOException {
            String encoded =
                    JsonParser.parseString(json)
                            .getAsJsonObject()
                            .getAsJsonObject("extras")
                            .get("slop_joints")
                            .getAsString();
            try (var stream =
                    new GZIPInputStream(
                            new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))) {
                var raw = ByteBuffer.wrap(stream.readAllBytes()).asFloatBuffer();
                frames = new float[raw.remaining() / 136][136];
                for (int i = 0; i < frames.length; i++) {
                    var row = frames[i];
                    raw.get(row);
                    if (i == 0) continue;
                    for (int j = 3; j < 133; j += 7) {
                        double dot = 0;
                        for (int k = j; k < j + 4; k++) dot += row[k] * frames[i - 1][k];
                        if (dot < 0) for (int k = j; k < j + 4; k++) row[k] *= -1;
                    }
                }
                assertFalse(raw.hasRemaining());
            }
        }

        float at(int k, double t) {
            int i = (int) (4 * t), last = frames.length - 1;
            double u = 4 * t - i, v = 1 - u;
            double a = frames[i][k], b = frames[Math.min(last, i + 1)][k];
            double slopeA = (b - frames[Math.max(0, i - 1)][k]) / 2;
            double slopeB = (frames[Math.min(last, i + 2)][k] - a) / 2;
            return (float)
                    (v * v * ((1 + 2 * u) * a + u * slopeA)
                            + u * u * ((1 + 2 * v) * b - v * slopeB));
        }

        Vector3f position(int j, double t) {
            int k = j * 7;
            return new Vector3f(at(k, t), at(k + 1, t), at(k + 2, t));
        }

        Quaternionf turn(int j, double t) {
            int k = j * 7 + 3;
            return new Quaternionf(at(k, t), at(k + 1, t), at(k + 2, t), at(k + 3, t)).normalize();
        }
    }

    private static class Errors {
        int n;
        double sum, peak, angle, grip;
        final Reference source;

        Errors(Reference source) {
            this.source = source;
        }

        void check(double t, int joint, Vector3f p, Quaternionf q) {
            var v = new Vector3f(p.x, 24 - p.y, -p.z).mul(.9375f / 16);
            double mm = v.distance(source.position(joint, t)) * 1000;
            double degrees =
                    Math.toDegrees(
                            new Quaternionf(q).conjugate().mul(source.turn(joint, t)).angle());
            n++;
            sum += mm;
            peak = Math.max(peak, mm);
            angle = Math.max(angle, Math.min(degrees, 360 - degrees));
        }

        // Compare in weapon space. The approved offset includes the palm length
        // and any deliberate release of the supporting hand.
        void socket(
                double t, int joint, Limb arm, float aside, Vector3f pivot, Quaternionf weapon) {
            var offset = arm.point(new Vector3f(aside, 9, 0)).sub(pivot).mul(.9375f / 16);
            var actual = weapon.transformInverse(offset);
            var expected =
                    source.turn(18, t)
                            .transformInverse(
                                    source.position(joint, t)
                                            .sub(source.position(18, t))
                                            .mul(1, -1, -1));
            grip = Math.max(grip, actual.distance(expected) * 1000);
        }

        void part(double t, Limb limb, int joint, float x, float y, float z) {
            check(t, joint, limb.at(), limb.turn());
            check(
                    t,
                    joint == 2 ? 1 : joint + 1,
                    limb.point(new Vector3f(x, y, 0)),
                    new Quaternionf(limb.turn()).mul(limb.bend().rotation(y)));
            check(t, joint == 2 ? 0 : joint + 2, limb.point(new Vector3f(x, z, 0)), limb.end());
        }
    }

    private static void checkJoin(Limb a, Limb b, Limb c, Limb result, float x, float y) {
        var point = new Vector3f(x, y, 0);
        var expected =
                a.point(new Vector3f(point))
                        .fma(.4f, b.point(new Vector3f(point)).sub(c.point(new Vector3f(point))));
        assertTrue(expected.distance(result.point(point)) < .001f);
    }

    @Test
    void shoulderFollowsHalfTurnEvenOnVelocityCorrection() {
        var q = new Quaternionf();
        var zero = new Vector3f();
        var sections =
                new io.github.virtuouz.slop.combat.impl.pose.Sections(
                        4, 9, new Vector3f(0, 4, 0), new Vector3f(0, 9, 0), q, q);
        var bend =
                new io.github.virtuouz.slop.combat.impl.pose.Bend(0, 4, 0, null, 0, null, sections);
        java.util.function.Function<
                        Quaternionf, io.github.virtuouz.slop.combat.impl.pose.Stance.Solved>
                at =
                        turn -> {
                            var a = new Limb(turn.transform(new Vector3f(-5, 2, 0)), turn, bend);
                            var b = new Limb(turn.transform(new Vector3f(5, 2, 0)), turn, bend);
                            return new io.github.virtuouz.slop.combat.impl.pose.Stance.Solved(
                                    zero, turn, bend, turn, a, b, a, b, zero, 0);
                        };
        var a = at.apply(q);
        var b = at.apply(new Quaternionf().rotationY(3.1f));
        for (float weight : new float[] {0, .25f, .5f, 1, 2}) {
            var pose = a.shifted(b, a, weight);
            var expected = at.apply(pose.chest());
            assertEquals(0, pose.main().at().distance(expected.main().at()), .0001f);
            assertEquals(0, pose.other().at().distance(expected.other().at()), .0001f);
        }
    }

    @Test
    void approvedTakes() throws Exception {
        var root = Path.of(System.getProperty("slop.combat.folder"), "art");
        int count = 0;
        try (var files = Files.walk(root)) {
            for (var file : files.filter(f -> f.toString().endsWith(".gltf")).sorted().toList()) {
                var text = Files.readString(file);
                if (!text.contains("\"slop_joints\"")) continue;
                var compiled = ClipCompiler.compile(Files.readAllBytes(file));
                var original = compiled.clip().orElseThrow();
                var bytes = original.write();
                var clip = Clip.read(bytes);
                assertNotNull(clip.take());
                var start = clip.take().pose(0, false);
                var b = clip.take().pose(clip.ticks() / 2, false);
                var c = clip.take().pose(clip.ticks() / 3, false);
                var joined = start.shifted(b, c, .4f);
                checkJoin(start.main(), b.main(), c.main(), joined.main(), -1, 9);
                checkJoin(start.other(), b.other(), c.other(), joined.other(), 1, 4);
                checkJoin(start.mainLeg(), b.mainLeg(), c.mainLeg(), joined.mainLeg(), 0, 10.8f);
                var error = new Errors(new Reference(text));
                assertEquals(clip.ticks() * 4 + 1, error.source.frames.length);
                var raw = new DrawnMotion(DrawnMotion.Layers.RAW);
                int[][] direction = new int[2][6];
                double[][] extreme = new double[2][6];
                int[][] turns = new int[2][6];
                for (int i = 0; i <= 16 * clip.ticks(); i++) {
                    double t = i / 16.;
                    var pose =
                            raw.sample(
                                    clip,
                                    compiled.support().orElseThrow(),
                                    t,
                                    false,
                                    null,
                                    1,
                                    1,
                                    t,
                                    t,
                                    new Matrix4f(),
                                    Vec3.ZERO);
                    error.part(t, new Limb(pose.neck(), pose.chest(), pose.waist()), 2, 0, 8, 12);
                    error.check(t, 3, pose.neck(), pose.head());
                    var held = clip.take().item(pose, t, false);
                    var pivot =
                            raw.pivot(clip.take(), t, false, pose.main(), held)
                                    .add(pose.main().point(new Vector3f(-1, 9, 0)));
                    var weapon = held.main().weapon();
                    error.check(t, 18, pivot, weapon);
                    error.socket(t, 6, pose.main(), -1, pivot, weapon);
                    error.socket(t, 13, pose.other(), 1, pivot, weapon);
                    assertTrue(
                            clip.take()
                                            .position(19, t, false)
                                            .distance(error.source.position(19, t))
                                    < .01);
                    error.part(t, pose.main(), 4, -1, 4, 9);
                    error.part(t, pose.other(), 11, 1, 4, 9);
                    error.part(t, pose.mainLeg(), 7, 0, 6, 10.8f);
                    error.part(t, pose.otherLeg(), 14, 0, 6, 10.8f);
                    for (int j = 0; j < 6; j++) {
                        var wrist =
                                (j < 3 ? pose.main() : pose.other())
                                        .point(new Vector3f(j < 3 ? -1 : 1, 9, 0))
                                        .sub(pose.hips())
                                        .mul(.9375f / 16);
                        var ref =
                                error.source
                                        .position(j < 3 ? 6 : 13, t)
                                        .sub(error.source.position(0, t));
                        // Relative wrist precision also bounds sub-threshold reversals.
                        assertEquals(
                                ref.get(j % 3), wrist.get(j % 3) * (j % 3 == 0 ? 1 : -1), .00001);
                        for (int k = 0; k < 2; k++) {
                            double a =
                                    k == 0
                                            ? ref.get(j % 3)
                                            : wrist.get(j % 3) * (j % 3 == 0 ? 1 : -1);
                            if (i == 0) extreme[k][j] = a;
                            double diff = a - extreme[k][j];
                            if (direction[k][j] * diff > 0) extreme[k][j] = a;
                            else if (Math.abs(diff) >= .02) {
                                direction[k][j] = diff > 0 ? 1 : -1;
                                extreme[k][j] = a;
                                turns[k][j]++;
                            }
                        }
                    }
                }
                System.out.printf(
                        Locale.ROOT,
                        "DENSE %s %d %.4f %.4f %.4f %.4f%n",
                        root.relativize(file),
                        bytes.length,
                        error.peak,
                        error.sum / error.n,
                        error.angle,
                        error.grip);
                assertTrue(error.grip < 2, file.toString());
                assertTrue(
                        error.peak <= 10 && error.sum / error.n <= 3 && error.angle <= 2,
                        file.toString());
                for (int j = 0; j < 6; j++)
                    assertTrue(turns[1][j] <= turns[0][j], file + " extra wrist reversal " + j);
                count++;
            }
        }
        assertTrue(count >= 66);
    }
}
