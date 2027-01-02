package io.github.virtuouz.slop.poi.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

/**
 * Works out where other structures will stand, as generating their chunks would, without loading or
 * making any chunk. Strongholds are not known to it: where they are is only in the level.
 */
public final class OtherStructures {
    /** Blocks that the pieces of a structure can be away from its start, by the game's limit. */
    private static final int REACH = 8;

    /** Set while another structure is worked out, so that two large places don't ask in turns. */
    private static final ThreadLocal<Boolean> LOOKING = ThreadLocal.withInitial(() -> false);

    /** What generating a structure's start takes. */
    public record World(
            RegistryAccess registries,
            ChunkGenerator generator,
            BiomeSource biomes,
            RandomState random,
            StructureTemplateManager templates,
            long seed,
            LevelHeightAccessor heights) {
        static World of(Structure.GenerationContext context) {
            return new World(
                    context.registryAccess(),
                    context.chunkGenerator(),
                    context.biomeSource(),
                    context.randomState(),
                    context.structureTemplateManager(),
                    context.seed(),
                    context.heightAccessor());
        }
    }

    /** The structure that a set gives a chunk. */
    public record Drawn(StructureSet.StructureSelectionEntry entry, StructureStart start) {}

    private record Key(RandomSpreadStructurePlacement placement, ChunkPos chunk) {}

    private final World world;
    private final ChunkPos own;
    private final Map<Key, List<BoundingBox>> known = new HashMap<>();

    /**
     * Whether it is a scene that looks. A place of rooms doesn't look for scenes: they give way.
     */
    private final boolean scene;

    OtherStructures(Structure.GenerationContext context) {
        this(context, false);
    }

    OtherStructures(Structure.GenerationContext context, boolean scene) {
        this.world = World.of(context);
        this.own = context.chunkPos();
        this.scene = scene;
    }

    /**
     * Which structure of a set generating this chunk would give, chosen as {@code
     * ChunkGenerator.createStructures} chooses. Null once none is left that matters.
     */
    @Nullable
    public static Drawn draw(
            World world,
            List<StructureSet.StructureSelectionEntry> entries,
            ChunkPos chunk,
            Predicate<StructureSet.StructureSelectionEntry> matters) {
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(entries);
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(world.seed(), chunk.x, chunk.z);
        int total = 0;
        for (var entry : left) {
            total += entry.weight();
        }
        while (left.stream().anyMatch(matters)) {
            int index = 0;
            if (entries.size() > 1) {
                int roll = random.nextInt(total);
                for (var entry : left) {
                    roll -= entry.weight();
                    if (roll < 0) {
                        break;
                    }
                    index++;
                }
            }
            var entry = left.remove(index);
            total -= entry.weight();
            Structure structure = entry.structure().value();
            StructureStart start =
                    structure.generate(
                            world.registries(),
                            world.generator(),
                            world.biomes(),
                            world.random(),
                            world.templates(),
                            world.seed(),
                            chunk,
                            0,
                            world.heights(),
                            structure.biomes()::contains);
            if (start.isValid()) {
                return new Drawn(entry, start);
            }
        }
        return null;
    }

    /** Whether a piece of another structure will be in the box. */
    boolean in(BoundingBox box) {
        if (LOOKING.get()) {
            return false;
        }
        LOOKING.set(true);
        try {
            Set<Holder<Biome>> here = world.biomes().possibleBiomes();
            for (StructureSet set : world.registries().registryOrThrow(Registries.STRUCTURE_SET)) {
                if (set.placement() instanceof RandomSpreadStructurePlacement placement
                        && set.structures().stream().anyMatch(entry -> matters(entry, here))
                        && (scene || !holds(set, SceneStructure.class))
                        && in(box, set, placement, here)) {
                    return true;
                }
            }
            return false;
        } finally {
            LOOKING.set(false);
        }
    }

    /** Fossils and the like are decoration, and too many to go around. */
    private static boolean matters(
            StructureSet.StructureSelectionEntry entry, Set<Holder<Biome>> here) {
        Structure structure = entry.structure().value();
        return structure.step() != GenerationStep.Decoration.UNDERGROUND_DECORATION
                && structure.biomes().stream().anyMatch(here::contains);
    }

    private boolean in(
            BoundingBox box,
            StructureSet set,
            RandomSpreadStructurePlacement placement,
            Set<Holder<Biome>> here) {
        int spacing = placement.spacing();
        int minX = (box.minX() >> 4) - REACH;
        int maxX = (box.maxX() >> 4) + REACH;
        int minZ = (box.minZ() >> 4) - REACH;
        int maxZ = (box.maxZ() >> 4) + REACH;
        for (int x = Math.floorDiv(minX, spacing); x <= Math.floorDiv(maxX, spacing); x++) {
            for (int z = Math.floorDiv(minZ, spacing); z <= Math.floorDiv(maxZ, spacing); z++) {
                ChunkPos chunk =
                        placement.getPotentialStructureChunk(
                                world.seed(), x * spacing, z * spacing);
                if (chunk.x < minX
                        || chunk.x > maxX
                        || chunk.z < minZ
                        || chunk.z > maxZ
                        || !placement.applyAdditionalChunkRestrictions(
                                chunk.x, chunk.z, world.seed())) {
                    continue;
                }
                List<BoundingBox> pieces =
                        known.computeIfAbsent(
                                new Key(placement, chunk), key -> pieces(set, chunk, here));
                if (pieces.stream().anyMatch(box::intersects)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean holds(StructureSet set, Class<? extends Structure> kind) {
        return set.structures().stream()
                .anyMatch(entry -> kind.isInstance(entry.structure().value()));
    }

    private List<BoundingBox> pieces(StructureSet set, ChunkPos chunk, Set<Holder<Biome>> here) {
        if (chunk.equals(own)) {
            // The place itself is this chunk's structure of its set. Another set's would be new.
            if (holds(set, scene ? SceneStructure.class : PoiStructure.class)) {
                return List.of();
            }
        }
        Drawn drawn = draw(world, set.structures(), chunk, entry -> matters(entry, here));
        if (drawn == null) {
            return List.of();
        }
        if (drawn.entry().structure().value() instanceof PoiStructure
                && PoiStructure.large(drawn.start())
                && !first(chunk)) {
            // Of two large places one gives way, and the other must not do so too.
            return List.of();
        }
        return drawn.start().getPieces().stream().map(StructurePiece::getBoundingBox).toList();
    }

    private boolean first(ChunkPos other) {
        long a = mixed(own);
        long b = mixed(other);
        return a == b ? other.toLong() < own.toLong() : b < a;
    }

    private long mixed(ChunkPos chunk) {
        long value = (world.seed() ^ chunk.toLong()) * 0xBF58476D1CE4E5B9L;
        return value ^ value >>> 31;
    }
}
