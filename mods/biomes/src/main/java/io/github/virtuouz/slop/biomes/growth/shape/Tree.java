package io.github.virtuouz.slop.biomes.growth.shape;

import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.data.Thing.Crown;
import io.github.virtuouz.slop.biomes.data.Thing.CrownShape;
import io.github.virtuouz.slop.biomes.data.Thing.RootShape;
import io.github.virtuouz.slop.biomes.data.Thing.Roots;
import io.github.virtuouz.slop.biomes.data.Thing.Trunk;
import io.github.virtuouz.slop.biomes.data.Thing.TrunkShape;
import io.github.virtuouz.slop.biomes.growth.shape.Limbs.Point;
import java.util.ArrayList;
import java.util.List;

/** Trunk, roots and crown. First the wood is drawn as lines, then leaves settle on its ends. */
final class Tree {
    /** The turn from one branch to the next that covers the least of those below. */
    private static final double GOLDEN = 2.39996;

    /** How much wider a thick trunk is right at the ground. */
    private static final double FLARE = 0.3;

    private static final double THICK = 3;

    /** How much of a broken trunk is missing at its very top. */
    private static final double TORN = 0.75;

    private final Cells cells;
    private final Dice dice;
    private final Land land;
    private final Trunk trunk;
    private final Crown crown;
    private final double reach;
    private final Noise noise;

    // The trunk's middle from the foot to the top, one point for each block of height.
    private final List<Point> way = new ArrayList<>();
    // The same for a slim one, in whole blocks, and the column of it that goes to the very top.
    private final List<int[]> stands = new ArrayList<>();
    private int corner;
    private double width;
    private final double grown;

    private Tree(Cells cells, Thing thing, double grown, Dice dice, Land land) {
        this.cells = cells;
        this.dice = dice;
        this.land = land;
        trunk = thing.trunk().orElse(null);
        crown = thing.crown().orElse(null);
        reach = thing.reach();
        this.grown = grown;
        noise = new Noise(dice.seed());
    }

    /** Whether there was room for it. */
    static boolean grow(Cells cells, Thing thing, double grown, Dice dice, Land land) {
        Tree tree = new Tree(cells, thing, grown, dice, land);
        if (tree.trunk == null) {
            if (tree.crown.shape() == CrownShape.WINGS) {
                Wings.lie(cells, tree.crown, dice, land, tree.noise);
            } else {
                tree.cushion();
            }
            return true;
        }
        return switch (tree.trunk.shape()) {
            case FALLEN -> tree.fallen(thing.roots().isPresent());
            case STUMP -> tree.stump(thing.roots().orElse(null));
            case STRAIGHT, CROOKED -> tree.upright(thing.roots().orElse(null));
        };
    }

    private boolean upright(Roots roots) {
        boolean winged = crown != null && crown.shape() == CrownShape.WINGS;
        double size = crown == null ? 0 : winged ? part(crown.size(), 0) : dice.in(crown.size());
        int height =
                winged
                        ? (int) Math.round(part(trunk.height(), dice.between(-0.12, 0.12)))
                        : dice.whole(trunk.height());
        int over =
                crown == null
                        ? 1
                        : (int) Math.ceil(crown.shape() == CrownShape.FLAT ? 3 : size * 0.7 + 1);
        height = Math.min(height, land.above() - over);
        if (height < Math.min(trunk.height().min(), 4)) {
            return false;
        }
        width = winged ? Math.round(part(trunk.width(), 0)) : dice.whole(trunk.width());
        way(height);
        boolean stilts = roots != null && roots.shape() == RootShape.STILTS;
        int lift = stilts ? Math.min(height, Math.clamp(height / 3, 2, 6)) : 0;
        stem(height, lift);
        if (roots != null) {
            if (stilts) {
                stilts(roots, lift);
            } else if (roots.shape() == RootShape.LEGS) {
                legs(roots);
            } else {
                flare(roots);
            }
        }
        if (!stilts) {
            if (trunk.hollow() && width >= 5) {
                door();
            }
            feet();
        }
        if (crown != null) {
            switch (crown.shape()) {
                case ROUND -> round(size);
                case FLAT -> flat(size);
                case RAGGED -> ragged(size);
                case BARE -> bare(size);
                case WINGS -> Wings.spread(cells, crown, dice, way.getLast(), size, noise);
            }
        }
        return true;
    }

    /** All of a winged tree is large or small together. */
    private double part(Thing.Span span, double more) {
        return span.min() + (span.max() - span.min()) * Math.clamp(grown + more, 0, 1);
    }

