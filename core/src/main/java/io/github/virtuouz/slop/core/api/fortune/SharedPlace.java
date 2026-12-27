package io.github.virtuouz.slop.core.api.fortune;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * A place whose visitors belong together, however large it is: a structure of the tag {@code
 * slop_core:shared_place}. A mod or data pack adds its own to that tag and needs nothing else.
 *
 * @param structure what it is
 * @param start the chunk it begins in, which tells two of a kind apart
 * @param bounds around all of it, with its yards
 */
public record SharedPlace(Structure structure, ChunkPos start, BoundingBox bounds) {
    public static final TagKey<Structure> TAG =
            TagKey.create(
                    Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath("slop_core", "shared_place"));

    /** The place around this spot. It may load the chunk, so ask where a player is. */
    public static Optional<SharedPlace> at(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (StructureStart start :
                level.structureManager()
                        .startsForStructure(
                                new ChunkPos(pos),
                                structure -> registry.wrapAsHolder(structure).is(TAG))) {
            // Not the structure's own box, which may reach far beyond its walls.
            Optional<BoundingBox> bounds =
                    BoundingBox.encapsulatingBoxes(
                            start.getPieces().stream().map(StructurePiece::getBoundingBox)
                                    ::iterator);
            if (bounds.isPresent() && bounds.get().isInside(pos)) {
                return Optional.of(
                        new SharedPlace(start.getStructure(), start.getChunkPos(), bounds.get()));
            }
        }
        return Optional.empty();
    }

    /** Whether both are the same one. */
    public boolean is(SharedPlace other) {
        return structure == other.structure && start.equals(other.start);
    }
}
