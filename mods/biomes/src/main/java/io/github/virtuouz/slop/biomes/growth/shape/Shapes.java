package io.github.virtuouz.slop.biomes.growth.shape;

import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.data.Thing.Cocoon;
import io.github.virtuouz.slop.biomes.data.Thing.Cover;
import io.github.virtuouz.slop.biomes.data.Thing.From;
import io.github.virtuouz.slop.biomes.data.Thing.Hanging;
import io.github.virtuouz.slop.biomes.data.Thing.Mix;
import io.github.virtuouz.slop.biomes.data.Thing.Patch;
import io.github.virtuouz.slop.biomes.data.Thing.Piece;
import io.github.virtuouz.slop.biomes.data.Thing.Pool;
import io.github.virtuouz.slop.biomes.data.Thing.Ring;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Makes a thing out of what its file says. The same dice and land always give the same. */
public final class Shapes {
    /** Vines hold on to the side of a block, everything else hangs under one. */
    private static final String VINE = "minecraft:vine";

    // The sides a vine can hold on to, in the order of the game's directions from the south.
    private static final int[] SIDE_X = {0, -1, 0, 1};
    private static final int[] SIDE_Z = {1, 0, -1, 0};

    /** Strands leave a player room to walk. */
    private static final int HEAD = 3;

    /** The land around a pool slopes down to it over so many blocks. */
    private static final int BANK = 4;

    private Shapes() {}

    /** Null if it doesn't fit there. */
    public static @Nullable Cells make(Thing thing, long seed, Land land) {
        Dice dice = new Dice(seed);
        Cells cells = new Cells(thing.reach(), land.above());
        boolean fits = true;
        if (thing.rock().isPresent()) {
            fits = Rocks.raise(cells, thing.rock().get(), dice, land);
        } else if (thing.pool().isPresent()) {
            fits = pool(cells, thing.pool().get(), dice, land);
        } else if (thing.patch().isPresent()) {
            patch(cells, thing.patch().get(), dice, land);
        } else if (thing.piece().isPresent()) {
            fits = piece(cells, thing.piece().get(), dice, land);
        } else if (thing.stands()) {
            fits = Tree.grow(cells, thing, grown(seed), dice, land);
        }
        if (!fits) {
            return null;
        }
        // Patches have only plants placed directly on the ground.
        if (thing.patch().isEmpty()) {
            cells.settle(land);
        }
        thing.hanging().ifPresent(hanging -> hang(cells, hanging, dice, land));
        thing.cover().ifPresent(cover -> cover(cells, cover, dice, land));
        if (cells.size() > 0) {
            thing.ring().ifPresent(ring -> ring(cells, ring, grown(seed), dice, land));
        }
        return cells.size() == 0 ? null : cells;
    }

    /** How large a thing is among its kind, for shapes whose parts have to fit each other. */
    private static double grown(long seed) {
        return Dice.fraction(Dice.mix(seed, 7, 1));
    }

    private static void hang(Cells cells, Hanging hanging, Dice dice, Land land) {
        Mix block = hanging.block();
        boolean vine = block.blocks().containsKey(VINE);
        boolean leaves = block.blocks().keySet().stream().anyMatch(id -> id.endsWith("_leaves"));
        for (int at : cells.sorted()) {
            int x = Cells.x(at);
            int y = Cells.y(at);
            int z = Cells.z(at);
            if (!holds(cells.role(x, y, z), hanging.from()) || !dice.chance(hanging.share())) {
                continue;
            }
            if (hanging.cocoon().isPresent()) {
                cocoon(cells, hanging, x, y - 1, z, dice, land);
                continue;
            }
            int length = dice.whole(hanging.length());
            // Leaves can hang from leaves, and live from the same wood.
            int far = Cells.number(cells.get(x, y, z));
            if (leaves) {
                length = Math.min(length, Cells.LEAF_FAR - far);
            }
            int side = 0;
            int top = y - 1;
            if (vine) {
                side = (int) (dice.next() * SIDE_X.length);
                // It hangs beside the block, and holds on to it.
                x -= SIDE_X[side];
                z -= SIDE_Z[side];
                top = y;
            }
            int floor = land.at(x, z);
            int lowest = floor == Land.NONE ? top - length : floor + 1 + HEAD;
            for (int i = 0; i < length && top - i >= lowest; i++) {
                if (cells.role(x, top - i, z) != null) {
                    break;
                }
                cells.put(x, top - i, z, Role.STRAND, side);
                boolean last =
                        i == length - 1
                                || top - i == lowest
                                || cells.role(x, top - i - 1, z) != null;
                if (last) {
                    cells.put(x, top - i, z, Role.TIP, side);
                }
                cells.number(x, top - i, z, far + 1 + i);
            }
        }
    }