    /** Even widths have their middle between two blocks. */
    private double middle() {
        return width % 2 == 0 ? 0.5 : 0;
    }

    private void way(int height) {
        double x = middle();
        double z = middle();
        double most = height * trunk.sideways();
        double turn = dice.turn();
        if (trunk.shape() == TrunkShape.STRAIGHT) {
            // A slight bow to one side.
            double far = most * dice.next();
            double bend = dice.between(1.2, 2.2);
            for (int y = 0; y <= height; y++) {
                double t = Math.pow((double) y / height, bend) * far;
                way.add(new Point(x + Math.cos(turn) * t, y, z + Math.sin(turn) * t));
            }
            return;
        }
        // Each stretch goes another way, but the whole has one side it leans to.
        double side = turn;
        double step = 0;
        int left = dice.whole(new Thing.Span(1, 2));
        for (int y = 0; y <= height; y++) {
            way.add(new Point(x, y, z));
            if (left-- <= 0) {
                side = turn + dice.between(-1.9, 1.9);
                step = trunk.sideways() * dice.between(0.5, 1.4);
                left = dice.whole(new Thing.Span(2, 4)) + (int) (width / 3);
            }
            double nx = x + Math.cos(side) * step;
            double nz = z + Math.sin(side) * step;
            if (Math.hypot(nx, nz) <= most) {
                x = nx;
                z = nz;
            }
        }
    }

    /** The trunk's radius at a height, as a share of it. */
    private double radius(double t) {
        double r = width / 2 - (width > 2 ? 0.1 : 0);
        // A stump is only the lowest part of a trunk.
        double whole = trunk.shape() == TrunkShape.STUMP ? t * 0.3 : t;
        double thin = r * (1 - trunk.taper() * whole);
        if (width < THICK) {
            return Math.max(thin, 0.5);
        }
        double y = t * (way.size() - 1);
        return Math.max(0.5, thin * (1 + FLARE * Math.exp(-y / (width * 0.45))));
    }

    private void stem(int height, int lift) {
        boolean hollow = trunk.hollow() && width >= 5;
        double ridges = dice.whole(new Thing.Span(5, 8));
        double phase = dice.turn();
        boolean broken = crown == null;
        double torn = broken ? Math.min(Math.max(2, width * 0.8), height / 2.0) : 0;
        stand();
        for (int y = lift; y <= height; y++) {
            Point p = way.get(y);
            double r = radius((double) y / height);
            if (width <= 2) {
                slim(y, r);
                continue;
            }
            double wall = hollow && (broken || y < height - 3) ? Math.max(0, r - 1.4) : 0;
            double gone = broken ? Math.max(0, (y - height + torn) / torn) * TORN : 0;
            disc(p, y, r, width >= 5 ? 0.07 : 0, ridges, phase, wall, gone);
        }
        if (broken && width <= 2) {
            splinter(height);
        }
    }

    /**
     * One or two blocks wide. Two wide it bends one row at a time, and toward the top it loses one
     * column after the other.
     */
    private void slim(int y, double r) {
        int[] here = stands.get(y);
        if (width < 2) {
            int[] before = stands.get(Math.max(0, y - 1));
            cells.put(here[0], y, here[1], Role.WOOD, Cells.Y);
            cells.put(before[0], y, before[1], Role.WOOD, Cells.Y);
            return;
        }
        int columns = r > 0.84 ? 4 : r > 0.76 ? 3 : r > 0.68 ? 2 : 1;
        for (int i = 0; i < columns; i++) {
            int across = (i ^ corner) & 1;
            int deep = (i ^ corner) >> 1;
            int x = stands.get(Math.max(0, y - deep))[0] + across;
            int z = stands.get(Math.max(0, y - across))[1] + deep;
            cells.put(x, y, z, Role.WOOD, Cells.Y);
        }
    }

    /** Where a slim trunk stands at each height. Never more than one step aside from the last. */
    private void stand() {
        int x = 0;
        int z = 0;
        for (Point p : way) {
            int dx = (int) Math.round(p.x() - middle()) - x;
            int dz = (int) Math.round(p.z() - middle()) - z;
            if (Math.abs(dx) >= Math.abs(dz)) {
                x += Integer.signum(dx);
            } else {
                z += Integer.signum(dz);
            }
            stands.add(new int[] {x, z});
        }
        corner = (int) (dice.next() * 4);
    }

