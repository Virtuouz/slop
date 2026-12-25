package io.github.virtuouz.slop.poi.locate;

import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.poi.world.PoiStructure;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

/**
 * The search of {@code /locate structure} for Slop POI's places, in a form that can run beside the
 * server thread. It goes through the same chunks in the same order. For a chunk that was saved it
 * reads what is there; for any other it does what generating the chunk would do, and keeps nothing.
 */
final class Locate {
    /** As far as {@code /locate} looks, in rings of the placement's spacing. */
    static final int RINGS = 100;

    /** One structure set with some of what is asked for. */
    record Spread(
            RandomSpreadStructurePlacement placement,
            Set<Holder<Structure>> wanted,
            List<StructureSet.StructureSelectionEntry> entries) {}

    /** All the search uses. No level: what is here is also used by the threads that make chunks. */
    record Input(
            ChunkGenerator generator,
            BiomeSource biomes,
            RandomState random,
            RegistryAccess registries,
            StructureTemplateManager templates,
            ChunkGeneratorStructureState state,
            ChunkScanAccess saved,
            LevelHeightAccessor heights,
            long seed,
            boolean generates,
            BlockPos from,
            List<Spread> spreads) {}

    /**
     * @param found where the place is, as {@code /locate} says it, or null
     * @param blocks about how far was looked, if nothing was found
     */
    record Answer(@Nullable Pair<BlockPos, Holder<Structure>> found, int blocks) {}

