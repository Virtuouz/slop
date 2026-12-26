package io.github.virtuouz.slop.core.impl.world;

import io.github.virtuouz.slop.core.api.jobs.Cancel;
import io.github.virtuouz.slop.core.api.jobs.Jobs;
import io.github.virtuouz.slop.core.api.jobs.Snapshot;
import io.github.virtuouz.slop.core.api.world.StructureSearch.Place;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/**
 * The search behind {@link io.github.virtuouz.slop.core.api.world.StructureSearch}. It lists every
 * spot where a structure is tried, nearest first, and looks at one after the other until one has
 * something. A job ends after a few milliseconds and the next one goes on from there.
 */
public final class StructureFinder {
    // How long one job goes on. Only one spot may take longer.
    private static final long STEP_NANOS = TimeUnit.MILLISECONDS.toNanos(20);

    /** A structure set with something in it that is looked for. */
    private record Tried(
            StructurePlacement placement,
            Set<Holder<Structure>> wanted,
            List<StructureSet.StructureSelectionEntry> entries) {}

    /** All the search uses. No level: what is here is also used by the threads that make chunks. */
    private record Input(
            ChunkGenerator generator,
            BiomeSource biomes,
            RandomState random,
            RegistryAccess registries,
            StructureTemplateManager templates,
            ChunkGeneratorStructureState state,
            ChunkScanAccess saved,
            Path regions,
            LevelHeightAccessor heights,
            long seed,
            boolean generates,
            BlockPos from,
            int blocks,
            LongSet except,
            List<Tried> tried) {}

    private record Spot(Tried tried, ChunkPos chunk, double distance) {}

    /** Where the search is. Only the job that runs changes it, and there is one at a time. */
    private static final class Progress {
        private List<Spot> spots;
        private int next;
        // Which files with saved chunks exist. Asking for a chunk would create the file.
        private final Map<Long, Boolean> files = new HashMap<>();
    }

    private record Step(Input input, Progress progress) implements Snapshot {}

    private record Answer(@Nullable Place place, boolean over) {}

