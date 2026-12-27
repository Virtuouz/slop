package io.github.virtuouz.slop.poi.site;

import io.github.virtuouz.slop.poi.impl.Timing;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.plan.Damage.Climate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Finds where one place can stand near a chunk. It only asks the chunk generator, so it can run
 * while structures are planned, on any thread. The same seed, chunk and poi give the same answer.
 */
public final class SiteFinder {
    /** The try from which on the place is as small as its poi allows. */
    private static final int SMALLEST = 3;

    /** Most columns one search may ask the generator for. */
    public static final int MOST_COLUMNS = 400;

    /** The chunks where places are tried, for {@code apart}. */
    @FunctionalInterface
    public interface Others {
        /**
         * Every such chunk at most {@code chunks} away from this one in x and z; more and the chunk
         * itself may be among them.
         */
        Collection<ChunkPos> near(ChunkPos chunk, int chunks);

        /** For places that all come from one structure set. */
        static Others of(RandomSpreadStructurePlacement placement, long seed) {
            return (chunk, chunks) -> {
                int spacing = placement.spacing();
                var found = new ArrayList<ChunkPos>();
                for (int x = chunk.x - chunks; x < chunk.x + chunks + spacing; x += spacing) {
                    for (int z = chunk.z - chunks; z < chunk.z + chunks + spacing; z += spacing) {
                        found.add(placement.getPotentialStructureChunk(seed, x, z));
                    }
                }
                return found;
            };
        }
    }

    /**
     * @param seed the world's
     * @param registries the server's, to tell which dimension the generator belongs to
     * @param others may be null; a poi with {@code apart} is then refused
     * @param taken whether another structure will stand in a box of the world; only asked for
     *     places of parts
     */
    public record Request(
            ChunkGenerator generator,
            LevelHeightAccessor heights,
            RandomState random,
            ChunkPos chunk,
            long seed,
            RegistryAccess registries,
            Others others,
            Predicate<BoundingBox> taken) {
        public Request(
                ChunkGenerator generator,
                LevelHeightAccessor heights,
                RandomState random,
                ChunkPos chunk,
                long seed,
                RegistryAccess registries,
                Others others) {
            this(generator, heights, random, chunk, seed, registries, others, box -> false);
        }

        public Request besides(Predicate<BoundingBox> taken) {
            return new Request(generator, heights, random, chunk, seed, registries, others, taken);
        }

        public static Request of(Structure.GenerationContext context, Others others) {
            return new Request(
                    context.chunkGenerator(),
                    context.heightAccessor(),
                    context.randomState(),
                    context.chunkPos(),
                    context.seed(),
                    context.registryAccess(),
                    others);
        }
    }

    /** The land around a place of parts that is put at a position without a search. */
    public static Relief around(Request request, Recipe recipe, Site site, BlockPos origin) {
        return LargeSite.around(request, recipe, site, origin);
    }

    /**
     * @param site what the planner gets
     * @param origin the site's corner with the lowest x and z, at the entrance's floor
     * @param relief the land around it, for a place of parts
     */
    public record Found(Site site, BlockPos origin, Optional<Relief> relief) {
        public Found(Site site, BlockPos origin) {
            this(site, origin, Optional.empty());
        }
    }

    /**
     * A site, or why there is none.
     *
     * @param refused why each position that was tried won't do, or the one reason why none was
     * @param columns how many columns the generator was asked for
     */
    public record Result(Optional<Found> found, List<String> refused, int columns) {
        static Result none(String reason, int columns) {
            return new Result(Optional.empty(), List.of(reason), columns);
        }

        /** Why there is none; empty if there is one. */
        public String reason() {
            return found.isPresent() ? "" : refused.get(refused.size() - 1);
        }
    }

    private static final Map<RandomState, BlockPos> SPAWNS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SiteFinder() {}

    public static Result find(Request request, Recipe recipe) {
        return find(
                request, recipe.id(), recipe.poi(), recipe.assembly().map(Recipe.Assembly::file));
    }

    public static Result find(Request request, String id, Poi poi) {
        return find(request, id, poi, Optional.empty());
    }

    private static Result find(Request request, String id, Poi poi, Optional<Parts> parts) {
        return Timing.timed(
                parts.isPresent() ? "large site search" : "site search",
                () -> search(request, id, poi, parts));
    }

    private static Result search(Request request, String id, Poi poi, Optional<Parts> parts) {
        SiteRules rules = poi.site();
        Optional<String> wrong = SiteKinds.check(rules);
        if (wrong.isPresent()) {
            return Result.none(wrong.get(), 0);
        }
        return find(request, id, poi, parts, SiteKinds.get(rules.kind()).orElseThrow());
    }

