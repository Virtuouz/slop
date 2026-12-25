package io.github.virtuouz.slop.bosses.sky;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * The cracks of one pane, made from a seed: the same for everyone. It is a square of {@code n} by
 * {@code n} pixels; {@code u} and {@code v} run from -1 to 1 over it, {@code v} downwards. Cracks
 * run out from the middle like spokes and across like rings, and what they enclose are the pieces
 * that fall.
 */
public final class SkyPattern {
    /** A run of pixels in one row, {@code from} to before {@code to}. */
    public record Run(int row, int from, int to) {}

    /**
     * One piece of the pane.
     *
     * @param u middle of it
     * @param falls whether the second blow knocks it out
     * @param delay ticks after the blow until it lets go; some hang on for a while
     * @param fill all its pixels
     * @param edge those at its border
     */
    public record Piece(
            float u, float v, boolean falls, float delay, List<Run> fill, List<Run> edge) {}

    /** How far out the rings are, of 1. */
    private static final float[] RINGS = {0, 0.08F, 0.18F, 0.31F, 0.45F, 0.60F, 0.78F};

    private final int n;
    private final short[] piece;
    private final float[] crackAt;
    private final float[] crackLight;
    private final List<Piece> pieces = new ArrayList<>();

    private record Point(float u, float v) {
        float radius() {
            return (float) Math.sqrt(u * u + v * v);
        }
    }

    public SkyPattern(long seed, int n) {
        this.n = n;
        piece = new short[n * n];
        crackAt = new float[n * n];
        crackLight = new float[n * n];
        Arrays.fill(piece, (short) -1);
        Arrays.fill(crackAt, Float.POSITIVE_INFINITY);
        Random random = new Random(seed);

        int spokes = 9 + random.nextInt(3);
        int rings = RINGS.length;
        double[] angle = new double[spokes];
        for (int i = 0; i < spokes; i++) {
            angle[i] = (i + 0.75 * (random.nextDouble() - 0.5)) * 2 * Math.PI / spokes;
        }
        // Where spokes and rings meet.
        Point[][] joint = new Point[spokes][rings];
        for (int i = 0; i < spokes; i++) {
            joint[i][0] = new Point(0, 0);
            for (int k = 1; k < rings; k++) {
                double r = RINGS[k] * (0.7 + 0.6 * random.nextDouble());
                // Outward from the joint before, or the rings could cross.
                r = Math.max(r, joint[i][k - 1].radius() + 0.035);
                double a = angle[i] + (random.nextDouble() - 0.5) * 0.2;
                joint[i][k] = new Point((float) (r * Math.cos(a)), (float) (r * Math.sin(a)));
            }
        }
        List<List<List<Point>>> out = new ArrayList<>();
        List<List<List<Point>>> across = new ArrayList<>();
        for (int i = 0; i < spokes; i++) {
            out.add(new ArrayList<>());
            across.add(new ArrayList<>());
            for (int k = 0; k + 1 < rings; k++) {
                out.get(i).add(jagged(random, joint[i][k], joint[i][k + 1]));
            }
            for (int k = 0; k < rings; k++) {
                across.get(i).add(jagged(random, joint[i][k], joint[(i + 1) % spokes][k]));
            }
        }

        // The pieces: what is between two spokes and two rings, some cut again from corner to
        // corner.
        List<List<Point>> cuts = new ArrayList<>();
        for (int k = 0; k + 1 < rings; k++) {
            for (int i = 0; i < spokes; i++) {
                int j = (i + 1) % spokes;
                List<Point> inner = across.get(i).get(k);
                List<Point> outer = across.get(i).get(k + 1);
                // Farther out, each half of a piece holds or falls by itself: the edge of the
                // hole is left with teeth.
                if (k >= 3 || k > 0 && random.nextFloat() < 0.25F) {
                    List<Point> cut =
                            random.nextBoolean()
                                    ? jagged(random, joint[i][k], joint[j][k + 1])
                                    : reversed(jagged(random, joint[j][k], joint[i][k + 1]));
                    boolean rising = cut.getFirst().equals(joint[i][k]);
                    cuts.add(cut);
                    if (rising) {
                        add(
                                random,
                                k,
                                falls(random, k),
                                List.of(cut, reversed(out.get(j).get(k)), reversed(inner)));
                        add(
                                random,
                                k,
                                falls(random, k),
                                List.of(out.get(i).get(k), outer, reversed(cut)));
                    } else {
                        // From the outer joint of this spoke to the inner one of the next.
                        add(
                                random,
                                k,
                                falls(random, k),
                                List.of(out.get(i).get(k), cut, reversed(inner)));
                        add(
                                random,
                                k,
                                falls(random, k),
                                List.of(outer, reversed(out.get(j).get(k)), reversed(cut)));
                    }
                } else {
                    add(
                            random,
                            k,
                            falls(random, k),
                            List.of(
                                    out.get(i).get(k),
                                    outer,
                                    reversed(out.get(j).get(k)),
                                    reversed(inner)));
                }
            }
        }
        holdWhatHangsFree();
        findEdges();

        // The bright lines.
        for (int i = 0; i < spokes; i++) {
            for (int k = 0; k + 1 < rings; k++) {
                draw(out.get(i).get(k), k < 3 ? 2 : 1, 1 - 0.13F * k, -1);
            }
            for (int k = 1; k < rings; k++) {
                // The farther out, the fewer of the rings are cracked through.
                if (k < 3 || random.nextFloat() < 1.15F - 0.2F * k) {
                    draw(across.get(i).get(k), 1, 0.95F - 0.13F * k, -1);
                }
            }
            // Runners past the last ring, thinning out.
            Point end = joint[i][rings - 1];
            if (random.nextFloat() < 0.75F) {
                double far = 1.15 + 0.5 * random.nextDouble();
                Point tip = new Point((float) (end.u * far), (float) (end.v * far));
                draw(jagged(random, end, tip), 1, 0.25F, -1);
            }
        }
        for (List<Point> cut : cuts) {
            draw(cut, 1, 0.7F, -1);
        }
        // Hairlines that leave a spoke and end in nothing.
        for (int h = 0; h < spokes * 5; h++) {
            int i = random.nextInt(spokes);
            // Most near the blow, where the glass is crushed.
            int k = 1 + (int) ((rings - 2) * random.nextFloat() * random.nextFloat());
            Point from = joint[i][k];
            double a = Math.atan2(from.v, from.u) + (random.nextBoolean() ? 1 : -1) * 0.6;
            double length = 0.05 + 0.14 * random.nextDouble();
            Point to =
                    new Point(
                            (float) (from.u + length * Math.cos(a)),
                            (float) (from.v + length * Math.sin(a)));
            draw(jagged(random, from, to), 1, 0.45F, from.radius());
        }
    }

