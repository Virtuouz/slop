package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Location.Range;
import io.github.virtuouz.slop.biomes.layer.Areas.Area;
import io.github.virtuouz.slop.biomes.layer.Areas.Rares;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jetbrains.annotations.Nullable;

/**
 * Where our biomes are in one dimension. The game chooses first, and this says whether one of ours
 * takes the place of its choice.
 *
 * <p>All of it follows from the seed and the position. What is remembered only saves time, so it
 * doesn't matter which thread asks first or whether two work out the same. There are no locks:
 * whatever threads share is either final or a number that every thread would write alike.
 *
 * <p>Coordinates are in steps of four blocks, as the game stores biomes, unless they are called
 * blocks.
 */
public final class Layer {
    /** Implemented by the game's climate samplers, of which each level has its own. */
    public interface Carrier {
        @Nullable
        Layer slopBiomes$layer();

        void slopBiomes$layer(@Nullable Layer layer);
    }

    /** The game's own choice, without us. */
    interface Usual {
        Holder<Biome> at(int x, int y, int z);
    }

    private static final int NOBODY = Shares.NOBODY;

    private static final int TILE_BITS = 4;
    private static final int TILE = 1 << TILE_BITS;
    // How many are remembered in each direction, powers of two. Neighbors never push each other
    // out.
    private static final int TILES = 32;

    /** The points beside one and a circle around it, to see whether it is part of something. */
    private static final int[] AROUND_X = {1, -1, 0, 0, 3, -3, 0, 0, 2, 2, -2, -2};

    private static final int[] AROUND_Z = {0, 0, 1, -1, 0, 0, 3, -3, 2, -2, 2, -2};
    private static final int REACH = 3;
    private static final int WITH_REACH = TILE + 2 * REACH;

    private static final int TRIES = 64;
    private static final double GOOD_LAND = 0.75;
    private static final double SOME_LAND = 0.3;
    private static final int SQUARES = 32;

    private final Usual usual;
    private final Climate.Sampler climate;
    private final Reference2IntMap<Holder<Biome>> kinds;
    final List<Placed> placed;
    private final int[] rares;
    private final boolean[] taken;
    // By size and kind of land. Null where nobody takes part.
    private final short[][][] owners;
    final Areas areas;
    private volatile @Nullable Landforms landforms;
    private final int top;
    private final double untouched;
    private final List<String> notes;

    private final Tile[] tiles = new Tile[TILES * TILES];
    private final Square[][] squares;

    /**
     * Where a rare biome is in one square of its grid.
     *
     * @param site of its landform, null if it has none
     */
    record Square(int x, int z, boolean found, long area, @Nullable Site site) {}

    /**
     * @param climate without this layer, or it would ask itself
     * @param kinds the game's biomes here by number, -1 for others
     * @param owners by size and kind, who has which number
     * @param top a height above all land and caves
     * @param untouched how many blocks around the middle stay the game's
     */
    Layer(
            Usual usual,
            Climate.Sampler climate,
            Reference2IntMap<Holder<Biome>> kinds,
            List<Placed> placed,
            short[][][] owners,
            Areas areas,
            int top,
            double untouched,
            List<String> notes) {
        this.usual = usual;
        this.climate = climate;
        this.kinds = kinds;
        this.placed = placed;
        this.owners = owners;
        this.areas = areas;
        this.top = top;
        this.untouched = untouched;
        this.notes = notes;
        rares = IntStream.range(0, placed.size()).filter(i -> placed.get(i).rare()).toArray();
        squares = new Square[placed.size()][];
        for (int rare : rares) {
            squares[rare] = new Square[SQUARES * SQUARES];
        }
        taken = new boolean[kinds.size()];
        for (Placed one : placed) {
            for (int kind = 0; kind < taken.length; kind++) {
                taken[kind] |= one.takes()[kind];
            }
        }
    }

    public static @Nullable Layer of(Climate.Sampler sampler) {
        return ((Carrier) (Object) sampler).slopBiomes$layer();
    }