    private static <S> Result find(
            Request request, String id, Poi poi, Optional<Parts> parts, SiteKind<S> kind) {
        SiteRules rules = poi.site();
        Optional<Map.Entry<ResourceLocation, LevelStem>> dimension = dimension(request);
        if (!rules.dimensions().isEmpty()) {
            if (dimension.isEmpty()) {
                return Result.none("the generator belongs to no known dimension", 0);
            }
            String name = dimension.get().getKey().toString();
            if (!rules.dimensions().contains(name)) {
                return Result.none("not in " + name, 0);
            }
        }
        boolean ceiling =
                dimension.map(entry -> entry.getValue().type().value().hasCeiling()).orElse(false);
        if (!rules.biomes().isEmpty()
                && request.generator().getBiomeSource().possibleBiomes().stream()
                        .noneMatch(biome -> allows(rules, biome))) {
            return Result.none("wrong biome: none of them is in this dimension", 0);
        }
        ChunkPos chunk = request.chunk();
        if (rules.apart() > 0) {
            if (request.others() == null) {
                return Result.none("apart is set, but where other places are isn't known", 0);
            }
            if (crowded(request, rules.apart())) {
                return Result.none("too close to another place", 0);
            }
        }
        if (rules.spawnDistance() > 0) {
            BlockPos spawn =
                    SPAWNS.computeIfAbsent(
                            request.random(), random -> random.sampler().findSpawnPosition());
            long dx = chunk.getMiddleBlockX() - spawn.getX();
            long dz = chunk.getMiddleBlockZ() - spawn.getZ();
            if (dx * dx + dz * dz < (long) rules.spawnDistance() * rules.spawnDistance()) {
                return Result.none("too close to the world spawn", 0);
            }
        }

        if (parts.isPresent()) {
            return LargeSite.find(
                    request,
                    poi,
                    parts.get(),
                    dimension.map(e -> e.getKey().toString()).orElse(""),
                    new Random(mix(mix(mix(request.seed()) ^ chunk.toLong()) ^ id.hashCode())));
        }
        S settings = SiteKinds.read(kind, rules.settings()).getOrThrow();
        Terrain terrain =
                new Terrain(request.generator(), request.heights(), request.random(), MOST_COLUMNS);
        Random random = new Random(mix(mix(mix(request.seed()) ^ chunk.toLong()) ^ id.hashCode()));
        var size = poi.size();
        int width = between(random, size.width().min(), size.width().max());
        int length = between(random, size.length().min(), size.length().max());
        List<String> refusals = new ArrayList<>();
        try {
            for (int candidate = 0; candidate < kind.tries(); candidate++) {
                // Later tries are further off and smaller, down to the smallest the poi allows.
                int reach = candidate == 0 ? 4 : 24;
                int shrunkWidth = shrink(width, size.width().min(), candidate);
                int shrunkLength = shrink(length, size.length().min(), candidate);
                SiteKind.Footprint area =
                        new SiteKind.Footprint(
                                chunk.getMiddleBlockX()
                                        + between(random, -reach, reach)
                                        - shrunkWidth / 2,
                                chunk.getMiddleBlockZ()
                                        + between(random, -reach, reach)
                                        - shrunkLength / 2,
                                shrunkWidth,
                                shrunkLength,
                                size.height().min(),
                                size.height().max(),
                                ceiling);
                Random own = new Random(random.nextLong());
                // A few biomes cost less than one column.
                if (!biomeMayDo(request, rules, area)) {
                    refusals.add("wrong biome");
                    continue;
                }
                SiteKind.Verdict verdict = kind.judge(area, terrain, settings, own);
                if (verdict instanceof SiteKind.Refused refused) {
                    refusals.add(refused.reason());
                    continue;
                }
                SiteKind.Spot spot = (SiteKind.Spot) verdict;
                if (rules.minY().filter(min -> spot.floorY() < min).isPresent()
                        || rules.maxY().filter(max -> spot.floorY() > max).isPresent()) {
                    refusals.add("the floor at y " + spot.floorY() + " is outside min_y and max_y");
                    continue;
                }
                BlockPos origin = new BlockPos(area.x(), spot.floorY(), area.z());
                if (!allowedBiome(request, rules, area, spot.floorY())) {
                    refusals.add("wrong biome");
                    continue;
                }
                Site site =
                        new Site(
                                rules.kind(),
                                area.width(),
                                area.length(),
                                spot.height(),
                                spot.entrance(),
                                spot.ground(),
                                dimension.map(e -> e.getKey().toString()).orElse(""),
                                climate(
                                        request.generator().getBiomeSource(),
                                        request.random(),
                                        origin.offset(area.width() / 2, 0, area.length() / 2)));
                return new Result(Optional.of(new Found(site, origin)), refusals, terrain.asked());
            }
        } catch (Terrain.OutOfColumns e) {
            refusals.add("the search needed more than " + MOST_COLUMNS + " columns");
        }
        return new Result(Optional.empty(), refusals, terrain.asked());
    }

