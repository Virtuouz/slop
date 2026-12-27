package io.github.virtuouz.slop.bosses.shatter;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import org.jetbrains.annotations.Nullable;

/**
 * Into which slabs the ground of a part comes apart, seen from above. The server breaks it square
 * by square, and all squares of a slab go at nearly the same time, so that a slab can fall as one
 * while neither it nor the ground lies to a player. The same for everyone, without a word from the
 * server.
 */
public final class Slabs {
    /** How much farther from the blow one square of a slab may be than another, in blocks. */
    static final double TOGETHER = 4.5;

    private static final int LARGEST = 10;
    // What is left over between others is added to one of them if it is smaller than this.
    private static final int SMALLEST = 3;

    /**
     * @param x of its lower corner, as is z
     * @param away how far from the blow, which says when it goes
     */
    public record Square(int x, int z, double away) {}

    /**
     * @param away how far from the blow the first of its squares is
     */
    public record Slab(int number, double away, List<Square> squares) {}

    private final List<Slab> slabs = new ArrayList<>();
    private final Long2ObjectMap<Square> squares = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<Slab> owners = new Long2ObjectOpenHashMap<>();

    public Slabs(BreakShape shape, Blow blow) {
        List<Square> sorted = new ArrayList<>();
        for (Tiles.Tile tile : Tiles.breaking(blow, shape, shape.chunks(), List.of())) {
            Square square = new Square(tile.x(), tile.z(), tile.away());
            sorted.add(square);
            squares.put(key(tile.x(), tile.z()), square);
        }
        sorted.sort(Comparator.comparingDouble(Square::away));
        Random random = new Random(shape.id().hashCode());
        for (Square first : sorted) {
            if (!owners.containsKey(key(first.x, first.z))) {
                grow(first, 1 + random.nextInt(LARGEST), random);
            }
        }
        // Numbered in their order, which adding to them doesn't change.
        slabs.removeIf(this::isAdded);
        for (int i = 0; i < slabs.size(); i++) {
            Slab slab = new Slab(i, slabs.get(i).away, List.copyOf(slabs.get(i).squares));
            slabs.set(i, slab);
            slab.squares.forEach(square -> owners.put(key(square.x, square.z), slab));
        }
    }

    private void grow(Square first, int size, Random random) {
        List<Square> own = new ArrayList<>();
        Slab slab = new Slab(slabs.size(), first.away, own);
        slabs.add(slab);
        List<Square> next = new ArrayList<>(List.of(first));
        while (own.size() < size && !next.isEmpty()) {
            Square square = next.remove(random.nextInt(next.size()));
            if (owners.putIfAbsent(key(square.x, square.z), slab) != null) {
                continue;
            }
            own.add(square);
            for (Square beside : beside(square)) {
                if (Math.abs(beside.away - first.away) <= TOGETHER
                        && !owners.containsKey(key(beside.x, beside.z))) {
                    next.add(beside);
                }
            }
        }
    }

    private List<Square> beside(Square square) {
        List<Square> found = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            int dx = side < 2 ? (side * 2 - 1) * Tiles.SIZE : 0;
            int dz = side < 2 ? 0 : (side * 2 - 5) * Tiles.SIZE;
            Square beside = squares.get(key(square.x + dx, square.z + dz));
            if (beside != null) {
                found.add(beside);
            }
        }
        return found;
    }

    /** Whether it was too small to fall by itself, and another has taken it. */
    private boolean isAdded(Slab slab) {
        if (slab.squares.size() >= SMALLEST) {
            return false;
        }
        for (Square own : slab.squares) {
            for (Square beside : beside(own)) {
                Slab other = owners.get(key(beside.x, beside.z));
                if (other != slab
                        && slab.squares.stream()
                                .allMatch(s -> Math.abs(s.away - other.away) <= TOGETHER)) {
                    other.squares.addAll(slab.squares);
                    slab.squares.forEach(s -> owners.put(key(s.x, s.z), other));
                    return true;
                }
            }
        }
        return false;
    }

    private static long key(int x, int z) {
        return (long) Math.floorDiv(x, Tiles.SIZE) << 32
                | Math.floorDiv(z, Tiles.SIZE) & 0xFFFFFFFFL;
    }

    /** Those that go first come first. */
    public List<Slab> all() {
        return slabs;
    }

    /**
     * The slab a block belongs to. They break along rough faces and not along the squares, but a
     * block never goes with one whose time is another.
     */
    @Nullable
    public Slab of(int x, int y, int z) {
        Square own = squares.get(key(x, z));
        if (own == null) {
            return null;
        }
        int dice = hash(x >> 1, y >> 1, z >> 1);
        Slab rough = owners.get(key(x + dice % 5 - 2, z + dice / 5 % 5 - 2));
        return rough != null && Math.abs(rough.away - own.away) <= TOGETHER
                ? rough
                : owners.get(key(x, z));
    }

    /** The same for the same place, and otherwise as good as random. At least 0. */
    public static int hash(int x, int y, int z) {
        long mixed = (x * 341873128712L + z * 132897987541L + y * 42317861L) * 0x9E3779B97F4A7C15L;
        return (int) (mixed >>> 40) & 0xFFFF;
    }
}
