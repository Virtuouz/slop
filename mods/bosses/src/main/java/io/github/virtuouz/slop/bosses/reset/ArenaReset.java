package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Clears an area of what players built, a little in each tick. One reset at a time in each
 * dimension. It deletes for good.
 *
 * <p>It only covers the chunks that are loaded when it starts, and never loads one. It goes on
 * after a restart; while chunks it covers are unloaded, it waits for them, and gives them up after
 * players have been in the dimension for a minute without them.
 *
 * <p>Nothing here starts by itself: {@link #start} and {@code /slop_bosses reset} are the ways in.
 */
public final class ArenaReset {
    /** A count of what a reset would remove, which can then be started on the same chunks. */
    public static final class Preview {
        private final ResetJob job;
        private final ArenaArea area;
        private final ResetMode mode;
        private final List<String> stays;
        private final LongLinkedOpenHashSet chunks;
        private final int notLoaded;
        private final Consumer<Preview> done;

        private Preview(
                ServerLevel level,
                ArenaArea area,
                ResetMode mode,
                List<String> stays,
                LongLinkedOpenHashSet chunks,
                int notLoaded,
                Consumer<Preview> done) {
            this.area = area;
            this.mode = mode;
            this.stays = stays;
            this.chunks = chunks;
            this.notLoaded = notLoaded;
            this.done = done;
            job =
                    new ResetJob(
                            level,
                            new ArenaRules(level, area, mode, stays),
                            chunks,
                            notLoaded,
                            centre(area),
                            true);
        }

        public boolean counted() {
            return job.finished();
        }

        public ResetReport report() {
            return job.report();
        }

        public ServerLevel level() {
            return job.level();
        }

        public ArenaArea area() {
            return area;
        }

        /** Returns why it didn't start, or empty. */
        public Optional<String> start(Sweep sweep) {
            return refusing(() -> {
                ResetSettings settings = ResetSettings.read();
                check(mode, settings);
                run(
                        new ResetJob(
                                level(),
                                new ArenaRules(level(), area, mode, stays),
                                chunks,
                                notLoaded,
                                sweep,
                                false));
            });
        }
    }

    private static final List<Preview> counting = new ArrayList<>();
    private static final List<BiConsumer<ServerLevel, ResetReport>> finished = new ArrayList<>();

    private static final List<Function<ServerLevel, Optional<String>>> refusals = new ArrayList<>();

    private ArenaReset() {}

    public static void register() {
        ResetSettings.register();
        ArenaAreas.register();
        ResetCommand.register();
        ServerTickEvents.END_WORLD_TICK.register(
                Scenes.BEFORE, Parts.ARENA_RESET.world(ArenaReset::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> counting.clear());
    }

    /** No reset starts in a level for which any of these has a reason. */
    public static void refuseWhile(Function<ServerLevel, Optional<String>> refusal) {
        refusals.add(refusal);
    }

    /** Spreading outward from the middle of the area. */
    public static Sweep centre(ArenaArea area) {
        return new Sweep(List.of(new Vec3(area.centerX + 0.5, 0, area.centerZ + 0.5)), 0);
    }

    /**
     * Counts, over several ticks, what a reset of the area in its own dimension would remove.
     * Changes nothing.
     *
     * @param mode null for the configured one; a preview can't ask for more than that
     * @param done called once it is counted
     * @throws JsonParseException if the area, the settings or the request won't do
     */
    public static Preview preview(
            ServerLevel level, ArenaArea area, ResetMode mode, Consumer<Preview> done) {
        ResetSettings settings = ResetSettings.read();
        ResetMode used = mode == null ? settings.mode() : mode;
        check(used, settings);
        if (!level.dimension().equals(area.dimension())) {
            throw new JsonParseException(area.id() + " is in " + area.dimension().location());
        }
        LongLinkedOpenHashSet chunks = new LongLinkedOpenHashSet();
        int notLoaded = 0;
        for (int x = (area.centerX - area.radius) >> 4;
                x <= (area.centerX + area.radius) >> 4;
                x++) {
            for (int z = (area.centerZ - area.radius) >> 4;
                    z <= (area.centerZ + area.radius) >> 4;
                    z++) {
                if (!area.covers(
                        Math.clamp(area.centerX, x << 4, (x << 4) + 15),
                        Math.clamp(area.centerZ, z << 4, (z << 4) + 15))) {
                    continue;
                }
                long chunk = ChunkPos.asLong(x, z);
                if (ResetJob.ready(level, chunk)) {
                    chunks.add(chunk);
                } else {
                    notLoaded++;
                }
            }
        }
        Preview preview =
                new Preview(level, area, used, settings.alwaysStays(), chunks, notLoaded, done);
        counting.add(preview);
        return preview;
    }

    /**
     * Starts a reset of a data pack's area without asking anyone, for a feature that means to.
     * Returns why it didn't start, or empty.
     */
    public static Optional<String> start(ServerLevel level, ResourceLocation area, Sweep sweep) {
        return refusing(() -> {
            Preview preview = preview(level, ArenaAreas.get(area), null, unused -> {});
            counting.remove(preview);
            preview.start(sweep)
                    .ifPresent(reason -> {
                        throw new JsonParseException(reason);
                    });
        });
    }

    /** The chunks an area reaches into: none if its file can't be read. */
    public static List<ChunkPos> chunks(ResourceLocation area) {
        ArenaArea found;
        try {
            found = ArenaAreas.get(area);
        } catch (JsonParseException e) {
            return List.of();
        }
        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = (found.centerX - found.radius) >> 4;
                x <= (found.centerX + found.radius) >> 4;
                x++) {
            for (int z = (found.centerZ - found.radius) >> 4;
                    z <= (found.centerZ + found.radius) >> 4;
                    z++) {
                if (found.covers(
                        Math.clamp(found.centerX, x << 4, (x << 4) + 15),
                        Math.clamp(found.centerZ, z << 4, (z << 4) + 15))) {
                    chunks.add(new ChunkPos(x, z));
                }
            }
        }
        return chunks;
    }

    /** Whether a reset that starts now would cover this chunk. */
    public static boolean covers(ServerLevel level, ChunkPos chunk) {
        return ResetJob.ready(level, chunk.toLong());
    }

    /** How much resets clear, as the config has it. */
    public static ResetMode mode() {
        return ResetSettings.get().mode();
    }

    public static boolean isRunning(ServerLevel level) {
        return ResetSaved.get(level).job != null;
    }

    /** What the running reset has removed so far. */
    public static Optional<ResetReport> progress(ServerLevel level) {
        ResetJob job = ResetSaved.get(level).job;
        return job == null ? Optional.empty() : Optional.of(job.report());
    }

    /** What is gone stays gone. */
    public static boolean cancel(ServerLevel level) {
        ResetSaved saved = ResetSaved.get(level);
        if (saved.job == null) {
            return false;
        }
        saved.job = null;
        saved.setDirty();
        return true;
    }

    public static void onFinished(BiConsumer<ServerLevel, ResetReport> listener) {
        finished.add(listener);
    }

    /**
     * For tests: what resets measure their time by, so that the outcome doesn't depend on the
     * machine. Null is the real time again.
     */
    public static void useClock(LongSupplier nanos) {
        ResetJob.clock = nanos == null ? System::nanoTime : nanos;
    }

    /** The time that a tick's share of the work is measured by. */
    public static long nanos() {
        return ResetJob.clock.getAsLong();
    }

    /** How long work of this kind may take in a tick, in milliseconds. */
    public static double millisPerTick() {
        return ResetSettings.get().millisPerTick();
    }

    public static int maxStacksPerTick() {
        return ResetSettings.get().maxStacksPerTick();
    }

    /** For the fluids of an area that is being cleared. */
    public static boolean holdsFluids(ServerLevel level, BlockPos pos) {
        ResetJob job = ResetSaved.get(level).job;
        return job != null && job.holdsFluids(pos);
    }

    private static Optional<String> refusing(Runnable action) {
        try {
            action.run();
            return Optional.empty();
        } catch (JsonParseException e) {
            return Optional.of(e.getMessage());
        }
    }

    private static void check(ResetMode mode, ResetSettings settings) {
        if (settings.mode() == ResetMode.OFF) {
            throw new JsonParseException("arena resets are off in the config");
        }
        if (mode == ResetMode.OFF || mode.ordinal() > settings.mode().ordinal()) {
            throw new JsonParseException(
                    "the config allows no more than " + settings.mode().getSerializedName());
        }
    }

    private static void run(ResetJob job) {
        for (var refusal : refusals) {
            refusal.apply(job.level())
                    .ifPresent(reason -> {
                        throw new JsonParseException(reason);
                    });
        }
        ResetSaved saved = ResetSaved.get(job.level());
        if (saved.job != null) {
            throw new JsonParseException("a reset is already running there");
        }
        saved.job = job;
        saved.setDirty();
        SlopBosses.LOGGER.info(
                "Arena reset of {} started in {} chunks",
                job.report().area(),
                job.report().chunks());
    }

    private static void tick(ServerLevel level) {
        ResetSettings settings = ResetSettings.get();
        for (Preview preview : List.copyOf(counting)) {
            if (preview.level() == level) {
                preview.job.tick(settings.millisPerTick(), 0);
                if (preview.counted()) {
                    counting.remove(preview);
                    preview.done.accept(preview);
                }
            }
        }
        ResetSaved saved = ResetSaved.get(level);
        ResetJob job = saved.job;
        // Switching resets off also halts a running one.
        if (job == null || settings.mode() == ResetMode.OFF) {
            return;
        }
        job.tick(settings.millisPerTick(), settings.maxStacksPerTick());
        saved.setDirty();
        if (job.finished()) {
            saved.job = null;
            ResetReport report = job.report();
            SlopBosses.LOGGER.info(
                    "Arena reset of {} done: {} blocks {}, entities {}, {} item stacks,"
                            + " {} chunks given up, longest tick {} ms",
                    report.area(),
                    report.blockCount(),
                    report.blocks(),
                    report.entities(),
                    report.stacks(),
                    report.givenUp(),
                    report.maxTickNanos() / 1_000_000.0);
            finished.forEach(listener -> listener.accept(level, report));
        }
    }
}
