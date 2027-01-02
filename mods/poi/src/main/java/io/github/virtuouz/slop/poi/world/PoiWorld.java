package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Where the planner meets the world. None of these types are sent to players.
 *
 * <p>The two parts that can be replaced are the planner, with {@link #use}, and {@link #BUILDER}.
 * They are used by many threads at once and must not change anything of their own.
 */
public final class PoiWorld {
    private static volatile Planner planner = Planner.standard();

    public static final Builder BUILDER = new OutsideBuilder(new PlainBuilder());

    public static final StructureType<PoiStructure> STRUCTURE = () -> PoiStructure.CODEC;
    public static final StructureType<SceneStructure> SCENE = () -> SceneStructure.CODEC;
    public static final StructurePieceType PIECE =
            (StructurePieceType.ContextlessType) PlanPiece::new;
    public static final StructurePlacementType<PoiPlacement> PLACEMENT = () -> PoiPlacement.CODEC;

    private PoiWorld() {}

    /** What plans the places. */
    public static Planner planner() {
        return planner;
    }

    /** Plans with other steps, such as ones that add to {@link #planner}. While the game starts. */
    public static void use(Planner changed) {
        planner = changed;
    }

    public static void register() {
        BossSlotTicker.register();
        KeyLoot.register();
        WayLeaves.register();
        Watch.register();
        Locks.register();
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("place"), STRUCTURE);
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("scene"), SCENE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("place"), PIECE);
        Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, id("spread"), PLACEMENT);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, path);
    }
}