    private static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Stopped() {
            super(null, null, false, false);
        }
    }

    private StructureFinder() {}

    public static boolean start(
            ServerLevel level,
            BlockPos from,
            int blocks,
            Predicate<Holder<Structure>> only,
            LongSet except,
            String mod,
            Object key,
            BooleanSupplier wanted,
            Consumer<Optional<Place>> found,
            Runnable failed) {
        Input input = copy(level, from, blocks, only, except);
        if (input.tried.isEmpty()) {
            found.accept(Optional.empty());
            return true;
        }
        return step(level, new Step(input, new Progress()), mod, key, wanted, found, failed);
    }

    private static boolean step(
            ServerLevel level,
            Step step,
            String mod,
            Object key,
            BooleanSupplier wanted,
            Consumer<Optional<Place>> found,
            Runnable failed) {
        return Jobs.job(mod, "structures")
                .key(key)
                .wanted(wanted)
                .failed(failed)
                .copy(() -> step)
                .calculate(StructureFinder::search)
                .apply(answer -> {
                    if (answer.over) {
                        found.accept(Optional.ofNullable(answer.place));
                    } else if (!step(level, step, mod, key, wanted, found, failed)) {
                        failed.run();
                    }
                })
                .submit(level.getServer());
    }

    private static Input copy(
            ServerLevel level,
            BlockPos from,
            int blocks,
            Predicate<Holder<Structure>> only,
            LongSet except) {
        var source = level.getChunkSource();
        ChunkGeneratorStructureState state = source.getGeneratorState();
        var possible = source.getGenerator().getBiomeSource().possibleBiomes();
        List<Tried> tried = new ArrayList<>();
        for (Holder<StructureSet> set : state.possibleStructureSets()) {
            Set<Holder<Structure>> wanted =
                    set.value().structures().stream()
                            .map(StructureSet.StructureSelectionEntry::structure)
                            .filter(only)
                            // Such as those of another dimension.
                            .filter(structure ->
                                    structure.value().biomes().stream()
                                            .anyMatch(possible::contains))
                            .collect(Collectors.toUnmodifiableSet());
            if (!wanted.isEmpty()) {
                tried.add(new Tried(set.value().placement(), wanted, set.value().structures()));
            }
        }
        return new Input(
                source.getGenerator(),
                source.getGenerator().getBiomeSource(),
                source.randomState(),
                level.registryAccess(),
                level.getStructureManager(),
                state,
                source.chunkScanner(),
                DimensionType.getStorageFolder(
                                level.dimension(),
                                level.getServer().getWorldPath(LevelResource.ROOT))
                        .resolve("region"),
                LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight()),
                level.getSeed(),
                level.getServer().getWorldData().worldGenOptions().generateStructures(),
                from,
                blocks,
                except,
                List.copyOf(tried));
    }

    private static Answer search(Step step, Cancel cancel) {
        Input in = step.input;
        Progress progress = step.progress;
        long began = System.nanoTime();
        try {
            if (progress.spots == null) {
                progress.spots = spots(in);
            }
            while (progress.next < progress.spots.size()) {
                if (cancel.cancelled()) {
                    return new Answer(null, true);
                }
                Spot spot = progress.spots.get(progress.next++);
                Holder<Structure> there = at(in, progress, spot, cancel);
                if (there != null) {
                    return new Answer(
                            new Place(
                                    there.unwrapKey().orElseThrow(),
                                    spot.chunk,
                                    spot.chunk.getMiddleBlockPosition(0)),
                            true);
                }
                if (System.nanoTime() - began > STEP_NANOS) {
                    return new Answer(null, false);
                }
            }
            return new Answer(null, true);
        } catch (Stopped e) {
            // Thrown away, as it was cancelled.
            return new Answer(null, true);
        }
    }

    /** Every chunk in reach that a wanted structure is tried in, nearest first. */
    private static List<Spot> spots(Input in) {
        List<Spot> spots = new ArrayList<>();
        for (Tried tried : in.tried) {
            if (tried.placement instanceof RandomSpreadStructurePlacement spread) {
                int spacing = spread.spacing();
                int reach = in.blocks / 16 + spacing;
                int x = SectionPos.blockToSectionCoord(in.from.getX());
                int z = SectionPos.blockToSectionCoord(in.from.getZ());
                for (int i = Math.floorDiv(x - reach, spacing);
                        i <= Math.floorDiv(x + reach, spacing);
                        i++) {
                    for (int j = Math.floorDiv(z - reach, spacing);
                            j <= Math.floorDiv(z + reach, spacing);
                            j++) {
                        add(
                                in,
                                spots,
                                tried,
                                spread.getPotentialStructureChunk(
                                        in.seed, i * spacing, j * spacing));
                    }
                }
            } else if (tried.placement instanceof ConcentricRingsStructurePlacement rings) {
                List<ChunkPos> chunks = in.state.getRingPositionsFor(rings);
                if (chunks != null) {
                    chunks.forEach(chunk -> add(in, spots, tried, chunk));
                }
            }
        }
        spots.sort(Comparator.comparingDouble(Spot::distance));
        return spots;
    }

    private static void add(Input in, List<Spot> spots, Tried tried, ChunkPos chunk) {
        double x = chunk.getMiddleBlockX() - in.from.getX();
        double z = chunk.getMiddleBlockZ() - in.from.getZ();
        double distance = x * x + z * z;
        if (distance <= (double) in.blocks * in.blocks && !in.except.contains(chunk.toLong())) {
            spots.add(new Spot(tried, chunk, distance));
        }
    }

    @Nullable
    private static Holder<Structure> at(Input in, Progress progress, Spot spot, Cancel cancel) {
        CompoundTag starts = savedStarts(in, progress, spot.chunk, cancel);
        if (starts != null) {
            for (Holder<Structure> wanted : spot.tried.wanted) {
                String id = wanted.unwrapKey().orElseThrow().location().toString();
                if (starts.contains(id, Tag.TAG_COMPOUND)
                        && !starts.getCompound(id).getString("id").equals("INVALID")) {
                    return wanted;
                }
            }
            return null;
        }
        return in.generates
                        && spot.tried.placement.isStructureChunk(
                                in.state, spot.chunk.x, spot.chunk.z)
                ? generated(in, spot)
                : null;
    }

    /** What the saved chunk has, or null if it was never saved. */
    @Nullable
    private static CompoundTag savedStarts(
            Input in, Progress progress, ChunkPos chunk, Cancel cancel) {
        boolean file =
                progress.files.computeIfAbsent(
                        ChunkPos.asLong(chunk.getRegionX(), chunk.getRegionZ()),
                        key ->
                                Files.exists(
                                        in.regions.resolve(
                                                "r."
                                                        + chunk.getRegionX()
                                                        + "."
                                                        + chunk.getRegionZ()
                                                        + ".mca")));
        if (!file) {
            return null;
        }
        CollectFields fields =
                new CollectFields(new FieldSelector("structures", CompoundTag.TYPE, "starts"));
        Future<Void> read = cancel.unlessCancelled(() -> in.saved.scanChunk(chunk, fields));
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
                throw new IllegalStateException("Interrupted", e);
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
     *
     * <p>Only asks where it would be and builds none of its parts. The parts of some structures
     * share static fields, so building them beside the world generator could spoil both.
     */
    @Nullable
    private static Holder<Structure> generated(Input in, Spot spot) {
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(spot.tried.entries);
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(in.seed, spot.chunk.x, spot.chunk.z);
        int total = left.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum();
        // Once none of the wanted ones is left, the others don't matter.
        while (left.stream().anyMatch(entry -> spot.tried.wanted.contains(entry.structure()))) {
            int index = 0;
            if (spot.tried.entries.size() > 1) {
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
            boolean there =
                    structure
                            .findValidGenerationPoint(
                                    new Structure.GenerationContext(
                                            in.registries,
                                            in.generator,
                                            in.biomes,
                                            in.random,
                                            in.templates,
                                            in.seed,
                                            spot.chunk,
                                            in.heights,
                                            structure.biomes()::contains))
                            .isPresent();
            if (there) {
                return spot.tried.wanted.contains(entry.structure()) ? entry.structure() : null;
            }
        }
        return null;
    }
}
