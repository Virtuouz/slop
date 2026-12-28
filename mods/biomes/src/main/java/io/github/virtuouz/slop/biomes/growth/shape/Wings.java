package io.github.virtuouz.slop.biomes.growth.shape;

import io.github.virtuouz.slop.biomes.data.Thing.Crown;
import io.github.virtuouz.slop.biomes.growth.shape.Limbs.Point;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import java.util.ArrayList;
import java.util.List;

/** A crown like a butterfly that never flew off: a body, two feelers and four wings with eyes. */
final class Wings {
    /** The length of a fore wing that all other measures are for. */
    private static final double USUAL = 14.5;

    private static final double HIND = 0.72;

    /** Points on a wing for each block. More than one, so that it has no holes. */
    private static final double DENSE = 2.4;

    /** How much narrower an eye is that is half shut. */
    private static final double LID = 2.2;

    /** Wings of a few seasons ago lie no higher above the ground than this. */
    private static final int HOLLOW = 5;

    /**
     * @param axis its middle, as an angle from straight out toward the head
     * @param width half its angle
     * @param eye how far out its eye is, as a share of the length
     * @param round how large that is
     */
    private record Wing(
            double length,
            double axis,
            double width,
            double eye,
            double round,
            double scallop,
            Gaze gaze) {
        static Wing fore(double size, Gaze gaze) {
            return new Wing(size, 0.5, 0.62, 0.64, size * 2.9 / USUAL, 0.05, gaze);
        }

        static Wing hind(double size, Gaze gaze) {
            return new Wing(size * HIND, -0.72, 0.72, 0.62, size * 2.2 / USUAL, 0.09, gaze);
        }
    }

    private record Gaze(boolean shut, boolean blind) {
        static Gaze of(Crown crown, Dice dice) {
            double shut = crown.wings().shut();
            double blind = crown.wings().blind();
            return new Gaze(
                    shut > 0 && dice.chance(shut), blind > 0 && dice.chance(blind));
        }
    }

    private interface Spot {
        void at(double out, double along, Paint paint);
    }

    private Wings() {}

    static void spread(Cells cells, Crown crown, Dice dice, Point top, double size, Noise noise) {
        double s = size / USUAL;
        double turn = dice.turn();
        double outX = Math.cos(turn);
        double outZ = Math.sin(turn);
        double alongX = -outZ;
        double alongZ = outX;
        List<Point> body = body(cells, top, alongX, alongZ, s);
        Point head = body.getLast();
        double lift = dice.in(crown.wings().lift());
        double sag = lift * dice.between(0.25, 0.75);
        for (int side = -1; side <= 1; side += 2) {
            feeler(cells, head, outX * side, outZ * side, alongX, alongZ, s);
            Wing hind = Wing.hind(size, Gaze.of(crown, dice));
            Wing fore = Wing.fore(size, Gaze.of(crown, dice));
            Point root = top.plus(0, 1.4, 0);
            wing(
                    cells,
                    hind,
                    root.plus(alongX * -1.5 * s, 0, alongZ * -1.5 * s),
                    new double[] {outX * side, outZ * side, alongX, alongZ},
                    lift * 0.75,
                    sag,
                    noise);
            wing(
                    cells,
                    fore,
                    root.plus(alongX * 1.2 * s, 0, alongZ * 1.2 * s),
                    new double[] {outX * side, outZ * side, alongX, alongZ},
                    lift,
                    sag,
                    noise);
        }
    }