    public int size() {
        return n;
    }

    /** The piece at a pixel, or -1. */
    public int pieceAt(int x, int y) {
        return x < 0 || y < 0 || x >= n || y >= n ? -1 : piece[y * n + x];
    }

    public List<Piece> pieces() {
        return pieces;
    }

    /** How far the growing cracks must have come, of 1, for this pixel to crack; or infinity. */
    public float crackAt(int x, int y) {
        return crackAt[y * n + x];
    }

    /** How bright the crack at this pixel is, of 1. */
    public float crackLight(int x, int y) {
        return crackLight[y * n + x];
    }

    private static boolean falls(Random random, int ring) {
        return ring < 3 || random.nextFloat() < (ring == 3 ? 0.8F : ring == 4 ? 0.22F : 0);
    }

    private static List<Point> reversed(List<Point> line) {
        List<Point> back = new ArrayList<>(line);
        java.util.Collections.reverse(back);
        return back;
    }

    /** A line between two points that is bent at random, as glass cracks. */
    private static List<Point> jagged(Random random, Point from, Point to) {
        List<Point> line = new ArrayList<>(List.of(from, to));
        float length = (float) Math.hypot(to.u - from.u, to.v - from.v);
        float bend = length * 0.07F;
        for (int depth = 0; depth < 3; depth++) {
            for (int i = line.size() - 1; i > 0; i--) {
                Point a = line.get(i - 1);
                Point b = line.get(i);
                float d = (float) Math.hypot(b.u - a.u, b.v - a.v);
                if (d == 0) {
                    continue;
                }
                float off = (random.nextFloat() - 0.5F) * 2 * bend;
                line.add(
                        i,
                        new Point(
                                (a.u + b.u) / 2 - (b.v - a.v) / d * off,
                                (a.v + b.v) / 2 + (b.u - a.u) / d * off));
            }
            bend *= 0.5F;
        }
        return line;
    }

