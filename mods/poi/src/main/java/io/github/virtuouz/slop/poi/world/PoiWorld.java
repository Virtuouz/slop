package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Where the planner meets the world. None of these types are sent to players.
 *
 * <p>The three parts that other steps of the engine replace are {@link #SITES}, {@link #PLANNER}
 * and {@link #BUILDER}. They are used by many threads at once and must not change anything of their
 * own.
 */
public final class PoiWorld {
    public static final SiteFinder SITES = new SimpleSiteFinder();

    /**
     * Until there are steps for walls and rooms, every place gets the same hand-written building.
     */
    public static final Planner PLANNER = Planner.standard().after("map", new TestBuildingStep());

    public static final Builder BUILDER = new PlainBuilder();

    public static final StructureType<PoiStructure> STRUCTURE = () -> PoiStructure.CODEC;
    public static final StructurePieceType PIECE =
            (StructurePieceType.ContextlessType) PlanPiece::new;
    public static final StructurePlacementType<PoiPlacement> PLACEMENT = () -> PoiPlacement.CODEC;

    private PoiWorld() {}

    public static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("place"), STRUCTURE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("place"), PIECE);
        Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, id("spread"), PLACEMENT);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, path);
    }
}