    /** What broke off leaves one splinter that is higher than the rest. */
    private void splinter(int height) {
        for (int[] at : new int[][] {{0, 0}, {1, 0}, {0, 1}, {1, 1}}) {
            int x = stands.get(height)[0] + at[0];
            int z = stands.get(height)[1] + at[1];
            if (cells.role(x, height, z) == Role.WOOD) {
                int longer = dice.whole(new Thing.Span(1, 2));
                for (int i = 1; i <= longer; i++) {
                    cells.add(x, height + i, z, Role.WOOD, Cells.Y);
                }
                return;
            }
        }
    }

    /**
     * @param uneven how deep the furrows of the bark are
     * @param wall up to here it is empty inside
     * @param torn how uneven its upper end is, as blocks that may be missing
     */
    private void disc(
            Point p,
            int y,
            double r,
            double uneven,
            double ridges,
            double phase,
            double wall,
            double torn) {
        double most = r * (1 + uneven);
        for (int x = Limbs.low(p.x(), p.x(), most); x <= Limbs.high(p.x(), p.x(), most); x++) {
            for (int z = Limbs.low(p.z(), p.z(), most); z <= Limbs.high(p.z(), p.z(), most); z++) {
                double far = Math.hypot(x - p.x(), z - p.z());
                double turn = Math.atan2(z - p.z(), x - p.x());
                double edge = r * (1 + uneven * Math.sin(turn * ridges + phase + y * 0.12));
                if (far > edge) {
                    continue;
                }
                if (torn > 0 && noise.at(x * 0.6, 5, z * 0.6) < torn) {
                    continue;
                }
                if (wall > 0 && far <= wall && y >= 0) {
                    cells.put(x, y, z, Role.AIR, 0);
                    if (y == 0) {
                        cells.put(x, -1, z, Role.WOOD, Cells.Y);
                    }
                } else {
                    cells.put(x, y, z, Role.WOOD, Cells.Y);
                }
            }
        }
    }

    /** A gap in the wall and the roots for a player, wider in a thicker trunk. */
    private void door() {
        // Along one of the four sides, or it would be a gap that nobody fits through.
        double side = (int) (dice.next() * 4) * Math.PI / 2;
        double far = reach;
        int wide = Math.max(2, (int) Math.round(width / 3.5));
        double dx = Math.cos(side);
        double dz = Math.sin(side);
        for (double s = 0; s <= far; s += 0.5) {
            for (int i = 0; i < wide; i++) {
                int across = i - (wide - 1) / 2;
                int x = (int) Math.round(middle() + dx * s - dz * across);
                int z = (int) Math.round(middle() + dz * s + dx * across);
                Role floor = cells.role(x, -1, z);
                for (int y = 0; y < (across == 0 ? 2 : 1) + wide; y++) {
                    if (cells.role(x, y, z) != null) {
                        cells.put(x, y, z, Role.AIR, 0);
                        if (floor == null) {
                            cells.put(x, -1, z, Role.WOOD, Cells.Y);
                        }
                    }
                }
            }
        }
    }

