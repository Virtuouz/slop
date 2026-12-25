package io.github.virtuouz.slop.bosses.client.beam;

import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.GOLD;
import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.PALE;
import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.PINK;
import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.VIOLET;
import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.WHITE;
import static io.github.virtuouz.slop.bosses.client.beam.BeamRenderer.random;
import static io.github.virtuouz.slop.bosses.client.beam.Mesh.blend;
import static io.github.virtuouz.slop.bosses.client.beam.Mesh.color;

import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/**
 * A beam out of the sky. It has the same width all the way and goes on for longer than anyone sees,
 * so that wherever one stands it comes out of one spot of the sky. While it gathers, its light
 * already falls there, faint and narrow; the column that follows fills that shaft.
 */
final class SkyBeamRenderer {
    private static final int SIDES = 28;

    // Along the beam from what it aims at, the ground's own slope below it: close together where
    // players are, and ever farther apart toward the sky.
    private static final double[] ALONG = along();

    private SkyBeamRenderer() {}

    private static double[] along() {
        double[] at = new double[44];
        at[0] = -64;
        double step = 8;
        for (int i = 1; i < at.length; i++) {
            at[i] = at[i - 1] + step;
            if (at[i] > 100) {
                step *= 1.22;
            }
        }
        return at;
    }

    /** One moment of it. */
    private record Beam(Mesh mesh, Vec3 aim, Vec3[] axes, double inside, float age) {
        Vec3 at(double along, double angle, double radius) {
            return aim.add(axes[0].scale(along))
                    .add(axes[1].scale(Math.cos(angle) * radius))
                    .add(axes[2].scale(Math.sin(angle) * radius));
        }
    }

    static void draw(Mesh mesh, ClientBeam beam, float age, Vec3 aim, boolean soft) {
        var clock = beam.clock;
        double radius = beam.definition.radius();
        Vec3[] axes = BeamRenderer.across(beam.shape.sky().orElseThrow());
        // How far the camera is from its middle line.
        Vec3 to = mesh.camera().subtract(aim);
        double inside = to.subtract(axes[0].scale(to.dot(axes[0]))).length();
        Beam now = new Beam(mesh, aim, axes, inside, age);
        float column = age - clock.column();
        switch (beam.phase(age - beam.age)) {
            case CHARGE -> {
                double share = age / clock.silence();
                // It reaches down through the hole only once the face has begun to open.
                double grown = smooth((share - 0.2) / 0.8);
                shaft(now, radius * (0.12 + 0.88 * grown), smooth((share - 0.2) / 0.35), soft);
                drawnUp(now, radius * (0.2 + 0.8 * grown), smooth((share - 0.25) / 0.4));
            }
            case SILENCE -> {
                double left = 1 - (age - clock.silence()) / (clock.line() - clock.silence());
                shaft(now, radius * left * left, left, soft);
            }
            case LINE -> {
                double share = (age - clock.line()) / Math.max(1, clock.column() - clock.line());
                // Down from the sky to the ground in a quarter of the time.
                double low = 1200 * Math.pow(1 - Math.min(1, share * 4), 3) + ALONG[0];
                tube(now, 2.6, VIOLET, 0.5, true, 0, low);
                tube(now, 1.3, PINK, 0.8, true, 0, low);
                tube(now, 0.6, WHITE, 1, false, 0, low);
            }
            case COLUMN -> {
                double open = beam.shape.radiusAt(0) + smooth(column / 20) * radius * 0.95;
                double light = Math.min(1, (column + 2) / (soft ? 30 : 12));
                column(now, Math.min(radius, open), light, soft);
                sparks(now, Math.min(radius, open), light);
            }
            case FADE -> {
                double left = 1 - (age - clock.fade()) / Math.max(1, clock.fire() - clock.fade());
                column(now, radius * left * left * left, Math.sqrt(left), soft);
                ashes(mesh, age, 1 - left);
            }
            case FIRE -> {
                double left = 1 - (age - clock.fire()) / Math.max(1, clock.end() - clock.fire());
                ashes(mesh, age, Math.min(1, left * 2));
            }
        }
    }

