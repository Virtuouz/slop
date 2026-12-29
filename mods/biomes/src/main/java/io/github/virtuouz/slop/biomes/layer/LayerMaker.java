package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.Settings;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import org.jetbrains.annotations.Nullable;

/** Works out who gets which land in a dimension, from the files and the settings. */
public final class LayerMaker {
    /** What only those replace that name it: water, shores, caves. */
    public static final TagKey<Biome> STAYS =
            TagKey.create(
                    Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, "stays"));

    /** The dragon's island and the empty space around it end at 1024. */
    private static final double END_MIDDLE = 1100;

    private static final int SAMPLES = 4096;
    private static final double SAMPLED = 40_000;

    /** How much of its area a rare biome gets, as the rest is land that it may not have. */
    private static final double USED = 0.75;

    /**
     * A dimension to put our biomes in.
     *
     * @param climate one that has no layer
     * @param scale how much larger than usual its biomes are
     * @param top the height of its top, in blocks
     */
    public record Dimension(
            ResourceKey<Level> key,
            BiomeSource source,
            Climate.Sampler climate,
            long seed,
            double scale,
            int top) {
        private String id() {
            return key.location().toString();
        }
    }

    private final Registry<Biome> registry;
    private final Dimension dimension;
    private final Layer.Usual usual;
    private final long seed;
    private final double untouched;
    private final Settings.Limits limits;
    private final double common;
    private final List<Holder<Biome>> kinds;
    private final List<String> notes = new ArrayList<>();

    private LayerMaker(
            Registry<Biome> registry, Dimension dimension, Settings settings, Layer.Usual usual) {
        this.registry = registry;
        this.usual = usual;
        this.dimension = dimension;
        seed = Hash.of(dimension.seed, Hash.of(dimension.id()));
        untouched = dimension.source instanceof TheEndBiomeSource ? END_MIDDLE : 0;
        limits = settings.limits(dimension.id());
        common = settings.common();
        kinds =
                dimension.source.possibleBiomes().stream()
                        .filter(biome -> OwnBiome.of(biome.value()).isEmpty())
                        .toList();
    }

    /**
     * @param biomes all of ours that new land may get
     * @return null if none of them is in this dimension
     */
    public static @Nullable Layer make(
            Registry<Biome> registry,
            List<Holder<Biome>> biomes,
            Dimension dimension,
            Settings settings) {
        List<Holder<Biome>> here =
                biomes.stream().filter(biome -> spot(biome, dimension) != null).toList();
        if (here.isEmpty()) {
            return null;
        }
        Layer.Usual usual = (x, y, z) -> dimension.source.getNoiseBiome(x, y, z, dimension.climate);
        if (dimension.key == Level.OVERWORLD
                && dimension.source instanceof MultiNoiseBiomeSource source
                && here.stream().anyMatch(one -> !own(one).shape().isNone())) {
            usual = new ShapeClimate(source, dimension.climate);
        }
        return new LayerMaker(registry, dimension, settings, usual).make(here);
    }

    private static @Nullable Spot spot(Holder<Biome> biome, Dimension dimension) {
        return own(biome).location().dimensions().get(dimension.id());
    }

    private static OwnBiome own(Holder<Biome> biome) {
        return OwnBiome.of(biome.value()).orElseThrow();
    }

    private @Nullable Layer make(List<Holder<Biome>> here) {
        List<Placed> all = new ArrayList<>();
        for (Holder<Biome> biome : here) {
            OwnBiome own = own(biome);
            Spot spot = spot(biome, dimension);
            boolean[] takes = takes(own, spot);
            if (IntStream.range(0, takes.length).noneMatch(kind -> takes[kind])) {
                notes.add(own.id() + " takes the place of nothing that is in " + dimension.id());
                continue;
            }
            // Twice as common is twice the area, so the squares get smaller by the root.
            double every = spot.every().orElse(0) * dimension.scale / Math.sqrt(common);
            String name = own.id().toString();
            all.add(
                    new Placed(
                            name,
                            biome,
                            own.shape(),
                            spot,
                            takes,
                            every,
                            1,
                            Hash.of(seed, Hash.of(name))));
        }
        double[] rare = new double[kinds.size()];
        List<Placed> placed = thinned(all, rare);
        notes.forEach(note -> SlopBiomes.LOGGER.warn("{}", note));
        if (placed.isEmpty()) {
            return null;
        }
        Reference2IntOpenHashMap<Holder<Biome>> numbers = new Reference2IntOpenHashMap<>();
        numbers.defaultReturnValue(-1);
        for (Holder<Biome> kind : kinds) {
            numbers.put(kind, numbers.size());
        }
        return new Layer(
                usual,
                dimension.climate,
                numbers,
                placed,
                owners(placed, rare),
                new Areas(seed, dimension.scale),
                QuartPos.fromBlock(dimension.top),
                untouched,
                List.copyOf(notes));
    }

    private boolean[] takes(OwnBiome own, Spot spot) {
        Set<Holder<Biome>> yes = named(registry, spot);
        boolean[] takes = new boolean[kinds.size()];
        for (int kind = 0; kind < takes.length; kind++) {
            Holder<Biome> land = kinds.get(kind);
            takes[kind] = yes.contains(land) && !land.is(Biomes.THE_END);
        }
        if (yes.stream().anyMatch(land -> land.is(Biomes.THE_END))) {
            notes.add(own.id() + ": minecraft:the_end always stays");
        }
        return takes;
    }

    /**
     * The End's islands have highlands inside, midlands around them and barrens at the rim. A land
     * that takes only some of these gets rings and specks.
     *
     * @return what whoever wrote the file should know, or null
     */
    public static @Nullable String cutsIslands(Registry<Biome> registry, OwnBiome own) {
        Spot spot = own.location().dimensions().get(Level.END.location().toString());
        if (spot == null) {
            return null;
        }
        Set<Holder<Biome>> takes = named(registry, spot);
        List<String> missing =
                Stream.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.END_BARRENS)
                        .filter(part -> takes.stream().noneMatch(land -> land.is(part)))
                        .map(part -> part.location().toString())
                        .toList();
        return missing.isEmpty() || missing.size() == 3
                ? null
                : own.id()
                        + " gets only parts of the End's islands, as instead_of doesn't name "
                        + String.join(" and ", missing);
    }

    private static Set<Holder<Biome>> named(Registry<Biome> registry, Spot spot) {
        Set<Holder<Biome>> yes = new HashSet<>();
        Set<Holder<Biome>> no = new HashSet<>();
        for (Map.Entry<String, Boolean> entry : spot.insteadOf().entrySet()) {
            (entry.getValue() ? yes : no).addAll(named(registry, entry.getKey()));
        }
        yes.removeAll(no);
        return yes;
    }

    private static List<Holder<Biome>> named(Registry<Biome> registry, String name) {
        if (!name.startsWith("#")) {
            return registry.getHolder(ResourceLocation.parse(name)).stream()
                    .map(holder -> (Holder<Biome>) holder)
                    .toList();
        }
        TagKey<Biome> tag =
                TagKey.create(Registries.BIOME, ResourceLocation.parse(name.substring(1)));
        List<Holder<Biome>> members =
                registry.getTag(tag).stream().flatMap(HolderSet.Named::stream).toList();
        // "All of the Overworld" doesn't mean its rivers, but "all rivers" does.
        return members.stream().allMatch(member -> member.is(STAYS))
                ? members
                : members.stream().filter(member -> !member.is(STAYS)).toList();
    }

    /** How much of the dimension each kind of land is, measured at many points. */
    private double[] land() {
        double[] land = new double[kinds.size()];
        int all = 0;
        for (int i = 0; i < SAMPLES; i++) {
            double x = (Hash.fraction(Hash.of(seed, i, 11)) - 0.5) * 2 * SAMPLED * dimension.scale;
            double z = (Hash.fraction(Hash.of(seed, i, 12)) - 0.5) * 2 * SAMPLED * dimension.scale;
            if (x * x + z * z >= untouched * untouched) {
                all++;
                int kind =
                        kinds.indexOf(
                                usual.at(
                                        QuartPos.fromBlock((int) x),
                                        QuartPos.fromBlock(dimension.top),
                                        QuartPos.fromBlock((int) z)));
                if (kind >= 0) {
                    land[kind]++;
                }
            }
        }
        for (int kind = 0; kind < land.length; kind++) {
            land[kind] /= all;
        }
        return land;
    }

    /**
     * Rare biomes ask for places, not for a share. If they would get more than the settings allow,
     * some of their places stay the game's. The others stay where they are.
     *
     * @param taken gets how much of each kind of land the rare ones take, at most
     */
    private List<Placed> thinned(List<Placed> all, double[] taken) {
        if (all.stream().noneMatch(Placed::rare)) {
            return all;
        }
        double[] land = land();
        double wholeLand = 0;
        for (int kind = 0; kind < land.length; kind++) {
            wholeLand += kinds.get(kind).is(STAYS) ? 0 : land[kind];
        }
        double asked = all.stream().mapToDouble(this::rareArea).sum();
        double most = Math.min(limits.rareAtMost(), limits.atMost()) * wholeLand;
        double kept = Math.min(1, most / asked);
        if (kept < 1) {
            notes.add(
                    String.format(
                            Locale.ROOT,
                            "The rare biomes in %s ask for more than rare_at_most allows: %.0f %%"
                                    + " of their places stay the game's",
                            dimension.id(),
                            100 * (1 - kept)));
        }
        all.forEach(one -> addRare(one, land, kept, taken));
        // Of a single kind of land, never more than half of what all of ours may have.
        double mostOfOne = limits.atMost() / 2;
        List<Placed> result = new ArrayList<>();
        for (Placed one : all) {
            double part = kept;
            for (int kind = 0; kind < taken.length; kind++) {
                if (one.takes()[kind] && taken[kind] > mostOfOne) {
                    part = Math.min(part, kept * mostOfOne / taken[kind]);
                }
            }
            if (one.rare() && part < kept) {
                notes.add(
                        String.format(
                                Locale.ROOT,
                                "%s: there is too little of the land it may take, so %.0f %% of its"
                                        + " places stay the game's",
                                one.id(),
                                100 * (1 - part)));
            }
            result.add(one.withKept(part));
        }
        Arrays.fill(taken, 0);
        result.forEach(one -> addRare(one, land, one.kept(), taken));
        return result;
    }

    private void addRare(Placed one, double[] land, double kept, double[] taken) {
        double own = 0;
        for (int kind = 0; kind < land.length; kind++) {
            own += one.takes()[kind] ? land[kind] : 0;
        }
        for (int kind = 0; kind < land.length; kind++) {
            if (one.takes()[kind]) {
                taken[kind] += kept * rareArea(one) / Math.max(own, 1.0 / SAMPLES);
            }
        }
    }

    /** How much of the dimension a rare biome is if all its squares have land for it. */
    private double rareArea(Placed one) {
        double across = one.spot().size().blocks * dimension.scale;
        return one.rare() ? USED * across * across / (one.every() * one.every()) : 0;
    }

    /**
     * Deals the numbers for every kind of land and size.
     *
     * @param rare how much of each kind of land the rare biomes take
     */
    private short[][][] owners(List<Placed> placed, double[] rare) {
        int[][] likings =
                placed.stream()
                        .map(one -> one.rare() ? new int[0] : Shares.liking(one.id()))
                        .toArray(int[][]::new);
        short[][][] owners = new short[Areas.SIZES][kinds.size()][];
        for (int kind = 0; kind < kinds.size(); kind++) {
            int now = kind;
            int[] here =
                    IntStream.range(0, placed.size())
                            .filter(i -> !placed.get(i).rare() && placed.get(i).takes()[now])
                            .toArray();
            String id =
                    kinds.get(kind).unwrapKey().map(key -> key.location().toString()).orElse("");
            double asked = IntStream.of(here).mapToDouble(i -> share(placed.get(i), id)).sum();
            double most = Math.max(0, limits.atMost() - Math.max(limits.rareAtMost(), rare[kind]));
            double factor = asked <= most ? 1 : most / asked;
            // Larger areas come first, so smaller ones only have the rest to draw from.
            double left = 1;
            for (int size = Areas.SIZES - 1; size >= 0; size--) {
                int across = size;
                int[] some =
                        IntStream.of(here).filter(i -> placed.get(i).size() == across).toArray();
                if (some.length > 0) {
                    owners[size][kind] = deal(placed, likings, some, factor / left, id);
                    left -=
                            factor
                                    * IntStream.of(some)
                                            .mapToDouble(i -> share(placed.get(i), id))
                                            .sum();
                }
            }
        }
        return owners;
    }

    private short[] deal(
            List<Placed> placed, int[][] likings, int[] some, double factor, String id) {
        int[] counts = new int[some.length];
        int free = Shares.NUMBERS;
        for (int i = 0; i < some.length; i++) {
            double count = share(placed.get(some[i]), id) * factor * Shares.NUMBERS;
            counts[i] = (int) Math.min(free, Math.round(count));
            free -= counts[i];
        }
        short[] owners =
                Shares.deal(
                        IntStream.of(some).mapToObj(i -> placed.get(i).id()).toArray(String[]::new),
                        IntStream.of(some).mapToObj(i -> likings[i]).toArray(int[][]::new),
                        counts);
        for (int i = 0; i < owners.length; i++) {
            owners[i] = owners[i] == Shares.NOBODY ? owners[i] : (short) some[owners[i]];
        }
        return owners;
    }

    private double share(Placed one, String id) {
        return Math.min(
                1, one.spot().shares().getOrDefault(id, one.spot().share().orElseThrow()) * common);
    }
}
