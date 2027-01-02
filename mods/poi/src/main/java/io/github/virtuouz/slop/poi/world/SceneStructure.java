package io.github.virtuouz.slop.poi.world;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.locate.ServerWait;
import io.github.virtuouz.slop.poi.site.LevelLand;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * A scene: a drawing without rooms that stands on the land. Its pieces are chosen as the game's own
 * {@code minecraft:jigsaw} does. That one takes any spot, even half over a river or in a hillside;
 * this one looks at the land under and around all of it first, tries a few spots nearby, and builds
 * nothing if none will do.
 */
public final class SceneStructure extends Structure {
    static final MapCodec<SceneStructure> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                                    settingsCodec(instance),
                                    StructureTemplatePool.CODEC
                                            .fieldOf("start_pool")
                                            .forGetter(s -> s.pool),
                                    Codec.intRange(1, 7)
                                            .optionalFieldOf("size", 1)
                                            .forGetter(s -> s.size),
                                    Codec.intRange(0, 16)
                                            .optionalFieldOf("max_slope", 3)
                                            .forGetter(s -> s.maxSlope),
                                    Codec.intRange(0, 16)
                                            .optionalFieldOf("max_water", 0)
                                            .forGetter(s -> s.maxWater),
                                    Codec.intRange(0, 16)
                                            .optionalFieldOf("apron", 4)
                                            .forGetter(s -> s.apron))
                            .apply(instance, SceneStructure::new));

    /** How many spots are looked at, and how far from the middle of the chunk. */
    private static final int TRIES = 10;

    private static final int NEAR = 32;

    /** As far as the game still builds and shapes the land for it. */
    private static final int LARGEST = 48;

    private final Holder<StructureTemplatePool> pool;
    private final int size;
    private final int maxSlope;
    private final int maxWater;
    private final int apron;

    private SceneStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> pool,
            int size,
            int maxSlope,
            int maxWater,
            int apron) {
        super(settings);
        this.pool = pool;
        this.size = size;
        this.maxSlope = maxSlope;
        this.maxWater = maxWater;
        this.apron = apron;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ServerWait.check();
        if (!SlopPoi.settings().enabled() || !atHome(context)) {
            return Optional.empty();
        }
        LevelLand land =
                new LevelLand(
                        context.chunkGenerator(), context.heightAccessor(), context.randomState());
        OtherStructures others = new OtherStructures(context, true);
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0);
        for (int tried = 0; tried < TRIES; tried++) {
            BlockPos at =
                    tried == 0
                            ? middle
                            : middle.offset(
                                    context.random().nextIntBetweenInclusive(-NEAR, NEAR),
                                    0,
                                    context.random().nextIntBetweenInclusive(-NEAR, NEAR));
            Optional<GenerationStub> drawn =
                    JigsawPlacement.addPieces(
                            context,
                            pool,
                            Optional.empty(),
                            size,
                            at,
                            false,
                            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),
                            LARGEST,
                            PoolAliasLookup.EMPTY,
                            DimensionPadding.ZERO,
                            LiquidSettings.IGNORE_WATERLOGGING);
            if (drawn.isEmpty()) {
                continue;
            }
            StructurePiecesBuilder pieces = drawn.get().getPiecesBuilder();
            if (pieces.isEmpty()) {
                continue;
            }
            BoundingBox box = pieces.getBoundingBox();
            OptionalInt floor =
                    land.floor(
                            new LevelLand.Area(box.minX(), box.minZ(), box.maxX(), box.maxZ()),
                            apron,
                            maxSlope,
                            maxWater);
            if (floor.isEmpty() || others.in(box.inflatedBy(apron))) {
                continue;
            }
            // The game put it at the height of its middle column; the middle height suits more.
            BlockPos start = drawn.get().position();
            int up =
                    floor.getAsInt()
                            - context.chunkGenerator()
                                    .getFirstFreeHeight(
                                            start.getX(),
                                            start.getZ(),
                                            Heightmap.Types.WORLD_SURFACE_WG,
                                            context.heightAccessor(),
                                            context.randomState());
            pieces.build().pieces().forEach(piece -> piece.move(0, up, 0));
            return Optional.of(new GenerationStub(start.above(up), Either.right(pieces)));
        }
        return Optional.empty();
    }

    /** The game asks for the biome only after the search, which costs more. */
    private boolean atHome(GenerationContext context) {
        BlockPos middle =
                context.chunkPos().getMiddleBlockPosition(context.chunkGenerator().getSeaLevel());
        return biomes().contains(
                        context.biomeSource()
                                .getNoiseBiome(
                                        QuartPos.fromBlock(middle.getX()),
                                        QuartPos.fromBlock(middle.getY()),
                                        QuartPos.fromBlock(middle.getZ()),
                                        context.randomState().sampler()));
    }

    @Override
    public StructureType<?> type() {
        return PoiWorld.SCENE;
    }
}