    /** The climate of the same level without this layer, for whoever needs the game's own map. */
    public Climate.Sampler withoutUs() {
        return climate;
    }

    public List<Holder<Biome>> biomes() {
        return placed.stream().map(Placed::biome).toList();
    }

    /** The game's biomes of the dimension. */
    public Set<Holder<Biome>> kinds() {
        return kinds.keySet();
    }

    /** What whoever writes the files should know. */
    public List<String> notes() {
        return notes;
    }

    public Holder<Biome> usual(int x, int y, int z) {
        return usual.at(x, y, z);
    }

    /** Needs the climate of the normal Overworld, as only that is the same in any order. */
    boolean shapesLand() {
        return usual instanceof ShapeClimate && placed.stream().anyMatch(Placed::shaped);
    }

    /** Begins to move the land. Until then all of it is the game's, also below our biomes. */
    Landforms shape() {
        landforms = new Landforms(this, placed.getFirst().seed());
        return landforms;
    }

    /** About where the game's own surface is. */
    double ground(double x, double z) {
        return 64
                + 128
                        * climate.depth()
                                .compute(
                                        new DensityFunction.SinglePointContext(
                                                Mth.floor(x), 64, Mth.floor(z)));
    }

    /** A height above all caves. */
    public int top() {
        return top;
    }

    /** What the file of one of ours asks for, in words. */
    public String asked(Holder<Biome> biome) {
        Placed one = find(biome);
        return one.rare()
                ? "one every " + Math.round(one.every()) + " blocks"
                : String.format(Locale.ROOT, "%.1f %%", 100 * one.spot().share().orElseThrow());
    }

    /** Whether one of ours may take the place of what the game has there. */
    public boolean takes(Holder<Biome> ours, Holder<Biome> usual) {
        int kind = kinds.getInt(usual);
        return kind >= 0 && find(ours).takes()[kind];
    }

    private Placed find(Holder<Biome> biome) {
        return placed.stream().filter(one -> one.biome() == biome).findFirst().orElseThrow();
    }

    /**
     * @param usual what the game has there
     */
    public Holder<Biome> at(int x, int y, int z, Holder<Biome> usual) {
        Holder<Biome> here = onTheMap(x, y, z, usual);
        // The game would have caves there, with biomes of their own.
        Landforms shaped = landforms;
        return here == usual && shaped != null ? shaped.at(x, y, z, usual) : here;
    }

    private Holder<Biome> onTheMap(int x, int y, int z, Holder<Biome> usual) {
        int kind = kinds.getInt(usual);
        if (kind < 0 || !taken[kind]) {
            return usual;
        }
        int winner = tile(x >> TILE_BITS, z >> TILE_BITS).winner(x, z, kind);
        if (winner == NOBODY) {
            return usual;
        }
        Placed one = placed.get(winner);
        return one.spot().height().has(QuartPos.toBlock(y)) ? one.biome() : usual;
    }

    private Tile tile(int x, int z) {
        int slot = (x & TILES - 1) * TILES + (z & TILES - 1);
        Tile tile = tiles[slot];
        if (tile == null || tile.x != x || tile.z != z) {
            tile = new Tile(x, z);
            tiles[slot] = tile;
        }
        return tile;
    }

    /** Who gets this kind of land there, by the areas alone. */
    private int owner(int kind, Area area, int x, int z) {
        if (kind < 0 || !taken[kind] || isUntouched(x, z)) {
            return NOBODY;
        }
        for (int rare : rares(area).biomes()) {
            if (placed.get(rare).takes()[kind] && fits(placed.get(rare), x, z)) {
                return rare;
            }
        }
        for (int size = Areas.SIZES - 1; size >= 0; size--) {
            short[] numbers = owners[size][kind];
            int owner = numbers == null ? NOBODY : numbers[area.numbers[size]];
            if (owner != NOBODY) {
                Placed one = placed.get(owner);
                return one.spot().fromMiddle().has(area.fromMiddle(size)) && fits(one, x, z)
                        ? owner
                        : NOBODY;
            }
        }
        return NOBODY;
    }