    /** On its strand, if there is room for all of it. */
    private static void cocoon(
            Cells cells, Hanging hanging, int x, int top, int z, Dice dice, Land land) {
        Cocoon cocoon = hanging.cocoon().orElseThrow();
        int drop = dice.whole(hanging.length());
        int length = dice.whole(cocoon.length());
        boolean open = dice.chance(cocoon.open());
        int side = (int) (dice.next() * SIDE_X.length);
        double wide = length * 0.27 + 0.4;
        int far = (int) Math.ceil(wide);
        int floor = land.at(x, z);
        if (floor == Land.NONE || top - drop - length <= floor + HEAD) {
            return;
        }
        for (int y = top; y > top - drop - length; y--) {
            int around = y > top - drop ? 0 : far;
            for (int dx = -around; dx <= around; dx++) {
                for (int dz = -around; dz <= around; dz++) {
                    if (cells.role(x + dx, y, z + dz) != null) {
                        return;
                    }
                }
            }
        }
        for (int i = 0; i < drop; i++) {
            cells.put(x, top - i, z, Role.STRAND, 0);
        }
        double middle = top - drop - (length - 1) / 2.0;
        for (int y = top - drop; y > top - drop - length; y--) {
            double high = (y - middle) / (length / 2.0);
            for (int dx = -far; dx <= far; dx++) {
                for (int dz = -far; dz <= far; dz++) {
                    if ((dx * dx + dz * dz) / (wide * wide) + high * high > 1.05) {
                        continue;
                    }
                    int out = dx * SIDE_X[side] + dz * SIDE_Z[side];
                    int across = dx * SIDE_Z[side] + dz * SIDE_X[side];
                    Paint paint = Math.floorMod(y, 3) == 0 ? Paint.SILK_BAND : Paint.SILK;
                    if (open && across == 0 && Math.abs(high) < 0.6 && out >= 0) {
                        if (out > 0) {
                            continue;
                        }
                        paint = Paint.INSIDE;
                    }
                    cells.paint(x + dx, y, z + dz, paint);
                }
            }
        }
    }