    static double smooth(double share) {
        double s = Math.clamp(share, 0, 1);
        return s * s * (3 - 2 * s);
    }

    /** The light before it: seen in the air, hiding nothing. */
    private static void shaft(Beam beam, double radius, double light, boolean soft) {
        double strength = light * (soft ? 0.6 : 1);
        tube(beam, radius, VIOLET, 0.2 * strength, true, -0.01F * beam.age, ALONG[0]);
        tube(beam, radius * 0.6, PINK, 0.12 * strength, true, -0.016F * beam.age, ALONG[0]);
        tube(beam, radius * 0.25, PALE, 0.12 * strength, true, -0.02F * beam.age, ALONG[0]);
    }

    /** Motes leave the ground and are drawn up into the light. */
    private static void drawnUp(Beam beam, double radius, double light) {
        if (light <= 0) {
            return;
        }
        beam.mesh.begin(BeamTextures.plain, true);
        for (int i = 0; i < 160; i++) {
            double life = (beam.age * (0.004 + 0.005 * random(i, 1)) + random(i, 2)) % 1;
            // Slowly off the ground and ever faster.
            double up = -20 + 260 * life * life;
            double turn = random(i, 3) * Math.PI * 2 + life * 1.5;
            double out = radius * Math.sqrt(random(i, 4)) * (1 - 0.6 * life);
            Vec3 head = beam.at(up + 0.6 + 5 * life, turn, out);
            Vec3 tail = beam.at(up, turn, out);
            double shown = light * Math.min(1, life * 6) * (1 - life);
            BeamRenderer.streak(
                    beam.mesh,
                    head,
                    tail,
                    0.22,
                    color(i % 4 == 0 ? GOLD : i % 2 == 0 ? PINK : PALE, shown));
        }
        beam.mesh.end();
    }

    private static void column(Beam beam, double radius, double light, boolean soft) {
        // Who is sheltered in the middle of it still has to see the ground.
        double seen = beam.inside < radius ? 0.5 + 0.5 * smooth(beam.inside / radius) : 1;
        double full = light * seen * (soft ? 0.75 : 1);
        float age = beam.age;
        tube(beam, radius, VIOLET, 0.75 * full, false, age * 0.012F, ALONG[0]);
        tube(beam, radius * 0.86, PINK, 0.7 * full, false, age * 0.02F, ALONG[0]);
        tube(beam, radius * 0.62, PALE, 0.75 * full, false, age * 0.03F, ALONG[0]);
        tube(beam, radius * 0.42, WHITE, 0.95 * full, false, age * 0.04F, ALONG[0]);
        ribbons(beam, radius, full);
        bands(beam, radius, full);
    }

    /**
     * One shell. The far side of it is drawn before the near one, so that it looks round.
     *
     * @param low how far down it reaches, along the beam
     */
    private static void tube(
            Beam beam,
            double radius,
            float[] rgb,
            double alpha,
            boolean glowing,
            float scroll,
            double low) {
        if (radius < 0.05 || alpha <= 0.004) {
            return;
        }
        Vec3 to = beam.mesh.camera().subtract(beam.aim);
        double facing = Math.atan2(to.dot(beam.axes[2]), to.dot(beam.axes[1]));
        int shade = color(rgb, alpha);
        beam.mesh.begin(BeamTextures.streaks, glowing);
        for (int half = 0; half < 2; half++) {
            for (int side = 0; side < SIDES; side++) {
                double a = Math.PI * 2 * side / SIDES;
                double b = Math.PI * 2 * (side + 1) / SIDES;
                boolean near = Math.cos((a + b) / 2 - facing) > 0;
                if (near != (half == 1)) {
                    continue;
                }
                float u0 = side / 4F;
                float u1 = (side + 1) / 4F;
                for (int i = 1; i < ALONG.length; i++) {
                    if (ALONG[i] <= low) {
                        continue;
                    }
                    double from = Math.max(low, ALONG[i - 1]);
                    float v = (float) (from / 40) + scroll;
                    float w = (float) (ALONG[i] / 40) + scroll;
                    beam.mesh.vertex(beam.at(from, a, radius), u0, v, shade);
                    beam.mesh.vertex(beam.at(ALONG[i], a, radius), u0, w, shade);
                    beam.mesh.vertex(beam.at(ALONG[i], b, radius), u1, w, shade);
                    beam.mesh.vertex(beam.at(from, b, radius), u1, v, shade);
                }
            }
        }
        beam.mesh.end();
    }