    /** Lies along the top of the trunk. Every few blocks it has a band. */
    private static List<Point> body(
            Cells cells, Point top, double alongX, double alongZ, double s) {
        List<Point> points = new ArrayList<>();
        for (int i = 0; i < 18; i++) {
            double far = (i - 9) * 0.55 * s;
            double bent = (i - 10) / 9.0;
            points.add(top.plus(alongX * far, 1.2 - bent * bent * 1.6, alongZ * far));
        }
        for (int i = 1; i < points.size(); i++) {
            Limbs.draw(
                    cells,
                    points.get(i - 1),
                    points.get(i),
                    thick((i - 1) / 17.0, s),
                    thick(i / 17.0, s),
                    Role.WOOD);
        }
        int far = (int) Math.ceil(6 * s) + 1;
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                int blockX = (int) Math.round(top.x()) + x;
                int blockZ = (int) Math.round(top.z()) + z;
                double along =
                        (blockX - top.x()) * alongX + (blockZ - top.z()) * alongZ;
                double aside =
                        (blockX - top.x()) * alongZ - (blockZ - top.z()) * alongX;
                int band = (int) Math.floor((along / (0.55 * s) + 9) / 17 * 14);
                if (Math.floorMod(band, 3) != 0 || Math.abs(aside) > 2 * s + 1) {
                    continue;
                }
                for (int y = (int) top.y() - 1; y <= top.y() + 4 * s; y++) {
                    if (cells.role(blockX, y, blockZ) == Role.WOOD) {
                        cells.number(blockX, y, blockZ, Paint.BAND.ordinal());
                    }
                }
            }
        }
        return points;
    }

    private static double thick(double t, double s) {
        // The last fifth is the head.
        return t < 0.8 ? 0.7 + s * Math.sin(Math.PI * Math.min(1, t * 1.15 + 0.05)) : 1.2 * s;
    }

    private static void feeler(
            Cells cells,
            Point head,
            double outX,
            double outZ,
            double alongX,
            double alongZ,
            double s) {
        Point middle =
                head.plus(
                        (alongX * 3 + outX * 1.6) * s, 3 * s, (alongZ * 3 + outZ * 1.6) * s);
        Point end =
                head.plus((alongX * 6 + outX * 4) * s, 4.5 * s, (alongZ * 6 + outZ * 4) * s);
        Limbs.draw(cells, head, middle, 0.5, 0.5, Role.WOOD);
        Limbs.draw(cells, middle, end, 0.5, 0.5, Role.WOOD);
        cells.number(
                (int) Math.round(end.x()),
                (int) Math.round(end.y()),
                (int) Math.round(end.z()),
                Paint.TIP.ordinal());
    }

    /**
     * @param ways outward and toward the head, each as x and z
     */
    private static void wing(
            Cells cells,
            Wing wing,
            Point root,
            double[] ways,
            double lift,
            double sag,
            Noise noise) {
        Int2IntLinkedOpenHashMap skin = new Int2IntLinkedOpenHashMap();
        each(
                wing,
                noise,
                (out, along, paint) -> {
                    int x = (int) Math.round(root.x() + ways[0] * out + ways[2] * along);
                    int z = (int) Math.round(root.z() + ways[1] * out + ways[3] * along);
                    double y = root.y() + out * lift - sag * out * out / wing.length;
                    skin.put(Cells.at(x, (int) Math.round(y), z), paint.ordinal());
                    // No holes where it rises steeply.
                    skin.putIfAbsent(
                            Cells.at(x, (int) Math.round(y - lift * 0.45), z), paint.ordinal());
                });
        for (Int2IntMap.Entry entry : skin.int2IntEntrySet()) {
            int at = entry.getIntKey();
            cells.paint(Cells.x(at), Cells.y(at), Cells.z(at), Paint.of(entry.getIntValue()));
        }
    }

    /** One that fell long ago. It bridges what is steep, so that one can walk over it. */
    static void lie(Cells cells, Crown crown, Dice dice, Land land, Noise noise) {
        double size = dice.in(crown.size());
        boolean front = dice.chance(0.5);
        Gaze gaze = Gaze.of(crown, dice);
        Wing wing = front ? Wing.fore(size, gaze) : Wing.hind(size / HIND, gaze);
        double turn = dice.turn();
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        // It lies around its foot and doesn't begin there.
        double midX = Math.cos(wing.axis) * wing.length * 0.55;
        double midZ = Math.sin(wing.axis) * wing.length * 0.55;
        Int2IntLinkedOpenHashMap skin = new Int2IntLinkedOpenHashMap();
        each(
                wing,
                noise,
                (out, along, paint) -> {
                    double a = out - midX;
                    double b = along - midZ;
                    int x = (int) Math.round(a * cos - b * sin);
                    int z = (int) Math.round(a * sin + b * cos);
                    if (land.at(x, z) != Land.NONE) {
                        skin.put(Cells.at(x, 0, z), paint.ordinal());
                    }
                });
        for (Int2IntMap.Entry entry : skin.int2IntEntrySet()) {
            int x = Cells.x(entry.getIntKey());
            int z = Cells.z(entry.getIntKey());
            int here = land.at(x, z);
            int high = here + 1;
            for (int dx = -HOLLOW; dx <= HOLLOW; dx++) {
                for (int dz = -HOLLOW; dz <= HOLLOW; dz++) {
                    if (skin.containsKey(Cells.at(x + dx, 0, z + dz))) {
                        int less = Math.abs(dx) + Math.abs(dz);
                        high = Math.max(high, land.at(x + dx, z + dz) + 1 - less);
                    }
                }
            }
            if (high - here <= HOLLOW) {
                cells.paint(x, high, z, Paint.of(entry.getIntValue()));
            }
        }
    }

    /** All points of a wing, from its root, with what is there. */
    private static void each(Wing wing, Noise noise, Spot spot) {
        int steps = (int) (wing.length * 2.6);
        for (int i = 0; i <= steps; i++) {
            for (int j = -steps; j <= steps; j++) {
                double a = i / DENSE;
                double b = j / DENSE;
                double r = Math.hypot(a, b);
                double turn = (Math.atan2(b, a) - wing.axis) / wing.width;
                if (Math.abs(turn) >= 1) {
                    continue;
                }
                double edge =
                        wing.length
                                * Math.pow(1 - Math.pow(Math.abs(turn), 2.6), 0.55)
                                * (1 + wing.scallop * Math.cos(turn * 13));
                if (r <= edge) {
                    spot.at(a, b, paint(wing, r / edge, turn, r, noise));
                }
            }
        }
    }

    /**
     * @param out from 0 at the root to 1 at the edge
     * @param turn from -1 to 1 across
     * @param r blocks from the root
     */
    private static Paint paint(Wing wing, double out, double turn, double r, Noise noise) {
        double ex = (out - wing.eye) * wing.length;
        double ey = turn * wing.length * wing.eye * 0.62;
        double eye = Math.hypot(ex, ey) / wing.round;
        if (eye < 1) {
            double open = wing.gaze.shut ? Math.hypot(ex, ey * LID) / wing.round : eye;
            if (open >= 1) {
                return Paint.VEIN;
            }
            if (open < 0.34 || open >= 0.78) {
                return Paint.PUPIL;
            }
            return wing.gaze.blind ? Paint.BLIND : open < 0.62 ? Paint.GLOW : Paint.IRIS;
        }
        if (out > 0.91) {
            return Paint.RIM;
        }
        double vein = Math.abs(part(turn * 2.5) - 0.5);
        if (r > 2 && vein > 0.5 - 0.9 / Math.max(3, r)) {
            return Paint.VEIN;
        }
        double wave = noise.at(r * 0.4, turn * 6);
        return out > 0.8 + 0.08 * wave ? Paint.BORDER : Paint.MEMBRANE;
    }

    private static double part(double value) {
        return value - Math.floor(value);
    }
}