    /**
     * @param grown how large this one is among its kind, from 0 to 1
     */
    private static void ring(Cells cells, Ring ring, double grown, Dice dice, Land land) {
        Noise noise = new Noise(dice.seed());
        double size = ring.size().min() + (ring.size().max() - ring.size().min()) * grown;
        int far = (int) Math.ceil(size) + 2;
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                double in = size - Math.hypot(x, z) + 3 * (noise.at(x * 0.22, z * 0.22) - 0.5);
                int here = land.at(x, z);
                if (in < 0 || here == Land.NONE) {
                    continue;
                }
                boolean edge = in < 2;
                if (edge && !dice.chance(0.65)) {
                    continue;
                }
                if (cells.role(x, here, z) == null) {
                    cells.put(x, here, z, Role.SOIL, 0);
                    cells.number(x, here, z, (edge ? Paint.RING_EDGE : Paint.RING).ordinal());
                    if (ring.plant().isPresent()
                            && !edge
                            && dice.chance(ring.share())
                            && cells.role(x, here + 1, z) == null) {
                        cells.put(x, here + 1, z, Role.PLANT, 0);
                    }
                }
            }
        }
    }

    private static boolean holds(@Nullable Role role, From from) {
        return switch (from) {
            case CROWN -> role == Role.LEAF || role == Role.PAINT;
            case WOOD -> role == Role.WOOD || role == Role.ROOT;
            case ROCK -> role == Role.ROCK;
        };
    }

    private static void cover(Cells cells, Cover cover, Dice dice, Land land) {
        Noise noise = new Noise(dice.seed());
        for (int at : cells.sorted()) {
            int x = Cells.x(at);
            int y = Cells.y(at);
            int z = Cells.z(at);
            Role role = cells.role(x, y, z);
            boolean pool = role == Role.FLUID;
            if (!(role == Role.WOOD || role == Role.ROOT || role == Role.ROCK || pool)
                    || y < land.at(x, z)
                    || cells.role(x, y + 1, z) != null && cells.role(x, y + 1, z) != Role.AIR) {
                continue;
            }
            // In patches, as moss and snow lie. Lilies are strewn.
            double here = pool ? dice.next() : noise.at(x * 0.35, y * 0.35, z * 0.35);
            if (cover.share() < 1 && here >= cover.share()) {
                continue;
            }
            if (cover.instead() && !pool) {
                boolean foot = Cells.foot(cells.get(x, y, z));
                cells.put(x, y, z, Role.TOP, Cells.Y);
                if (foot) {
                    cells.foot(x, y, z);
                }
            } else {
                cells.put(x, y + 1, z, Role.COVER, 0);
            }
        }
    }

    private static void patch(Cells cells, Patch patch, Dice dice, Land land) {
        double size = dice.in(patch.size());
        double turn = patch.breadth() == 1 ? 0 : Math.toRadians(dice.in(patch.angle()));
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        Noise noise = new Noise(dice.seed());
        int far = (int) Math.ceil(size);
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                double along = x * cos + z * sin;
                double across = (z * cos - x * sin) / patch.breadth();
                // One roll per column keeps the seed stable even outside a narrow strip.
                double roll = dice.next();
                if (Math.abs(across) > size || Math.abs(along) > size) {
                    continue;
                }
                double rim =
                        Math.hypot(along, across)
                                / (size * (0.75 + 0.25 * noise.at(x * 0.3, z * 0.3)));
                // Thinner toward the edge.
                double share = patch.share() * (1.25 - 0.75 * rim);
                if (rim > 1 || roll >= share) {
                    continue;
                }
                int here = land.at(x, z);
                if (Math.abs(here + 1) <= size / 2 + 2) {
                    boolean center = x == 0 && z == 0 && patch.center().isPresent();
                    cells.put(x, here + 1, z, center ? Role.CENTER : Role.PLANT, 0);
                }
            }
        }
    }

    /**
     * As high as the lowest point of its bank, so it can't run out. Where the land is much higher
     * the pool has a bay less.
     */
    private static boolean pool(Cells cells, Pool pool, Dice dice, Land land) {
        double size = dice.in(pool.size());
        double depth = dice.in(pool.depth());
        double longer = dice.between(0.8, 1.2);
        double turn = dice.turn();
        Noise noise = new Noise(dice.seed());
        int far = (int) Math.ceil(size * 1.3) + BANK;
        int wide = 2 * far + 1;
        double[] rim = new double[wide * wide];
        int level = Integer.MAX_VALUE;
        int highest = land.at(0, 0);
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                double u = (x * Math.cos(turn) + z * Math.sin(turn)) / longer;
                double v = (z * Math.cos(turn) - x * Math.sin(turn)) * longer;
                double here =
                        Math.hypot(u, v)
                                / (size * (0.72 + 0.36 * noise.at(x * 0.22 + 9, z * 0.22 - 9)));
                rim[(x + far) * wide + z + far] = land.at(x, z) > highest + 2 ? 9 : here;
            }
        }
        int filled = 0;
        for (int x = -far + 1; x < far; x++) {
            for (int z = -far + 1; z < far; z++) {
                if (inside(rim, wide, far, x, z)) {
                    filled++;
                    level = Math.min(level, land.at(x, z));
                    for (int side = 0; side < SIDE_X.length; side++) {
                        level = Math.min(level, land.at(x + SIDE_X[side], z + SIDE_Z[side]));
                    }
                }
            }
        }
        // On a slope it would be a ditch.
        if (filled < 5 || level < highest - 2) {
            return false;
        }
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                if (inside(rim, wide, far, x, z)) {
                    double t = 1 - rim[(x + far) * wide + z + far];
                    int deep = 1 + (int) Math.round((depth - 1) * Math.min(1, t * 1.8));
                    for (int y = level + 1; y <= land.at(x, z); y++) {
                        cells.put(x, y, z, Role.AIR, 0);
                    }
                    for (int y = level; y > level - deep; y--) {
                        cells.put(x, y, z, Role.FLUID, 0);
                    }
                    cells.put(x, level - deep, z, Role.BED, 0);
                }
            }
        }
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                slope(cells, x, z, level, size * (rim[(x + far) * wide + z + far] - 1), land);
                bank(cells, pool, noise, x, z, level, land);
            }
        }
        return true;
    }

    /** Takes off land around a pool, so that it doesn't lie in a pit. */
    private static void slope(Cells cells, int x, int z, int level, double away, Land land) {
        int here = land.at(x, z);
        int top = level + (int) Math.round(away * 0.8);
        if (away < 0 || here == Land.NONE || here <= top || here > level + 2 * BANK) {
            return;
        }
        for (int y = top + 1; y <= here; y++) {
            cells.put(x, y, z, Role.AIR, 0);
        }
        cells.put(x, top, z, Role.TURF, 0);
        cells.number(x, top, z, here - top);
    }

    private static boolean inside(double[] rim, int wide, int far, int x, int z) {
        return Math.abs(x) < far && Math.abs(z) < far && rim[(x + far) * wide + z + far] < 1;
    }

    /** Beside each block of water something has to be that holds it. */
    private static void bank(
            Cells cells, Pool pool, Noise noise, int x, int z, int level, Land land) {
        for (int y = level; y > level - 7; y--) {
            Role there = cells.role(x, y, z);
            if (there != null && there != Role.TURF) {
                continue;
            }
            boolean wet = false;
            for (int side = 0; side < SIDE_X.length; side++) {
                wet |= cells.role(x + SIDE_X[side], y, z + SIDE_Z[side]) == Role.FLUID;
            }
            if (wet) {
                boolean shown = y == level && (there == Role.TURF || land.at(x, z) == level);
                boolean covered = pool.bank().isPresent() && noise.at(x * 0.4, z * 0.4) < 0.75;
                if (shown && covered) {
                    cells.put(x, y, z, Role.BANK, 0);
                } else if (there == null) {
                    // Only where there is a hole. See Writer.
                    cells.put(x, y, z, Role.BED, 1);
                }
            }
        }
    }

    private static boolean piece(Cells cells, Piece piece, Dice dice, Land land) {
        int turn = (int) (dice.next() * 4);
        List<List<String>> layers = piece.layers();
        List<Character> signs =
                piece.key().keySet().stream().sorted().map(s -> s.charAt(0)).toList();
        Noise noise = new Noise(dice.seed());
        int width =
                layers.stream().flatMap(List::stream).mapToInt(String::length).max().orElseThrow();
        int depth = layers.stream().mapToInt(List::size).max().orElseThrow();
        if (layers.size() > land.above()) {
            return false;
        }
        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            for (int k = 0; k < rows.size(); k++) {
                for (int i = 0; i < rows.get(k).length(); i++) {
                    char sign = rows.get(k).charAt(i);
                    if (sign == ' ') {
                        continue;
                    }
                    int x = i - width / 2;
                    int z = k - depth / 2;
                    for (int r = 0; r < turn; r++) {
                        int old = x;
                        x = -z;
                        z = old;
                    }
                    int here = land.at(x, z);
                    // It has crumbled from the top, in long stretches, and its foot is still there.
                    double lost = 1.6 * piece.worn() * noise.at(x * 0.28, z * 0.28);
                    int left = Math.max(1, (int) Math.round(layers.size() * (1 - lost)));
                    if (y >= left) {
                        continue;
                    }
                    int at = y + (piece.follow() ? here + 1 : 0);
                    if (here == Land.NONE || Math.abs(here + 1) > 3 || at >= land.above()) {
                        return false;
                    }
                    cells.put(x, at, z, Role.PIECE, turn);
                    cells.number(x, at, z, signs.indexOf(sign));
                    if (y == 0 && !piece.follow()) {
                        cells.foot(x, at, z);
                    }
                }
            }
        }
        return true;
    }
}