    /** Broad ribbons wound round it, turning slowly. */
    private static void ribbons(Beam beam, double radius, double light) {
        beam.mesh.begin(BeamTextures.plain, true);
        for (int ribbon = 0; ribbon < 5; ribbon++) {
            boolean gold = ribbon % 2 == 0;
            int shade = color(gold ? GOLD : WHITE, (gold ? 0.5 : 0.35) * light);
            double turn = ribbon * Math.PI * 2 / 5 + beam.age * 0.035;
            double wide = gold ? 0.05 : 0.09;
            for (double s = ALONG[0]; s < 520; s += 8) {
                double a = turn + s * 0.022;
                double b = turn + (s + 8) * 0.022;
                beam.mesh.vertex(beam.at(s, a, radius * 1.01), 0, 0, shade);
                beam.mesh.vertex(beam.at(s, a + wide, radius * 1.01), 0, 0, shade);
                beam.mesh.vertex(beam.at(s + 8, b + wide, radius * 1.01), 0, 0, shade);
                beam.mesh.vertex(beam.at(s + 8, b, radius * 1.01), 0, 0, shade);
            }
        }
        beam.mesh.end();
    }

    /** Rings of light that run down it, which gives it its weight. */
    private static void bands(Beam beam, double radius, double light) {
        beam.mesh.begin(BeamTextures.plain, true);
        double apart = 70;
        for (int ring = 0; ring < 8; ring++) {
            double s = ring * apart - (beam.age * 4.5) % apart;
            int shade = color(ring % 2 == 0 ? PALE : PINK, 0.4 * light);
            for (int side = 0; side < SIDES; side++) {
                double a = Math.PI * 2 * side / SIDES;
                double b = Math.PI * 2 * (side + 1) / SIDES;
                beam.mesh.vertex(beam.at(s, a, radius * 1.02), 0, 0, shade);
                beam.mesh.vertex(beam.at(s + 7, a, radius * 1.02), 0, 0, shade & 0xFFFFFF);
                beam.mesh.vertex(beam.at(s + 7, b, radius * 1.02), 0, 0, shade & 0xFFFFFF);
                beam.mesh.vertex(beam.at(s, b, radius * 1.02), 0, 0, shade);
            }
        }
        beam.mesh.end();
    }

    /** Where its edge meets the ground, light is thrown up. */
    private static void sparks(Beam beam, double radius, double light) {
        double slope = beam.axes[0].y;
        Vec3 away = new Vec3(beam.axes[0].x, 0, beam.axes[0].z).normalize();
        Vec3 side = new Vec3(-away.z, 0, away.x);
        beam.mesh.begin(BeamTextures.plain, true);
        for (int i = 0; i < 260; i++) {
            double life = (beam.age * (0.018 + 0.014 * random(i, 1)) + random(i, 2)) % 1;
            double turn = random(i, 3) * Math.PI * 2;
            double out = radius * (0.98 + 0.12 * life);
            // The round beam meets level ground in an ellipse.
            Vec3 spark =
                    beam.aim
                            .add(side.scale(Math.cos(turn) * out))
                            .add(away.scale(Math.sin(turn) * out / slope))
                            .add(0, -6 + life * (10 + 16 * random(i, 4)), 0);
            BeamRenderer.streak(
                    beam.mesh,
                    spark.add(0, 1.6 * (1 - life), 0),
                    spark,
                    0.3 * (1 - life) + 0.05,
                    color(i % 3 == 0 ? GOLD : i % 3 == 1 ? WHITE : PINK, light * (1 - life)));
        }
        beam.mesh.end();
    }

