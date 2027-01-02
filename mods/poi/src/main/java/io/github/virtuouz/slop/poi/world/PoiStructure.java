package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Settings;
import io.github.virtuouz.slop.poi.impl.Timing;
import io.github.virtuouz.slop.poi.locate.ServerWait;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.site.Refusals;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import io.github.virtuouz.slop.poi.world.outside.Surveyor;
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
import net.minecraft.world.level.levelgen.structure.StructureStart;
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

    /** Wider ones are landmarks, which aren't drawn among ordinary places. */
    private static final int ORDINARY = 48;

    /** How many chunks from its start the game still looks for a structure. */
    private static final int REACH = 8;

    /**
     * How far beyond its pieces a place may draw: the path, a way down and what sticks out of the
     * walls. Only which chunks are asked to build depends on it, not how the land is shaped.
     */
    private static final int BEYOND = 32;

    /** How far what sticks out of the walls goes. */
    private static final int OVERHANG = 7;

    private final String site;

    /** Only these, or every place of this site that is a single building if empty. */
    private final List<ResourceLocation> pois;

    private PoiStructure(StructureSettings settings, String site, List<ResourceLocation> pois) {
        super(settings);
        this.site = site;
        this.pois = pois;
    }

    /**
     * Whether any {@code poi} file can ever be built here. A place of parts needs far more room
     * than others, so it isn't thrown in with them, and neither is a dungeon of that size: a
     * structure has to name it, and its own set then says how often it comes.
     */
    private boolean wanted(Recipe recipe) {
        return recipe.poi().site().kind().equals(site)
                && (pois.contains(ResourceLocation.parse(recipe.id()))
                        || pois.isEmpty()
                                && recipe.assembly().isEmpty()
                                && recipe.poi().size().width().max() <= ORDINARY);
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

    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        return box.inflatedBy(BEYOND);
    }

    /**
     * The search for a site is by far the most expensive part, so it only runs once the biomes here
     * could do.
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ServerWait.check();
        Settings settings = SlopPoi.settings();
        List<Recipe> left =
                new ArrayList<>(
                        SlopPoi.catalog().recipes().values().stream()
                                .filter(recipe -> wanted(recipe) && settings.allows(recipe.id()))
                                .toList());
        if (left.isEmpty() || !biomesMayDo(context)) {
            return Optional.empty();
        }
        BlockPos center =
                context.chunkPos().getMiddleBlockPosition(context.chunkGenerator().getSeaLevel());
        PlaceRules region = PlaceRules.at(context.biomeSource(), context.randomState(), center);
        left.removeIf(recipe -> !region.allows(recipe));
        if (left.isEmpty()) {
            return Optional.empty();
        }
        OtherStructures others = new OtherStructures(context);
        SiteFinder.Request request =
                SiteFinder.Request.of(context, others(context)).besides(others::in);
        for (int tried = 0; tried < TRIES && !left.isEmpty(); tried++) {
            Recipe recipe = region.draw(left, context.random());
            SiteFinder.Result result = SiteFinder.find(request, recipe);
            Refusals.count(recipe.id(), result);
            Optional<SiteFinder.Found> found = result.found();
            if (found.isPresent()) {
                SiteFinder.Found spot = found.get();
                BlockPos middle =
                        spot.origin().offset(spot.site().width() / 2, 0, spot.site().length() / 2);
                // Places of parts have looked already. Older files without an apron stay as they
                // were.
                if (recipe.assembly().isEmpty()
                        && recipe.poi().site().settings().has("apron")
                        && others.in(
                                BoundingBox.fromCorners(
                                        spot.origin(),
                                        spot.origin()
                                                .offset(
                                                        spot.site().width(),
                                                        spot.site().height(),
                                                        spot.site().length())))) {
                    continue;
                }
                PlaceRules rules =
                        PlaceRules.at(context.biomeSource(), context.randomState(), middle);
                if (!rules.allows(recipe)) {
                    continue;
                }
                if (!rules.keeps(context.seed(), context.chunkPos())) {
                    return Optional.empty();
                }
                return Optional.of(
                        new GenerationStub(
                                middle, pieces -> plan(context, recipe, spot, rules, pieces)));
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

    private void plan(
            GenerationContext context,
            Recipe recipe,
            SiteFinder.Found spot,
            PlaceRules rules,
            StructurePiecesBuilder pieces) {
        long seed = context.random().nextLong();
        try {
            Planner.Result result =
                    Timing.timed(
                            "plan",
                            () ->
                                    PoiWorld.planner()
                                            .plan(
                                                    recipe,
                                                    spot.site().withStyles(rules.styles()),
                                                    seed));
            if (result.plan().isEmpty()) {
                SlopPoi.LOGGER.warn(
                        "No plan for {} at {}: {}", recipe.id(), spot.origin(), result.reason());
                return;
            }
            Plan plan = result.plan().get();
            // The finder says where one stands; a plan's y 0 is the floor.
            BlockPos origin = spot.origin().below();
            ChunkPos start = context.chunkPos();
            Setting setting =
                    Surveyor.survey(
                            Surveyor.of(
                                    context.chunkGenerator(),
                                    context.heightAccessor(),
                                    context.randomState(),
                                    origin),
                            recipe,
                            spot.site(),
                            plan,
                            spot.relief(),
                            (x, z) ->
                                    Math.abs(((origin.getX() + x) >> 4) - start.x) < REACH
                                            && Math.abs(((origin.getZ() + z) >> 4) - start.z)
                                                    < REACH);
            SavedPlace place =
                    new SavedPlace(
                            origin,
                            plan,
                            recipe.styles().get(plan.theme().style()),
                            recipe.histories().get(plan.theme().history()),
                            Optional.of(setting.withEdge(rules.top())));
            addPieces(context.chunkPos(), place, pieces);
        } catch (RuntimeException e) {
            // A mistake in a step costs one place, not the world.
            SlopPoi.LOGGER.error("Could not plan {} at {}", recipe.id(), spot.origin(), e);
        }
    }

    /**
     * One piece for each volume of the plan, which is what the ground adapts to, and one for each
     * room, corridor and flight of stairs outside them, with its walls. The first one keeps the
     * whole place.
     */
    private void addPieces(ChunkPos start, SavedPlace place, StructurePiecesBuilder pieces) {
        TerrainAdjustment adaptation = terrainAdaptation();
        boolean onGround =
                adaptation == TerrainAdjustment.BEARD_THIN
                        || adaptation == TerrainAdjustment.BEARD_BOX;
        Plan plan = place.plan();
        if (plan.grounds().isPresent()) {
            // The land is shaped for it by the place itself, so one piece will do.
            BoundingBox area = bounds(place.origin(), plan.grounds().get().area(), 0);
            if (within(start, area.inflatedBy(OVERHANG), place)) {
                pieces.addPiece(new PlanPiece(area, place));
            }
            return;
        }
        List<BoundingBox> volumes =
                plan.volumes().stream()
                        .map(volume -> bounds(place.origin(), volume.box(), 0))
                        .toList();
        List<Box> inner = new ArrayList<>();
        plan.rooms().forEach(room -> inner.add(room.box()));
        plan.doors().forEach(door -> inner.addAll(door.passage()));
        plan.stairs().forEach(stairs -> inner.add(stairs.box()));
        List<BoundingBox> all = new ArrayList<>(volumes);
        inner.stream()
                .map(box -> bounds(place.origin(), box, 1))
                .filter(box -> volumes.stream().noneMatch(volume -> contains(volume, box)))
                .forEach(all::add);

        // The game levels the land for what is built level around the house, as for a house of a
        // village.
        place.setting().stream()
                .flatMap(setting -> setting.around().stands().stream())
                .filter(stand -> !stand.drape())
                .forEach(stand -> all.add(bounds(place.origin(), stand.box(), 0)));

        List<BoundingBox> boxes = new ArrayList<>();
        for (BoundingBox bounds : all) {
            if (!within(start, bounds.inflatedBy(OVERHANG), place)) {
                return;
            }
            // Cellars must not pull the ground down to their own floor.
            int walking = place.origin().getY() + 1;
            boxes.add(
                    onGround
                            ? new BoundingBox(
                                    bounds.minX(),
                                    Math.max(bounds.minY(), walking),
                                    bounds.minZ(),
                                    bounds.maxX(),
                                    Math.max(bounds.maxY(), walking),
                                    bounds.maxZ())
                            : bounds);
        }
        for (int i = 0; i < boxes.size(); i++) {
            pieces.addPiece(new PlanPiece(boxes.get(i), i == 0 ? place : null));
        }
    }

    /** Whether the game would still build all of the box, seen from the start's chunk. */
    private static boolean within(ChunkPos start, BoundingBox drawn, SavedPlace place) {
        if (Math.abs((drawn.minX() >> 4) - start.x) > REACH
                || Math.abs((drawn.maxX() >> 4) - start.x) > REACH
                || Math.abs((drawn.minZ() >> 4) - start.z) > REACH
                || Math.abs((drawn.maxZ() >> 4) - start.z) > REACH) {
            SlopPoi.LOGGER.warn(
                    "{} at {} is too large to be built", place.plan().poi(), place.origin());
            return false;
        }
        return true;
    }

    /** Whether it is the start of a place of parts. */
    static boolean large(StructureStart start) {
        return start.getPieces().get(0) instanceof PlanPiece piece && piece.large();
    }

    private static BoundingBox bounds(BlockPos origin, Box box, int around) {
        BlockPos from = origin.offset(box.from().x(), box.from().y(), box.from().z());
        return new BoundingBox(
                        from.getX(),
                        from.getY(),
                        from.getZ(),
                        from.getX() + box.width() - 1,
                        from.getY() + box.height() - 1,
                        from.getZ() + box.length() - 1)
                .inflatedBy(around);
    }

    private static boolean contains(BoundingBox outer, BoundingBox box) {
        return box.minX() >= outer.minX()
                && box.maxX() <= outer.maxX()
                && box.minY() >= outer.minY()
                && box.maxY() <= outer.maxY()
                && box.minZ() >= outer.minZ()
                && box.maxZ() <= outer.maxZ();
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