    private boolean isUntouched(int x, int z) {
        double blockX = QuartPos.toBlock(x);
        double blockZ = QuartPos.toBlock(z);
        return blockX * blockX + blockZ * blockZ < untouched * untouched;
    }

    private boolean fits(Placed one, int x, int z) {
        return has(one.spot().temperature(), climate.temperature(), x, z)
                && has(one.spot().moisture(), climate.humidity(), x, z);
    }

    private boolean has(Range range, DensityFunction noise, int x, int z) {
        return range.equals(Range.ANY)
                || range.has(
                        noise.compute(
                                new DensityFunction.SinglePointContext(
                                        QuartPos.toBlock(x),
                                        QuartPos.toBlock(top),
                                        QuartPos.toBlock(z))));
    }

    /** The rare biomes that have this area or a larger one around it. */
    private Rares rares(Area area) {
        Rares known = area.rares;
        if (known == null) {
            int[] found = IntStream.of(rares).filter(rare -> has(rare, area)).toArray();
            known = found.length == 0 ? Rares.NONE : new Rares(found);
            area.rares = known;
        }
        return known;
    }

    private boolean has(int rare, Area area) {
        int size = placed.get(rare).size();
        Square square = square(rare, area.x[size], area.z[size]);
        return square.found && square.area == area.ids[size];
    }

    Square square(int rare, double blockX, double blockZ) {
        Placed one = placed.get(rare);
        int x = (int) Math.floor(blockX / one.every() + shift(one, 0));
        int z = (int) Math.floor(blockZ / one.every() + shift(one, 1));
        Square[] known = squares[rare];
        int slot = (x & SQUARES - 1) * SQUARES + (z & SQUARES - 1);
        Square square = known[slot];
        if (square == null || square.x != x || square.z != z) {
            square = one.shaped() ? searchOnce(rare, x, z, known, slot) : search(rare, x, z);
            known[slot] = square;
        }
        return square;
    }

    /**
     * Room for a landform takes a while to find, and a new world asks from many threads at once. So
     * here the others wait for the first one.
     */
    private synchronized Square searchOnce(int rare, int x, int z, Square[] known, int slot) {
        Square square = known[slot];
        if (square == null || square.x != x || square.z != z) {
            square = search(rare, x, z);
            known[slot] = square;
        }
        return square;
    }

    /** Each rare biome's squares begin elsewhere, or all would meet in the middle of the world. */
    private static double shift(Placed one, int axis) {
        return Hash.fraction(Hash.of(one.seed(), axis));
    }

    /**
     * Tries places all over a square until there is one whose land the biome may have. Earlier rare
     * biomes keep what they have, so this asks for theirs but never for later ones.
     */
    private Square search(int rare, int x, int z) {
        Placed one = placed.get(rare);
        long seed = Hash.of(one.seed(), x, z);
        Square best = new Square(x, z, false, 0, null);
        if (Hash.fraction(Hash.of(seed, -1)) >= one.kept()) {
            return best;
        }
        double most = SOME_LAND;
        int size = one.size();
        LongSet seen = new LongOpenHashSet();
        for (int i = 0; i < TRIES && most < GOOD_LAND; i++) {
            double blockX = (x + Hash.fraction(Hash.of(seed, i, 0)) - shift(one, 0)) * one.every();
            double blockZ = (z + Hash.fraction(Hash.of(seed, i, 1)) - shift(one, 1)) * one.every();
            Area area = areas.at(blockX, blockZ);
            double middleX = area.x[size];
            double middleZ = area.z[size];
            if (Math.floor(middleX / one.every() + shift(one, 0)) != x
                    || Math.floor(middleZ / one.every() + shift(one, 1)) != z
                    || !one.spot().fromMiddle().has(area.fromMiddle(size))
                    || !seen.add(area.ids[size])
                    || isTaken(area, rare)) {
                continue;
            }
            double land = land(one, middleX, middleZ);
            Site site = null;
            if (land > SOME_LAND && one.shaped() && usual instanceof ShapeClimate) {
                site = site(rare, area.ids[size], middleX, middleZ);
                // What counts here is room for the landform.
                land = site == null ? 0 : GOOD_LAND * site.scale();
            }
            if (land > most) {
                most = land;
                best = new Square(x, z, true, area.ids[size], site);
            }
        }
        return best;
    }