    /** What is left of what stood here comes down slowly, wherever one looks. */
    private static void ashes(Mesh mesh, float age, double light) {
        double box = 44;
        Vec3 eye = mesh.camera();
        mesh.begin(BeamTextures.plain, false);
        for (int i = 0; i < 260; i++) {
            // Each has its place in the world, repeated all over it.
            double x = random(i, 1) * box + Math.sin(age * 0.02 + i) * 0.8;
            double y = random(i, 2) * box - age * (0.035 + 0.03 * random(i, 5));
            double z = random(i, 3) * box + Math.cos(age * 0.017 + i * 2) * 0.8;
            Vec3 at =
                    new Vec3(
                            eye.x + wrap(x - eye.x, box),
                            eye.y + wrap(y - eye.y, box),
                            eye.z + wrap(z - eye.z, box));
            double away = at.distanceTo(eye) / (box / 2);
            float[] rgb = i % 5 == 0 ? GOLD : i % 2 == 0 ? VIOLET : PALE;
            BeamRenderer.billboard(
                    mesh,
                    at,
                    0.05 + 0.05 * random(i, 4),
                    color(rgb, 0.85 * light * Math.max(0, 1 - away)));
        }
        mesh.end();
    }

    // The ground cracks as the sky did: into pieces about this many blocks wide.
    private static final double PIECE = 8;

    /** What it leaves on the ground: cracks that glow, and cool down until she stands there. */
    static void cracks(Mesh mesh, ClientBeam beam, float age, boolean soft) {
        var clock = beam.clock;
        double left =
                1
                        - Math.clamp(
                                (age - clock.fire()) / Math.max(1, clock.end() - clock.fire()),
                                0,
                                1);
        if (left <= 0) {
            return;
        }
        mesh.begin(BeamTextures.plain, true);
        for (var entry : beam.burning.entrySet()) {
            var cell = entry.getValue().cell();
            // Half its width has passed: it lights up behind the edge, not before it.
            double since = age - clock.column() - cell.first() - 8;
            if (since <= 0) {
                continue;
            }
            float[] squares = beam.cracks.computeIfAbsent(entry.getKey(), key -> crackedIn(cell));
            if (squares.length == 0) {
                continue;
            }
            double cold = Math.min(1, since / 330);
            float[] rgb =
                    cold < 0.25
                            ? blend(WHITE, GOLD, cold * 4)
                            : cold < 0.6
                                    ? blend(GOLD, PINK, (cold - 0.25) / 0.35)
                                    : blend(PINK, VIOLET, (cold - 0.6) / 0.4);
            double light = Math.min(1, since / 10) * (soft ? 0.6 : 0.95) * smooth(left * 4);
            int core = color(rgb, light);
            int edge = color(rgb, light * 0.4);
            double y = cell.y() + 0.035;
            for (int i = 0; i < squares.length; i += 3) {
                double x = cell.x() + squares[i];
                double z = cell.z() + squares[i + 1];
                int shade = squares[i + 2] > 0 ? core : edge;
                double side = 1.0 / BeamFootprint.FINE;
                mesh.vertex(x, y, z, 0, 0, shade);
                mesh.vertex(x, y, z + side, 0, 0, shade);
                mesh.vertex(x + side, y, z + side, 0, 0, shade);
                mesh.vertex(x + side, y, z, 0, 0, shade);
            }
        }
        mesh.end();
    }