    /**
     * Of two tried chunks closer than {@code apart}, the one with the lower number goes first. The
     * other gives way even if the first finds no site, so that no answer depends on another search.
     */
    private static boolean crowded(Request request, int apart) {
        ChunkPos here = request.chunk();
        long own = mix(mix(request.seed()) ^ here.toLong());
        for (ChunkPos other : request.others().near(here, (apart + 15) / 16)) {
            long dx = (long) (other.x - here.x) * 16;
            long dz = (long) (other.z - here.z) * 16;
            if (!other.equals(here)
                    && dx * dx + dz * dz < (long) apart * apart
                    && mix(mix(request.seed()) ^ other.toLong()) < own) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether an allowed biome is above or below the middle of the place, at any height its floor
     * could have. If not, no answer of the kind of site could change that.
     */
    private static boolean biomeMayDo(Request request, SiteRules rules, SiteKind.Footprint area) {
        if (rules.biomes().isEmpty()) {
            return true;
        }
        int bottom = request.heights().getMinBuildHeight();
        int top = request.heights().getMaxBuildHeight();
        int lowest = Math.max(bottom, rules.minY().orElse(bottom)) >> 2;
        int highest = Math.min(top, rules.maxY().orElse(top)) >> 2;
        // From the sea up and then down, as the land is mostly near it.
        int sea = request.generator().getSeaLevel() >> 2;
        for (int y = Math.max(sea, lowest); y <= highest; y++) {
            if (allowedBiome(request, rules, area, y << 2)) {
                return true;
            }
        }
        for (int y = Math.min(sea - 1, highest); y >= lowest; y--) {
            if (allowedBiome(request, rules, area, y << 2)) {
                return true;
            }
        }
        return false;
    }

    static boolean allowedBiome(Request request, SiteRules rules, SiteKind.Footprint area, int y) {
        if (rules.biomes().isEmpty()) {
            return true;
        }
        Holder<Biome> biome =
                request.generator()
                        .getBiomeSource()
                        .getNoiseBiome(
                                (area.x() + area.width() / 2) >> 2,
                                y >> 2,
                                (area.z() + area.length() / 2) >> 2,
                                request.random().sampler());
        return allows(rules, biome);
    }

    /** Sample the same column for previews and world generation, without loading it. */
    public static Climate climate(BiomeSource source, RandomState random, BlockPos middle) {
        Holder<Biome> biome =
                source.getNoiseBiome(
                        middle.getX() >> 2,
                        middle.getY() >> 2,
                        middle.getZ() >> 2,
                        random.sampler());
        if (biome.is(Biomes.DESERT)) {
            return Climate.DESERT;
        }
        return biome.value().coldEnoughToSnow(middle) ? Climate.COLD : Climate.MILD;
    }

    private static boolean allows(SiteRules rules, Holder<Biome> biome) {
        return rules.biomes().stream()
                .anyMatch(name ->
                        name.startsWith("#")
                                ? biome.is(
                                        TagKey.create(
                                                Registries.BIOME,
                                                ResourceLocation.parse(name.substring(1))))
                                : biome.is(ResourceLocation.parse(name)));
    }

    /** The dimension that uses this very generator. */
    private static Optional<Map.Entry<ResourceLocation, LevelStem>> dimension(Request request) {
        Optional<Registry<LevelStem>> stems = request.registries().registry(Registries.LEVEL_STEM);
        return stems.flatMap(registry ->
                registry.entrySet().stream()
                        .filter(entry -> entry.getValue().generator() == request.generator())
                        .map(entry -> Map.entry(entry.getKey().location(), entry.getValue()))
                        .findFirst());
    }

    private static int shrink(int size, int smallest, int candidate) {
        return size - (size - smallest) * Math.min(candidate, SMALLEST) / SMALLEST;
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    /** SplitMix64's mixing, so that seeds and chunks next to each other give unrelated numbers. */
    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
