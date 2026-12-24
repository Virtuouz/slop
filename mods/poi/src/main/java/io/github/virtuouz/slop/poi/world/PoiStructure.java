package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Settings;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jetbrains.annotations.Nullable;

/**
 * All places of one kind of site. Which {@code poi} file is built is chosen for each spot.
 *
 * <p>The whole plan is made with the structure's start and saved in it. Each chunk then builds its
 * own part of it.
 */
public final class PoiStructure extends Structure {
    static final MapCodec<PoiStructure> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                                    settingsCodec(instance),
                                    Codec.STRING.fieldOf("site").forGetter(s -> s.site),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("pois", List.of())
                                            .forGetter(s -> s.pois))
                            .apply(instance, PoiStructure::new));

    /** How many places are searched for before a spot is given up. */
    private static final int TRIES = 3;

    /** How many chunks from its start the game still looks for a structure. */
    private static final int REACH = 8;

    private final String site;

    /** Only these, or every place of this site if empty. */
    private final List<ResourceLocation> pois;

    private PoiStructure(StructureSettings settings, String site, List<ResourceLocation> pois) {
        super(settings);
        this.site = site;
        this.pois = pois;
    }

    /** Whether any {@code poi} file can ever be built here. */
    private boolean wanted(Recipe recipe) {
        return recipe.poi().site().kind().equals(site)
                && (pois.isEmpty() || pois.contains(ResourceLocation.parse(recipe.id())));
    }

    /**
     * No biomes at all without files to build, so that the game doesn't even look for spots and
     * {@code /locate} gives up at once. The files can't change while the server runs.
     */
    @Override
    public HolderSet<Biome> biomes() {
        return SlopPoi.catalog().recipes().values().stream().anyMatch(this::wanted)
                ? super.biomes()
                : HolderSet.direct();
    }

    /**
     * The search for a site is by far the most expensive part, so it only runs once the biomes here
     * could do.
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Settings settings = SlopPoi.settings();
        List<Recipe> left =
                new ArrayList<>(
                        SlopPoi.catalog().recipes().values().stream()
                                .filter(recipe -> wanted(recipe) && settings.allows(recipe.id()))
                                .toList());
        if (left.isEmpty() || !biomesMayDo(context)) {
            return Optional.empty();
        }
        SiteFinder.Request request = SiteFinder.Request.of(context, others(context));
        for (int tried = 0; tried < TRIES && !left.isEmpty(); tried++) {
            Recipe recipe = left.remove(choose(left, context.random()));
            Optional<SiteFinder.Found> found = SiteFinder.find(request, recipe).found();
            if (found.isPresent()) {
                SiteFinder.Found spot = found.get();
                BlockPos middle =
                        spot.origin().offset(spot.site().width() / 2, 0, spot.site().length() / 2);
                return Optional.of(
                        new GenerationStub(middle, pieces -> plan(context, recipe, spot, pieces)));
            }
        }
        return Optional.empty();
    }

    /**
     * Whether a biome this structure allows is at the middle of the chunk, at one of a few heights.
     * The game asks again where the site is, but only after the search.
     */
    private boolean biomesMayDo(GenerationContext context) {
        HolderSet<Biome> allowed = biomes();
        int x = QuartPos.fromBlock(context.chunkPos().getMiddleBlockX());
        int z = QuartPos.fromBlock(context.chunkPos().getMiddleBlockZ());
        int sea = context.chunkGenerator().getSeaLevel();
        for (int y : new int[] {sea, sea + 64, context.heightAccessor().getMinBuildHeight() + 24}) {
            Holder<Biome> biome =
                    context.biomeSource()
                            .getNoiseBiome(
                                    x, QuartPos.fromBlock(y), z, context.randomState().sampler());
            if (allowed.contains(biome)) {
                return true;
            }
        }
        return false;
    }

    /** Where else places of this structure's set are tried, for a poi with {@code apart}. */
    @Nullable
    private SiteFinder.Others others(GenerationContext context) {
        return context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(set ->
                        set.structures().stream()
                                .anyMatch(entry -> entry.structure().value() == this))
                .map(StructureSet::placement)
                .filter(RandomSpreadStructurePlacement.class::isInstance)
                .map(placement ->
                        SiteFinder.Others.of(
                                (RandomSpreadStructurePlacement) placement, context.seed()))
                .findFirst()
                .orElse(null);
    }

    /** One of them, a place with rarity 4 a quarter as often as one with 1. */
    private static int choose(List<Recipe> recipes, RandomSource random) {
        double total = recipes.stream().mapToDouble(r -> 1.0 / r.poi().rarity()).sum();
        double roll = random.nextDouble() * total;
        for (int i = 0; i < recipes.size() - 1; i++) {
            roll -= 1.0 / recipes.get(i).poi().rarity();
            if (roll < 0) {
                return i;
            }
        }
        return recipes.size() - 1;
    }

    private void plan(
            GenerationContext context,
            Recipe recipe,
            SiteFinder.Found spot,
            StructurePiecesBuilder pieces) {
        long seed = context.random().nextLong();
        try {
            Planner.Result result = PoiWorld.PLANNER.plan(recipe, spot.site(), seed);
            if (result.plan().isEmpty()) {
                SlopPoi.LOGGER.warn(
                        "No plan for {} at {}: {}", recipe.id(), spot.origin(), result.reason());
                return;
            }
            Plan plan = result.plan().get();
            SavedPlace place =
                    new SavedPlace(
                            spot.origin(),
                            plan,
                            recipe.styles().get(plan.theme().style()),
                            recipe.histories().get(plan.theme().history()));
            addPieces(context.chunkPos(), place, pieces);
        } catch (RuntimeException e) {
            // A mistake in a step costs one place, not the world.
            SlopPoi.LOGGER.error("Could not plan {} at {}", recipe.id(), spot.origin(), e);
        }
    }

    /**
     * One piece for each volume of the plan, which is what the ground adapts to. The first one
     * keeps the whole place.
     */
    private void addPieces(ChunkPos start, SavedPlace place, StructurePiecesBuilder pieces) {
        TerrainAdjustment adaptation = terrainAdaptation();
        boolean onGround =
                adaptation == TerrainAdjustment.BEARD_THIN
                        || adaptation == TerrainAdjustment.BEARD_BOX;
        List<BoundingBox> boxes = new ArrayList<>();
        for (Volume volume : place.plan().volumes()) {
            Box box = volume.box();
            BlockPos from = place.origin().offset(box.from().x(), box.from().y(), box.from().z());
            int bottom = from.getY();
            int top = bottom + box.height() - 1;
            if (onGround) {
                // Cellars must not pull the ground down to their own floor.
                bottom = Math.max(bottom, place.origin().getY());
                top = Math.max(top, bottom);
            }
            BoundingBox bounds =
                    new BoundingBox(
                            from.getX(),
                            bottom,
                            from.getZ(),
                            from.getX() + box.width() - 1,
                            top,
                            from.getZ() + box.length() - 1);
            if (Math.abs((bounds.minX() >> 4) - start.x) > REACH
                    || Math.abs((bounds.maxX() >> 4) - start.x) > REACH
                    || Math.abs((bounds.minZ() >> 4) - start.z) > REACH
                    || Math.abs((bounds.maxZ() >> 4) - start.z) > REACH) {
                SlopPoi.LOGGER.warn(
                        "{} at {} is too large to be built", place.plan().poi(), place.origin());
                return;
            }
            boxes.add(bounds);
        }
        for (int i = 0; i < boxes.size(); i++) {
            pieces.addPiece(new PlanPiece(boxes.get(i), i == 0 ? place : null));
        }
    }

    /** Called once for every chunk the place reaches, after its pieces. */
    @Override
    public void afterPlace(
            WorldGenLevel level,
            StructureManager structures,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox chunk,
            ChunkPos chunkPos,
            PiecesContainer pieces) {
        if (pieces.pieces().get(0) instanceof PlanPiece piece) {
            piece.build(level, chunk);
        }
    }

    @Override
    public StructureType<?> type() {
        return PoiWorld.STRUCTURE;
    }
}