    /** The cracked squares of a block top: x and z in it, and 1 in the middle of a crack. */
    private static float[] crackedIn(BeamFootprint.Cell cell) {
        int fine = BeamFootprint.FINE;
        float[] found = new float[fine * fine * 3];
        int n = 0;
        for (int j = 0; j < fine; j++) {
            for (int i = 0; i < fine; i++) {
                double x = (i + 0.5) / fine;
                double z = (j + 0.5) / fine;
                double off = toCrack(cell.x() + x, cell.z() + z);
                if (off < 0.55 && cell.marks(cell.x() + x, cell.z() + z)) {
                    found[n++] = (float) i / fine;
                    found[n++] = (float) j / fine;
                    found[n++] = off < 0.25 ? 1 : 0;
                }
            }
        }
        return Arrays.copyOf(found, n);
    }

    /** How far from a crack: they run where two pieces meet, but not between all of them. */
    private static double toCrack(double x, double z) {
        int cellX = (int) Math.floor(x / PIECE);
        int cellZ = (int) Math.floor(z / PIECE);
        double nearest = Double.MAX_VALUE;
        double second = Double.MAX_VALUE;
        int one = 0;
        int other = 0;
        double apartX = 0;
        double apartZ = 0;
        double nearX = 0;
        double nearZ = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int seed = (cellX + dx) * 7919 + (cellZ + dz) * 104729;
                double px = (cellX + dx + random(seed, 1)) * PIECE;
                double pz = (cellZ + dz + random(seed, 2)) * PIECE;
                double away = (px - x) * (px - x) + (pz - z) * (pz - z);
                if (away < nearest) {
                    second = nearest;
                    other = one;
                    apartX = nearX;
                    apartZ = nearZ;
                    nearest = away;
                    one = seed;
                    nearX = px;
                    nearZ = pz;
                } else if (away < second) {
                    second = away;
                    other = seed;
                    apartX = px;
                    apartZ = pz;
                }
            }
        }
        if (random(one + other, 3) < 0.35) {
            return Double.MAX_VALUE;
        }
        return (second - nearest) / (2 * Math.hypot(apartX - nearX, apartZ - nearZ));
    }

    private static double wrap(double value, double box) {
        return value - Math.floor(value / box + 0.5) * box;
    }

    /**
     * On the marked ground: a pool of light that widens where the column will come down, and what
     * the column lights as it passes. Sheltered ground stays dark in it.
     */
    static void ground(Mesh mesh, ClientBeam beam, float age, boolean soft) {
        var clock = beam.clock;
        float column = age - clock.column();
        double radius = beam.definition.radius();
        Vec3 toward = beam.shape.sky().orElseThrow();
        Vec3 aim = beam.aim(age - beam.age);
        double share = Math.clamp(age / clock.silence(), 0, 1);
        double wide =
                column >= 0
                        ? beam.shape.radiusAt((int) column)
                        : radius * (0.12 + 0.88 * smooth((share - 0.2) / 0.8));
        double light =
                column >= 0
                        ? (soft ? 0.5 : 0.85)
                        : age >= clock.silence()
                                ? 0
                                : 0.4 * smooth((share - 0.2) / 0.4) * (soft ? 0.6 : 1);
        if (light <= 0) {
            return;
        }
        mesh.begin(BeamTextures.plain, true);
        for (GroundPiece piece : beam.warning) {
            var cell = piece.cell();
            double x = cell.x() + 0.5 - aim.x;
            double y = cell.y() + 0.9 - aim.y;
            double z = cell.z() + 0.5 - aim.z;
            double along = x * toward.x + y * toward.y + z * toward.z;
            double out = Math.sqrt(Math.max(0, x * x + y * y + z * z - along * along)) / wide;
            if (out < 1) {
                // In steps, as the rest of her light.
                double step = Math.ceil((1 - out) * 5) / 5;
                float[] rgb = blend(PINK, PALE, step);
                BeamRenderer.fill(mesh, piece, 0.04, 0, color(rgb, light * (0.35 + 0.65 * step)));
            }
        }
        mesh.end();
    }
}