    private static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Stopped() {
            super(null, null, false, false);
        }
    }

    private Locate() {}

    static boolean isPlace(Structure structure) {
        return structure instanceof PoiStructure;
    }

    /** Call on the server thread. */
    static Input copy(ServerLevel level, HolderSet<Structure> structures, BlockPos from) {
        var source = level.getChunkSource();
        ChunkGeneratorStructureState state = source.getGeneratorState();
        // Built as the game builds it, so that ties between sets end the same way.
        Map<StructurePlacement, Set<Holder<Structure>>> placements = new Object2ObjectArrayMap<>();
        for (Holder<Structure> structure : structures) {
            if (isPlace(structure.value())) {
                for (StructurePlacement placement : state.getPlacementsForStructure(structure)) {
                    placements
                            .computeIfAbsent(placement, unused -> new ObjectArraySet<>())
                            .add(structure);
                }
            }
        }
        List<Spread> spreads = new ArrayList<>();
        placements.forEach((placement, wanted) -> {
            if (placement instanceof RandomSpreadStructurePlacement spread) {
                state.possibleStructureSets().stream()
                        .filter(set -> set.value().placement() == placement)
                        .forEach(set ->
                                spreads.add(new Spread(spread, wanted, set.value().structures())));
            }
        });
        return new Input(
                source.getGenerator(),
                source.getGenerator().getBiomeSource(),
                source.randomState(),
                level.registryAccess(),
                level.getStructureManager(),
                state,
                level.getChunkSource().chunkScanner(),
                LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight()),
                level.getSeed(),
                level.getServer().getWorldData().worldGenOptions().generateStructures(),
                from,
                List.copyOf(spreads));
    }

    /** The nearest, or an answer without one; null if it was cancelled. */
    @Nullable
    static Answer search(Input in, Searches.Cancel cancel) {
        try {
            return nearest(in, cancel);
        } catch (Stopped e) {
            return null;
        }
    }

    private static Answer nearest(Input in, Searches.Cancel cancel) {
        int chunkX = SectionPos.blockToSectionCoord(in.from().getX());
        int chunkZ = SectionPos.blockToSectionCoord(in.from().getZ());
        int furthest = 0;
        for (Spread spread : in.spreads()) {
            furthest = Math.max(furthest, spread.placement().spacing());
        }
        for (int ring = 0; ring <= RINGS && !in.spreads().isEmpty(); ring++) {
            Pair<BlockPos, Holder<Structure>> best = null;
            double distance = Double.MAX_VALUE;
            for (Spread spread : in.spreads()) {
                var found = onRing(in, spread, chunkX, chunkZ, ring, cancel);
                if (found != null && in.from().distSqr(found.getFirst()) < distance) {
                    distance = in.from().distSqr(found.getFirst());
                    best = found;
                }
            }
            if (best != null) {
                return new Answer(best, 0);
            }
        }
        return new Answer(null, RINGS * furthest * 16);
    }

    /** The first one on a ring of spots, which is not always the nearest one on it. */
    @Nullable
    private static Pair<BlockPos, Holder<Structure>> onRing(
            Input in, Spread spread, int chunkX, int chunkZ, int ring, Searches.Cancel cancel) {
        RandomSpreadStructurePlacement placement = spread.placement();
        int spacing = placement.spacing();
        for (int x = -ring; x <= ring; x++) {
            for (int z = -ring; z <= ring; z++) {
                if (Math.abs(x) != ring && Math.abs(z) != ring) {
                    continue;
                }
                if (cancel.cancelled()) {
                    throw new Stopped();
                }
                ChunkPos chunk =
                        placement.getPotentialStructureChunk(
                                in.seed(), chunkX + spacing * x, chunkZ + spacing * z);
                Holder<Structure> there = at(in, spread, chunk, cancel);
                if (there != null) {
                    return Pair.of(placement.getLocatePos(chunk), there);
                }
            }
        }
        return null;
    }

    @Nullable
    private static Holder<Structure> at(
            Input in, Spread spread, ChunkPos chunk, Searches.Cancel cancel) {
        CompoundTag starts = savedStarts(in, chunk, cancel);
        if (starts != null) {
            for (Holder<Structure> wanted : spread.wanted()) {
                String id = wanted.unwrapKey().orElseThrow().location().toString();
                if (starts.contains(id, Tag.TAG_COMPOUND)
                        && !starts.getCompound(id).getString("id").equals("INVALID")) {
                    return wanted;
                }
            }
            return null;
        }
        if (!in.generates() || !spread.placement().isStructureChunk(in.state(), chunk.x, chunk.z)) {
            return null;
        }
        return generated(in, spread, chunk);
    }

    /** What the saved chunk has, or null if it was never saved. */
    @Nullable
    private static CompoundTag savedStarts(Input in, ChunkPos chunk, Searches.Cancel cancel) {
        CollectFields fields =
                new CollectFields(new FieldSelector("structures", CompoundTag.TYPE, "starts"));
        Future<Void> read = cancel.unlessCancelled(() -> in.saved().scanChunk(chunk, fields));
        if (read == null) {
            throw new Stopped();
        }
        while (true) {
            try {
                read.get(100, TimeUnit.MILLISECONDS);
                break;
            } catch (TimeoutException e) {
                // A server that stopped may never answer.
                if (cancel.cancelled()) {
                    throw new Stopped();
                }
            } catch (InterruptedException e) {
                throw new Stopped();
            } catch (ExecutionException e) {
                throw new IllegalStateException("Could not read the chunk " + chunk, e);
            }
        }
        return fields.getResult() instanceof CompoundTag root
                        && root.getCompound("structures").contains("starts", Tag.TAG_COMPOUND)
                ? root.getCompound("structures").getCompound("starts")
                : null;
    }

    /**
     * Which of the wanted ones generating this chunk would give it. A set gives a chunk one
     * structure, chosen as {@code ChunkGenerator.createStructures} chooses.
     */
    @Nullable
    private static Holder<Structure> generated(Input in, Spread spread, ChunkPos chunk) {
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(spread.entries());
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(in.seed(), chunk.x, chunk.z);
        int total = 0;
        for (var entry : left) {
            total += entry.weight();
        }
        // Once none of the wanted ones is left, the others don't matter.
        while (left.stream().anyMatch(entry -> spread.wanted().contains(entry.structure()))) {
            int index = 0;
            if (spread.entries().size() > 1) {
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
            boolean valid =
                    structure
                            .generate(
                                    in.registries(),
                                    in.generator(),
                                    in.biomes(),
                                    in.random(),
                                    in.templates(),
                                    in.seed(),
                                    chunk,
                                    0,
                                    in.heights(),
                                    structure.biomes()::contains)
                            .isValid();
            if (valid) {
                return spread.wanted().contains(entry.structure()) ? entry.structure() : null;
            }
        }
        return null;
    }
}
