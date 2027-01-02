package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Settings;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * The game's random spread, with the distance taken from the settings. It stays one of those, so
 * that {@code /locate} can search it.
 */
public final class PoiPlacement extends RandomSpreadStructurePlacement {
    static final MapCodec<PoiPlacement> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    placementCodec(instance)
                            .and(
                                    Settings.Tier.CODEC
                                            .optionalFieldOf("tier", Settings.Tier.PLACE)
                                            .forGetter(p -> p.tier))
                            .apply(instance, PoiPlacement::new));

    private final Settings.Tier tier;

    @SuppressWarnings("deprecation") // the game still reads the exclusion zone
    private PoiPlacement(
            Vec3i locateOffset,
            FrequencyReductionMethod method,
            float frequency,
            int salt,
            Optional<ExclusionZone> exclusionZone,
            Settings.Tier tier) {
        // The spacing and separation given here are never used.
        super(locateOffset, method, frequency, salt, exclusionZone, 2, 1, RandomSpreadType.LINEAR);
        this.tier = tier;
    }

    @Override
    public int spacing() {
        return SlopPoi.settings().distance(tier);
    }

    @Override
    public int separation() {
        return spacing() / 3;
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        // Read once: the settings can change while this runs.
        int spacing = spacing();
        return new RandomSpreadStructurePlacement(spacing, spacing / 3, spreadType(), salt())
                .getPotentialStructureChunk(seed, x, z);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        return SlopPoi.settings().enabled() && super.isPlacementChunk(state, x, z);
    }

    @Override
    public StructurePlacementType<?> type() {
        return PoiWorld.PLACEMENT;
    }
}