    private void add(Random random, int ring, boolean falls, List<List<Point>> sides) {
        List<Point> shape = new ArrayList<>();
        sides.forEach(shape::addAll);
        int id = pieces.size();
        List<Run> fill = new ArrayList<>();
        float sumU = 0;
        float sumV = 0;
        int count = 0;
        List<Float> crossings = new ArrayList<>();
        for (int y = 0; y < n; y++) {
            float v = (y + 0.5F) / n * 2 - 1;
            crossings.clear();
            for (int i = 0; i < shape.size(); i++) {
                Point a = shape.get(i);
                Point b = shape.get((i + 1) % shape.size());
                if (a.v <= v != b.v <= v) {
                    crossings.add(a.u + (v - a.v) / (b.v - a.v) * (b.u - a.u));
                }
            }
            crossings.sort(null);
            for (int i = 0; i + 1 < crossings.size(); i += 2) {
                int from = Math.max(0, Math.round((crossings.get(i) + 1) * n / 2));
                int to = Math.min(n, Math.round((crossings.get(i + 1) + 1) * n / 2));
                // A pixel belongs to one piece only.
                for (int x = from; x < to; x++) {
                    if (piece[y * n + x] >= 0) {
                        continue;
                    }
                    int start = x;
                    while (x < to && piece[y * n + x] < 0) {
                        piece[y * n + x] = (short) id;
                        sumU += (x + 0.5F) / n * 2 - 1;
                        sumV += v;
                        count++;
                        x++;
                    }
                    fill.add(new Run(y, start, x));
                }
            }
        }
        float delay = ring * 1.6F + random.nextFloat() * 4;
        if (ring >= 2 && random.nextFloat() < 0.16F) {
            delay += 25 + random.nextFloat() * 90;
        }
        float u = count == 0 ? 0 : sumU / count;
        float v = count == 0 ? 0 : sumV / count;
        pieces.add(new Piece(u, v, falls, delay, fill, new ArrayList<>()));
    }

    /** Only one hole: a piece that doesn't reach the middle through others that fall stays. */
    private void holdWhatHangsFree() {
        boolean[] reached = new boolean[pieces.size()];
        boolean[] seen = new boolean[n * n];
        ArrayDeque<Integer> next = new ArrayDeque<>();
        next.add(n / 2 * n + n / 2);
        seen[next.peek()] = true;
        while (!next.isEmpty()) {
            int i = next.poll();
            int id = piece[i];
            if (id >= 0) {
                if (!pieces.get(id).falls()) {
                    continue;
                }
                reached[id] = true;
            }
            for (int j : new int[] {i - 1, i + 1, i - n, i + n}) {
                if (j >= 0 && j < n * n && !seen[j] && piece[j] >= 0) {
                    seen[j] = true;
                    next.add(j);
                }
            }
        }
        for (int id = 0; id < pieces.size(); id++) {
            Piece p = pieces.get(id);
            if (p.falls() && !reached[id]) {
                pieces.set(id, new Piece(p.u(), p.v(), false, p.delay(), p.fill(), p.edge()));
            }
        }
    }

    private void findEdges() {
        for (int id = 0; id < pieces.size(); id++) {
            for (Run run : pieces.get(id).fill()) {
                int y = run.row();
                int start = -1;
                for (int x = run.from(); x <= run.to(); x++) {
                    boolean edge =
                            x < run.to()
                                    && (pieceAt(x - 1, y) != id
                                            || pieceAt(x + 1, y) != id
                                            || pieceAt(x, y - 1) != id
                                            || pieceAt(x, y + 1) != id);
                    if (edge && start < 0) {
                        start = x;
                    } else if (!edge && start >= 0) {
                        pieces.get(id).edge().add(new Run(y, start, x));
                        start = -1;
                    }
                }
            }
        }
    }

    /**
     * @param start the growth at which its first point cracks, for a branch; below 0 the distance
     *     from the middle counts for each point
     */
    private void draw(List<Point> line, int width, float light, float start) {
        float walked = 0;
        for (int i = 1; i < line.size(); i++) {
            Point a = line.get(i - 1);
            Point b = line.get(i);
            float length = (float) Math.hypot(b.u - a.u, b.v - a.v);
            int steps = Math.max(1, Math.round(length * n));
            for (int s = 0; s <= steps; s++) {
                float t = (float) s / steps;
                float u = a.u + (b.u - a.u) * t;
                float v = a.v + (b.v - a.v) * t;
                float at =
                        start < 0 ? (float) Math.sqrt(u * u + v * v) : start + walked + length * t;
                int x = (int) ((u + 1) / 2 * n);
                int y = (int) ((v + 1) / 2 * n);
                mark(x, y, at, light);
                if (width > 1) {
                    mark(x + 1, y, at, light * 0.8F);
                }
            }
            walked += length;
        }
    }

    private void mark(int x, int y, float at, float light) {
        if (x < 0 || y < 0 || x >= n || y >= n) {
            return;
        }
        int i = y * n + x;
        crackAt[i] = Math.min(crackAt[i], at);
        crackLight[i] = Math.max(crackLight[i], light);
    }
}