    /** A place for the landform in an area, as if the biome had it already. */
    private @Nullable Site site(int rare, long id, double blockX, double blockZ) {
        Placed one = placed.get(rare);
        Site.Land land =
                new Site.Land() {
                    @Override
                    public boolean ours(double atX, double atZ) {
                        int x = QuartPos.fromBlock(Mth.floor(atX));
                        int z = QuartPos.fromBlock(Mth.floor(atZ));
                        Area area = areas.at(QuartPos.toBlock(x), QuartPos.toBlock(z));
                        if (area.ids[one.size()] != id || isUntouched(x, z) || !fits(one, x, z)) {
                            return false;
                        }
                        int kind = kinds.getInt(usual.at(x, top, z));
                        if (kind < 0 || !one.takes()[kind]) {
                            return false;
                        }
                        for (int earlier : rares) {
                            if (earlier == rare) {
                                return true;
                            }
                            if (placed.get(earlier).takes()[kind] && has(earlier, area)) {
                                return false;
                            }
                        }
                        return true;
                    }

                    @Override
                    public double height(double atX, double atZ) {
                        return ground(atX, atZ);
                    }
                };
        return Site.search(one.shape(), land, blockX, blockZ, areas.across(one.spot().size()), id);
    }

    private boolean isTaken(Area area, int rare) {
        for (int earlier : rares) {
            if (earlier == rare) {
                return false;
            }
            if (placed.get(earlier).size() >= placed.get(rare).size() && has(earlier, area)) {
                return true;
            }
        }
        return false;
    }

    /** How much of an area is land that the biome may have, from 0 to 1. */
    private double land(Placed one, double blockX, double blockZ) {
        Range height = one.spot().height();
        int y =
                height.min() > -Double.MAX_VALUE && height.max() < Double.MAX_VALUE
                        ? QuartPos.fromBlock((int) ((height.min() + height.max()) / 2))
                        : top;
        double across = areas.across(one.spot().size());
        int points = 13;
        int good = 0;
        for (int i = 0; i < points; i++) {
            // The middle, and two circles around it.
            double away = i == 0 ? 0 : across * (i % 2 == 0 ? 0.2 : 0.38);
            double angle = i * Math.PI / 6;
            int x = QuartPos.fromBlock((int) Math.floor(blockX + away * Math.cos(angle)));
            int z = QuartPos.fromBlock((int) Math.floor(blockZ + away * Math.sin(angle)));
            int kind = kinds.getInt(usual.at(x, y, z));
            if (kind >= 0 && one.takes()[kind] && !isUntouched(x, z) && fits(one, x, z)) {
                good++;
            }
        }
        return (double) good / points;
    }

    /**
     * A square of columns, each worked out when it is first asked for. The numbers in the arrays
     * are raised by {@link #KNOWN}, so 0 means that nobody has asked yet.
     */
    private final class Tile {
        private static final int KNOWN = 2;

        private final int x;
        private final int z;
        // With a margin of REACH on all sides.
        private final short[] kindAt = new short[WITH_REACH * WITH_REACH];
        private final short[] ownerAt = new short[WITH_REACH * WITH_REACH];
        private final Area[] areaAt = new Area[WITH_REACH * WITH_REACH];
        private final short[] winners = new short[TILE * TILE];

        private Tile(int x, int z) {
            this.x = x;
            this.z = z;
        }

        private int winner(int atX, int atZ, int kind) {
            int inX = (atX & TILE - 1) + REACH;
            int inZ = (atZ & TILE - 1) + REACH;
            // Under the land there may be caves, with biomes of their own.
            if (kind != kind(inX, inZ)) {
                return Layer.this.owner(kind, area(inX, inZ), atX, atZ);
            }
            int column = (atX & TILE - 1) * TILE + (atZ & TILE - 1);
            int known = winners[column];
            if (known == 0) {
                known = settle(inX, inZ) + KNOWN;
                winners[column] = (short) known;
            }
            return known - KNOWN;
        }