    /** The lowest blocks of the trunk go on into the ground. */
    private void feet() {
        int far = (int) Math.ceil(width) + 1;
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                if (cells.role(x, 0, z) == Role.WOOD) {
                    cells.foot(x, 0, z);
                } else if (cells.role(x, -1, z) == Role.WOOD) {
                    cells.foot(x, -1, z);
                }
            }
        }
    }

    /** Roots that leave the trunk above the ground and go into it farther out. */
    private void flare(Roots roots) {
        int count = dice.whole(roots.count());
        double turn = dice.turn();
        double r = radius(0);
        double high = Math.clamp(width * 0.55, 1, 5);
        for (int i = 0; i < count; i++) {
            double side = turn + (i + dice.between(-0.25, 0.25)) * 2 * Math.PI / count;
            double curl = dice.between(-0.12, 0.12);
            double length = dice.in(roots.length());
            double tall = high * dice.between(0.6, 1.1);
            double x = middle() + Math.cos(side) * (r - 0.3);
            double z = middle() + Math.sin(side) * (r - 0.3);
            int bx = (int) Math.round(x);
            int bz = (int) Math.round(z);
            int before = land.at(bx, bz);
            for (double s = 0; s <= length; s += 0.5) {
                int cx = (int) Math.round(x);
                int cz = (int) Math.round(z);
                if (cx != bx && cz != bz) {
                    // Never only by an edge.
                    before = root(cx, bz, side, tall * fall(s, length), before);
                }
                if (before == Land.NONE) {
                    break;
                }
                before = root(cx, cz, side, tall * fall(s, length), before);
                if (before == Land.NONE) {
                    break;
                }
                bx = cx;
                bz = cz;
                side += curl;
                x += Math.cos(side) * 0.5;
                z += Math.sin(side) * 0.5;
            }
        }
    }

    private static double fall(double s, double length) {
        return Math.pow(1 - s / (length + 0.5), 1.6);
    }

    /** Out to a raised knee and down to the ground, thinner toward the end. */
    private void legs(Roots roots) {
        int count = dice.whole(roots.count());
        double turn = dice.turn();
        double thick = Math.max(0.55, width * 0.24);
        for (int i = 0; i < count; i++) {
            double side = turn + (i + dice.between(-0.25, 0.25)) * 2 * Math.PI / count;
            double length = part(roots.length(), dice.between(-0.2, 0.2)) + width / 2;
            int x = (int) Math.round(middle() + Math.cos(side) * length);
            int z = (int) Math.round(middle() + Math.sin(side) * length);
            int here = land.at(x, z);
            if (here == Land.NONE || Math.abs(here + 1) > length) {
                continue;
            }
            Point start = new Point(middle(), Math.max(1, width * 0.4), middle());
            double knee = Math.max(here + 1, 0) + length * dice.between(0.32, 0.42);
            Point high =
                    new Point(
                            middle() + Math.cos(side) * length * 0.5,
                            knee,
                            middle() + Math.sin(side) * length * 0.5);
            Point low = Point.between(high, new Point(x, here, z), 0.5).plus(0, length * 0.08, 0);
            Limbs.draw(cells, start, high, thick, thick * 0.85, Role.ROOT);
            Limbs.draw(cells, high, low, thick * 0.85, thick * 0.7, Role.ROOT);
            Limbs.draw(cells, low, new Point(x, here, z), thick * 0.7, 0.5, Role.ROOT);
            cells.foot(x, here, z);
        }
    }

    /** One column of a root. Says how high the ground is there, or none if it can't go there. */
    private int root(int x, int z, double side, double tall, int before) {
        int here = land.at(x, z);
        if (here == Land.NONE || Math.abs(here - before) > 2) {
            return Land.NONE;
        }
        int axis = Math.abs(Math.cos(side)) > Math.abs(Math.sin(side)) ? Cells.X : Cells.Z;
        int top = Math.min(here + (int) Math.round(tall), 6);
        for (int y = here; y <= top; y++) {
            if (cells.role(x, y, z) == null) {
                cells.put(x, y, z, Role.ROOT, (y == top ? axis : Cells.Y) | Cells.BARK);
            }
        }
        return here;
    }

    /** Roots that hold the trunk above the ground. */
    private void stilts(Roots roots, int lift) {
        int count = Math.max(3, dice.whole(roots.count()));
        double turn = dice.turn();
        Point top = way.get(lift);
        for (int i = 0; i < count; i++) {
            double side = turn + (i + dice.between(-0.25, 0.25)) * 2 * Math.PI / count;
            double length = dice.in(roots.length()) + width / 2;
            Point start = top.plus(0, dice.between(0, 1.5), 0);
            int x = (int) Math.round(middle() + Math.cos(side) * length);
            int z = (int) Math.round(middle() + Math.sin(side) * length);
            int here = land.at(x, z);
            if (here == Land.NONE || Math.abs(here + 1) > lift) {
                // Straight down instead.
                x = (int) Math.round(top.x());
                z = (int) Math.round(top.z());
                here = land.at(x, z);
                if (here == Land.NONE) {
                    continue;
                }
            }
            Point knee =
                    new Point(
                            top.x() + (x - top.x()) * 0.75,
                            start.y() * dice.between(0.6, 0.85),
                            top.z() + (z - top.z()) * 0.75);
            Limbs.draw(cells, start, knee, 0.5, 0.5, Role.ROOT);
            Limbs.draw(cells, knee, new Point(x, here, z), 0.5, 0.5, Role.ROOT);
            cells.foot(x, here, z);
        }
    }

    private Point at(double t) {
        double y = Math.clamp(t, 0, 1) * (way.size() - 1);
        int low = Math.min((int) y, way.size() - 2);
        return Point.between(way.get(low), way.get(low + 1), y - low);
    }

    /** A branch in two pieces, first out and then up. Returns its end. */
    private Point branch(Point from, double side, double out, double up, double thick) {
        return branch(from, side, out, up, thick, 0.3);
    }

    /**
     * @param first how much of its rise is in the first piece
     */
    private Point branch(
            Point from, double side, double out, double up, double thick, double first) {
        Point knee =
                from.plus(Math.cos(side) * out * 0.55, up * first, Math.sin(side) * out * 0.55);
        double turn = side + dice.between(-0.35, 0.35);
        Point end =
                knee.plus(
                        Math.cos(turn) * out * 0.45, up * (1 - first), Math.sin(turn) * out * 0.45);
        Limbs.draw(cells, from, knee, thick, thick * 0.8, Role.WOOD);
        Limbs.draw(cells, knee, end, thick * 0.8, thick * 0.5, Role.WOOD);
        return end;
    }

    /** How thick a branch is where it leaves the trunk. */
    private double limb(double t) {
        return width < THICK ? 0.5 : Math.max(0.5, radius(t) * 0.55);
    }

    /** Clouds of leaves on the ends of branches, one above all of them. */
    private void round(double size) {
        Point top = way.getLast();
        if (size < 2.5) {
            cloud(top, size, size * 0.9, size * 0.8);
            return;
        }
        int count = Math.clamp(Math.round(size * 0.9), 3, 9);
        double turn = dice.turn();
        double from = Math.min(crown.from(), 0.9);
        for (int i = 0; i < count; i++) {
            double along = (i + dice.between(0.1, 0.9)) / count;
            double t = from + (0.97 - from) * along;
            // The widest a bit below the middle.
            double out = size * (0.72 - 0.42 * along * along) * dice.between(0.8, 1.1);
            // It leaves the trunk well below and climbs into its leaves.
            double rise = out * dice.between(0.9, 1.2);
            double end = t * (way.size() - 1) + out * dice.between(0.1, 0.5);
            double start = Math.max(end - rise, (way.size() - 1) * 0.3);
            Point tip =
                    branch(
                            at(start / (way.size() - 1)),
                            turn + i * GOLDEN + dice.between(-0.3, 0.3),
                            out,
                            end - start,
                            limb(t) * 0.8,
                            0.5);
            double r = Math.min(size * dice.between(0.4, 0.55), size * 1.2 - out);
            cloud(tip, r, r * 0.75, r * 0.4);
        }
        double r = size * dice.between(0.5, 0.62);
        cloud(top.plus(0, r * 0.2, 0), r, r * 0.85, r * 0.5);
    }

    /** Thin roofs of leaves, most of them at about the same height. */
    private void flat(double size) {
        Point top = way.getLast();
        int count = Math.clamp(Math.round(size * 0.6) + 1, 3, 8);
        double turn = dice.turn();
        double from = Math.max(crown.from(), 0.45);
        for (int i = 0; i < count; i++) {
            boolean low = i % 3 == 2 && from < 0.8;
            double t = low ? dice.between(from, 0.8) : dice.between(0.88, 1);
            Point start = at(t);
            double side = turn + i * 2 * Math.PI / count + dice.between(-0.25, 0.25);
            double out = size * dice.between(low ? 0.35 : 0.5, low ? 0.6 : 0.78);
            double up = low ? dice.between(0, 1.5) : top.y() - start.y() + dice.between(-0.6, 1.4);
            Point end = branch(start, side, out, up, limb(t));
            double r = Math.min(size * dice.between(0.38, 0.5), size * 1.2 - out);
            roof(end, r);
            if (size > 7 && !low) {
                // A wide roof has gaps that a twig can fill.
                double fork = side + (dice.chance(0.5) ? 0.75 : -0.75);
                Point half = Point.between(start, end, 0.6);
                Point twig = branch(half, fork, out * 0.5, dice.between(0.4, 1.6), 0.5);
                roof(twig, size * dice.between(0.28, 0.38));
            }
        }
        roof(top.plus(0, 1, 0), size * dice.between(0.4, 0.5));
    }

    /** A needle tree that wind and frost have been at. */
    private void ragged(double size) {
        Point top = way.getLast();
        int high = way.size() - 1;
        int first = Math.max(1, (int) (high * crown.from() * 0.7));
        double wind = dice.turn();
        int y = first;
        while (y <= high) {
            double t = (double) (y - first) / Math.max(1, high - first);
            double wide = size * Math.pow(1 - t, 0.75) + 0.6;
            int count = Math.clamp(Math.round(wide * 1.6) + 1, 2, 8);
            double turn = dice.turn();
            for (int i = 0; i < count; i++) {
                double side = turn + (i + dice.between(-0.3, 0.3)) * 2 * Math.PI / count;
                double sheltered = 0.8 + 0.3 * Math.cos(side - wind);
                if (dice.chance((1 - crown.full()) * 0.6)) {
                    continue;
                }
                bough(way.get(y), side, wide * sheltered * dice.between(0.55, 1.15));
            }
            y += dice.whole(new Thing.Span(1, 2)) + (wide > 3 ? 1 : 0);
        }
        int tip = Math.max(1, (int) (size * 0.4));
        for (int i = 0; i <= tip; i++) {
            leaf(top.plus(0, i + 1, 0));
            if (i < tip / 2 + 1) {
                for (int k = 0; k < 4; k++) {
                    leaf(top.plus(Math.cos(k * Math.PI / 2), i, Math.sin(k * Math.PI / 2)));
                }
            }
        }
    }

    /** Hangs down toward its end, and gets thinner. */
    private void bough(Point from, double side, double length) {
        double dx = Math.cos(side);
        double dz = Math.sin(side);
        double hang = dice.between(0.2, 0.5);
        double start = radius(from.y() / (way.size() - 1));
        double wood = length > 3.5 ? length * 0.6 : 0;
        for (double s = 0; s <= length + 0.01; s += 0.5) {
            double x = from.x() + dx * (start + s);
            double z = from.z() + dz * (start + s);
            double y = from.y() + 0.4 - s * hang;
            Point here = new Point(x, y, z);
            if (s <= wood) {
                Limbs.draw(cells, s == 0 ? from : here, here, 0.5, 0.5, Role.WOOD);
            }
            double half = (1 - s / (length + 1)) * Math.min(1.6, length * 0.45);
            for (double w = -half; w <= half; w += 0.5) {
                leaf(new Point(x - dz * w, y, z + dx * w));
            }
            if (s < length * 0.7) {
                leaf(here.plus(0, 1, 0));
            }
        }
    }

    /** Long branches that fork and reach up at their ends, without a leaf. */
    private void bare(double size) {
        int count = Math.clamp(Math.round(size * 0.4) + 1, 3, 6);
        double turn = dice.turn();
        double from = Math.min(crown.from(), 0.9);
        for (int i = 0; i < count; i++) {
            double t = from + (0.95 - from) * (i + dice.next()) / count;
            double length = size * dice.between(0.9, 1.3) * (1.15 - 0.3 * t);
            fork(at(t), turn + i * GOLDEN, dice.between(0.15, 0.6), length, limb(t), 2);
        }
        fork(way.getLast(), turn + 1, 1.1, size * 0.8, limb(1), 2);
    }

    private void fork(Point from, double side, double up, double length, double thick, int left) {
        double here = left == 0 ? length : length * dice.between(0.4, 0.55);
        double out = Math.cos(up) * here;
        Point end = from.plus(Math.cos(side) * out, Math.sin(up) * here, Math.sin(side) * out);
        Limbs.draw(cells, from, end, thick, thick * 0.7, Role.WOOD);
        double rest = length - here;
        if (left > 0 && rest > 1.5) {
            double spread = dice.between(0.35, 0.65);
            double thin = thick * 0.65;
            fork(end, side + spread, up + dice.between(0.1, 0.5), rest, thin, left - 1);
            fork(end, side - spread, up + dice.between(-0.4, 0.2), rest * 0.85, thin, left - 1);
        }
    }

    private void roof(Point p, double r) {
        cloud(p, r, Math.clamp(r * 0.3, 0.8, 2.2), r > 3 ? 0.4 : 0);
    }

    /**
     * Leaves with a round top and a flatter underside. Twigs reach into it, so that all of it lives
     * from wood.
     */
    private void cloud(Point p, double r, double up, double down) {
        int px = (int) Math.round(p.x());
        int py = (int) Math.round(p.y());
        int pz = (int) Math.round(p.z());
        double most = r * 1.15;
        double gaps = (1 - crown.full()) * 0.8;
        for (int x = (int) -most; x <= most; x++) {
            for (int z = (int) -most; z <= most; z++) {
                double wave = noise.at((px + x) * 0.31, 40 + py * 0.2, (pz + z) * 0.31);
                double far = Math.hypot(x, z) / (r * (0.85 + 0.3 * wave) + 0.3);
                if (far > 1) {
                    continue;
                }
                double dome = Math.sqrt(1 - far * far);
                int top = (int) Math.round(up * dome + (wave - 0.5) * 0.8);
                int bottom = (int) Math.round(-down * dome);
                for (int y = bottom; y <= top; y++) {
                    double hole =
                            noise.at((px + x) * 0.55, (py + y) * 0.8, (pz + z) * 0.55)
                                    // The edge is looser than the inside.
                                    + (far > 0.8 ? -0.15 : 0.12);
                    if (hole >= gaps) {
                        leaf(px + x, py + y, pz + z);
                    }
                }
            }
        }
        if (r > Cells.LEAF_FAR - 1.5) {
            int count = (int) Math.round(r * 0.8);
            double turn = dice.turn();
            for (int i = 0; i < count; i++) {
                double side = turn + i * 2 * Math.PI / count;
                double out = r - 3.5;
                Limbs.draw(
                        cells,
                        p,
                        p.plus(Math.cos(side) * out, Math.min(up * 0.4, 1), Math.sin(side) * out),
                        0.5,
                        0.5,
                        Role.WOOD);
            }
        }
    }

    private void leaf(Point p) {
        leaf((int) Math.round(p.x()), (int) Math.round(p.y()), (int) Math.round(p.z()));
    }

    private void leaf(int x, int y, int z) {
        if (Math.hypot(x, z) <= reach && y < land.above()) {
            cells.add(x, y, z, Role.LEAF, 0);
        }
    }

    /** A crown that lies on the ground: a bush, or a cushion as wide as a house. */
    private void cushion() {
        double size = dice.in(crown.size());
        double longer = dice.between(0.85, 1.2);
        double turn = dice.turn();
        double high = Math.min(size * dice.between(0.5, 0.75), land.above() - 1.0);
        double gaps = (1 - crown.full()) * 0.7;
        int far = (int) (size * 1.3);
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                double u = (x * Math.cos(turn) + z * Math.sin(turn)) / longer;
                double v = (z * Math.cos(turn) - x * Math.sin(turn)) * longer;
                double wave = noise.at(x * 0.35, 0, z * 0.35);
                double rim = Math.hypot(u, v) / (size * (0.8 + 0.25 * wave) + 0.4);
                int here = land.at(x, z);
                if (rim > 1 || here == Land.NONE || Math.abs(here + 1) > size * 0.6 + 1) {
                    continue;
                }
                double dome = Math.sqrt(1 - rim * rim);
                int top = (int) Math.round(high * dome + (wave - 0.5) * 1.2 - 0.6);
                if (crown.layers().isPresent()) {
                    top = here + Math.clamp(top + 1, 1, crown.layers().get());
                }
                for (int y = here + 1; y <= top; y++) {
                    if (noise.at(x * 0.6, y * 0.8, z * 0.6) + (y < top ? 1 : 0) >= gaps) {
                        cells.add(x, y, z, Role.LEAF, 0);
                    }
                }
            }
        }
    }

    private boolean stump(Roots roots) {
        width = dice.whole(trunk.width());
        int height = Math.min(dice.whole(trunk.height()), land.above() - 1);
        if (height < 1) {
            return false;
        }
        for (int y = 0; y <= height; y++) {
            way.add(new Point(middle(), y, middle()));
        }
        if (width <= 2) {
            stand();
            for (int y = 0; y < height; y++) {
                slim(y, width / 2);
            }
            if (width == 2 && height > 1) {
                // One corner has splintered.
                cells.remove(dice.chance(0.5) ? 1 : 0, height - 1, dice.chance(0.5) ? 1 : 0);
            }
        } else {
            boolean hollow = trunk.hollow() && width >= 5;
            double ridges = dice.whole(new Thing.Span(5, 8));
            double phase = dice.turn();
            int torn = Math.max(1, (int) Math.round(height * 0.45));
            for (int y = 0; y < height; y++) {
                double r = radius((double) y / height);
                double part = (double) (y - (height - torn)) / torn;
                disc(
                        way.get(y),
                        y,
                        r,
                        0.07,
                        ridges,
                        phase,
                        hollow ? r - 1.4 : 0,
                        Math.max(0, part) * TORN);
            }
        }
        if (roots != null) {
            flare(roots);
        }
        if (trunk.hollow() && width >= 5) {
            door();
        }
        feet();
        return true;
    }

    /** Lies on the ground as it is, resting on its highest points. */
    private boolean fallen(boolean plate) {
        width = dice.whole(trunk.width());
        int length = dice.whole(trunk.height());
        double r = Math.max(0.5, width / 2 - (width > 2 ? 0.1 : 0));
        double side = Math.floor(dice.next() * 4) * Math.PI / 2 + dice.between(-0.2, 0.2);
        double dx = Math.cos(side);
        double dz = Math.sin(side);
        double half = length / 2.0;
        int[] below = new int[length + 1];
        for (int i = 0; i <= length; i++) {
            below[i] =
                    land.at((int) Math.round(dx * (i - half)), (int) Math.round(dz * (i - half)));
            if (below[i] == Land.NONE) {
                return false;
            }
        }
        int ends = Math.min(2, length);
        double a = Math.max(below[0], below[ends]);
        double b = Math.max(below[length], below[length - ends]);
        double lift = 0;
        for (int i = 0; i <= length; i++) {
            lift = Math.max(lift, below[i] - (a + (b - a) * i / length));
        }
        if (Math.abs(a - b) > length * 0.4 || lift > 1.5 + r * 0.5) {
            return false;
        }
        // A thick one has sunk in a bit.
        double low = r - (width > 2 ? r * 0.3 : 0) + 0.5;
        Point from = new Point(-dx * half + middle(), a + lift + low, -dz * half + middle());
        Point to = new Point(dx * half + middle(), b + lift + low, dz * half + middle());
        if (Math.max(from.y(), to.y()) + r + 1 >= land.above()) {
            return false;
        }
        lying(from, to, r);
        if (plate && width > 1) {
            plate(from, dx, dz, r);
        }
        int stubs = length / 6;
        for (int i = 0; i < stubs; i++) {
            Point p = Point.between(from, to, dice.between(0.35, 0.9));
            double out = r + dice.between(0.8, 2.2);
            double up = dice.between(0.5, 2.6);
            Limbs.draw(
                    cells,
                    p,
                    p.plus(-dz * Math.cos(up) * out, Math.sin(up) * out, dx * Math.cos(up) * out),
                    0.5,
                    0.5,
                    Role.WOOD);
        }
        return true;
    }

    private void lying(Point from, Point to, double r) {
        boolean hollow = trunk.hollow() && width >= 4;
        double length = from.far(to);
        int axis = Math.abs(to.x() - from.x()) > Math.abs(to.z() - from.z()) ? Cells.X : Cells.Z;
        if (width <= 2) {
            for (int i = 0; i < width; i++) {
                for (int k = 0; k < width; k++) {
                    double shift = i - middle();
                    Point by = axis == Cells.X ? new Point(0, 0, shift) : new Point(shift, 0, 0);
                    Point a = from.plus(by.x(), k - middle(), by.z());
                    Point b = to.plus(by.x(), k - middle(), by.z());
                    Limbs.log(cells, a, b);
                }
            }
            return;
        }
        double ux = (to.x() - from.x()) / length;
        double uy = (to.y() - from.y()) / length;
        double uz = (to.z() - from.z()) / length;
        double most = r + 1;
        // A hollow one has broken in from above, so that one sees into it and can climb out.
        Point hole = Point.between(from, to, dice.between(0.35, 0.65)).plus(0, r, 0);
        for (int x = Limbs.low(from.x(), to.x(), most);
                x <= Limbs.high(from.x(), to.x(), most);
                x++) {
            for (int z = Limbs.low(from.z(), to.z(), most);
                    z <= Limbs.high(from.z(), to.z(), most);
                    z++) {
                for (int y = Limbs.low(from.y(), to.y(), most);
                        y <= Limbs.high(from.y(), to.y(), most);
                        y++) {
                    double ex = x - from.x();
                    double ey = y - from.y();
                    double ez = z - from.z();
                    double s = ex * ux + ey * uy + ez * uz;
                    double far = Math.sqrt(Math.max(0, ex * ex + ey * ey + ez * ez - s * s));
                    double thin = r * (1 - trunk.taper() * 0.6 * s / length);
                    double torn = noise.at(x * 0.7, y * 0.7, z * 0.7) * 2.5;
                    if (far > thin || s < torn * 0.4 || s > length - torn) {
                        continue;
                    }
                    boolean open = far < thin - 1.2 || hole.far(new Point(x, y, z)) < r * 0.75;
                    if (hollow && open) {
                        cells.put(x, y, z, Role.AIR, 0);
                    } else {
                        cells.put(x, y, z, Role.WOOD, axis);
                    }
                }
            }
        }
    }

    /** The roots that came out of the ground with it. */
    private void plate(Point at, double dx, double dz, double r) {
        int count = 5 + (int) r;
        double turn = dice.turn();
        for (int i = 0; i < count; i++) {
            double side = turn + (i + dice.between(-0.3, 0.3)) * 2 * Math.PI / count;
            double out = r + dice.between(0.8, 1.6 + r * 0.4);
            Point end =
                    at.plus(
                            -dz * Math.cos(side) * out - dx * 0.8,
                            Math.sin(side) * out,
                            dx * Math.cos(side) * out - dz * 0.8);
            Limbs.draw(cells, at, end, r * 0.3, 0.5, Role.ROOT);
        }
    }
}