        private int worldX(int inX) {
            return (x << TILE_BITS) + inX - REACH;
        }

        private int worldZ(int inZ) {
            return (z << TILE_BITS) + inZ - REACH;
        }

        private int kind(int inX, int inZ) {
            int column = inX * WITH_REACH + inZ;
            int known = kindAt[column];
            if (known == 0) {
                known = kinds.getInt(usual.at(worldX(inX), top, worldZ(inZ))) + KNOWN;
                kindAt[column] = (short) known;
            }
            return known - KNOWN;
        }

        private Area area(int inX, int inZ) {
            int column = inX * WITH_REACH + inZ;
            Area area = areaAt[column];
            if (area == null) {
                area = areas.at(QuartPos.toBlock(worldX(inX)), QuartPos.toBlock(worldZ(inZ)));
                areaAt[column] = area;
            }
            return area;
        }

        private int owner(int inX, int inZ) {
            int column = inX * WITH_REACH + inZ;
            int known = ownerAt[column];
            if (known == 0) {
                known =
                        Layer.this.owner(kind(inX, inZ), area(inX, inZ), worldX(inX), worldZ(inZ))
                                + KNOWN;
                ownerAt[column] = (short) known;
            }
            return known - KNOWN;
        }

        /**
         * Where our borders cut the game's land, small pieces are left over on both sides. So the
         * points around have a say, as far as they are land that the same biome could have.
         */
        private int settle(int inX, int inZ) {
            int kind = kind(inX, inZ);
            int own = owner(inX, inZ);
            if (isInside(own, kind, inX, inZ)) {
                return own == NOBODY || isPartOfMore(own, inX, inZ) ? own : NOBODY;
            }
            int winner = own;
            int most = votes(own, own, kind, inX, inZ) + 1;
            for (int i = 0; i < AROUND_X.length; i++) {
                int other = owner(inX + AROUND_X[i], inZ + AROUND_Z[i]);
                if (other == winner || other != NOBODY && !placed.get(other).takes()[kind]) {
                    continue;
                }
                int votes = votes(other, own, kind, inX, inZ);
                if (votes > most) {
                    most = votes;
                    winner = other;
                }
            }
            if (winner == NOBODY || isUntouched(worldX(inX), worldZ(inZ))) {
                return NOBODY;
            }
            return isPartOfMore(winner, inX, inZ) ? winner : NOBODY;
        }

        /**
         * Whether this kind of land has one owner all around. Doesn't ask the game, so it's cheap.
         */
        private boolean isInside(int own, int kind, int inX, int inZ) {
            for (int i = 0; i < AROUND_X.length; i++) {
                int atX = inX + AROUND_X[i];
                int atZ = inZ + AROUND_Z[i];
                if (Layer.this.owner(kind, area(atX, atZ), worldX(atX), worldZ(atZ)) != own) {
                    return false;
                }
            }
            return true;
        }

        private boolean isPartOfMore(int own, int inX, int inZ) {
            int same = 0;
            for (int i = 0; i < AROUND_X.length && same < 2; i++) {
                same += owner(inX + AROUND_X[i], inZ + AROUND_Z[i]) == own ? 1 : 0;
            }
            return same == 2;
        }

        /** How many points around have this owner. Nobody's only count if they are like land. */
        private int votes(int owner, int own, int kind, int inX, int inZ) {
            int votes = 0;
            for (int i = 0; i < AROUND_X.length; i++) {
                int atX = inX + AROUND_X[i];
                int atZ = inZ + AROUND_Z[i];
                if (owner(atX, atZ) != owner) {
                    continue;
                }
                int there = kind(atX, atZ);
                if (owner != NOBODY
                        || there == kind
                        || there >= 0 && own != NOBODY && placed.get(own).takes()[there]) {
                    votes++;
                }
            }
            return votes;
        }
    }
}
