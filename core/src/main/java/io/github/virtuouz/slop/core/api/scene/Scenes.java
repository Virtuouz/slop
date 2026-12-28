package io.github.virtuouz.slop.core.api.scene;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.api.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import io.github.virtuouz.slop.core.api.scene.step.SoundStep;
import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Scenes: timelines from data files that every player sees the same way. Play them with {@link
 * #play}; add to what they can do with {@link SceneSteps}, {@link SceneConditions} and {@link
 * SceneTriggers}. Server thread only.
 */
public final class Scenes {
    /** Tick phase for work that must finish before scenes advance. */
    public static final ResourceLocation BEFORE =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "before_scenes");

    /** Advance before the default phase, where effects started by a scene tick. */
    public static final ResourceLocation PHASE =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "scenes");

    private static final Perf.Part PART = Perf.part(SlopCore.MOD_ID, "scenes");

    // How far from a scene that can't start players are told why, in blocks.
    private static final double HINT_RANGE = 64;

    /** A scene is over, however it ended. Told once, after its steps have cleaned up. */
    public static final Event<Ended> ENDED =
            EventFactory.createArrayBacked(
                    Ended.class,
                    listeners ->
                            (level, run, reason) -> {
                                for (Ended listener : listeners) {
                                    listener.ended(level, run, reason);
                                }
                            });

    @FunctionalInterface
    public interface Ended {
        void ended(ServerLevel level, SceneRun run, EndReason reason);
    }

    private static volatile Map<ResourceLocation, SceneDefinition> definitions = Map.of();

    private Scenes() {}

    /** Keep the IDs used by existing data packs, saved definitions and clients. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_bosses", path);
    }

    public static void register() {
        SceneMessages.register();
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(Scenes.id("scenes"), SceneLoader::new);
        ServerTickEvents.END_WORLD_TICK.addPhaseOrdering(BEFORE, PHASE);
        ServerTickEvents.END_WORLD_TICK.addPhaseOrdering(PHASE, Event.DEFAULT_PHASE);
        ServerTickEvents.END_WORLD_TICK.register(
                PHASE,
                level -> {
                    if (level.tickRateManager().runsNormally()) {
                        PART.enter();
                        try {
                            SceneStorage.of(level).tick();
                        } finally {
                            PART.exit();
                        }
                    }
                });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> destroyed(entity, level));
    }

    private static void destroyed(Entity entity, ServerLevel level) {
        Entity.RemovalReason reason = entity.getRemovalReason();
        if (reason != null && reason.shouldDestroy()) {
            SceneStorage.of(level).runs.values().forEach(run -> run.destroyed(entity));
        }
    }

    static void loaded(Map<ResourceLocation, SceneDefinition> scenes) {
        definitions = scenes;
    }

    /** The scenes of the loaded data packs. */
    public static Map<ResourceLocation, SceneDefinition> definitions() {
        return definitions;
    }

    /** Empty if there is no such scene, another one has the place, or a gate is closed. */
    public static Optional<SceneRun> play(ServerLevel level, ResourceLocation id, Vec3 origin) {
        SceneDefinition scene = definitions.get(id);
        return scene == null ? Optional.empty() : play(level, id, scene, origin);
    }

    /** As {@link #play(ServerLevel, ResourceLocation, Vec3)}, for a scene made in code. */
    public static Optional<SceneRun> play(
            ServerLevel level, ResourceLocation id, SceneDefinition scene, Vec3 origin) {
        if (refused(level, scene, origin)) {
            return Optional.empty();
        }
        SceneStorage storage = SceneStorage.of(level);
        List<SceneRun> there =
                storage.runs.values().stream()
                        .filter(run -> !run.isOver() && run.sharesPlace(scene, origin))
                        .toList();
        if (!there.isEmpty()) {
            if (scene.ifBusy() == SceneDefinition.IfBusy.REFUSE) {
                return Optional.empty();
            }
            there.forEach(run -> run.end(EndReason.REPLACED));
        }
        SceneRun run = new SceneRun(UUID.randomUUID(), id, scene, origin);
        storage.add(run);
        return Optional.of(run);
    }

    /** A gate of one of its steps is closed. Whoever is near learns why. */
    private static boolean refused(ServerLevel level, SceneDefinition scene, Vec3 origin) {
        for (SceneDefinition.Timed timed : scene.steps()) {
            Optional<ResourceLocation> gate = timed.step().gate();
            if (gate.isEmpty()) {
                continue;
            }
            Gates.Answer answer = Gates.check(level.getServer(), gate.get());
            if (!answer.open()) {
                level.players().stream()
                        .filter(player -> player.position().closerThan(origin, HINT_RANGE))
                        .forEach(player -> Gates.tell(player, answer));
                return true;
            }
        }
        return false;
    }

    /**
     * Play presentation steps alongside other scenes. The caller owns the clock on disk and stops
     * the run when its effects should go away. Nothing is saved independently.
     */
    public static SceneRun present(
            ServerLevel level,
            ResourceLocation id,
            List<SceneDefinition.Timed> steps,
            Vec3 origin,
            double radius,
            int clock) {
        return present(level, id, steps, origin, radius, clock, false);
    }

    /**
     * As {@link #present}, for everybody alive in this level, however far away. Whoever joins or
     * comes back later sees it too.
     */
    public static SceneRun presentEverywhere(
            ServerLevel level,
            ResourceLocation id,
            List<SceneDefinition.Timed> steps,
            Vec3 origin,
            int clock) {
        return present(level, id, steps, origin, SceneDefinition.MAX_RADIUS, clock, true);
    }

    private static SceneRun present(
            ServerLevel level,
            ResourceLocation id,
            List<SceneDefinition.Timed> steps,
            Vec3 origin,
            double radius,
            int clock,
            boolean everywhere) {
        checkPresentation(steps);
        var scene =
                new SceneDefinition(
                        radius,
                        0,
                        SceneDefinition.IfBusy.REFUSE,
                        SceneDefinition.WhenEmpty.PAUSE,
                        SceneDefinition.WhenRemoved.END,
                        SceneDefinition.Restart.END,
                        Optional.empty(),
                        List.of(),
                        steps);
        SceneRun run = new SceneRun(UUID.randomUUID(), id, scene, origin);
        run.transientScene = true;
        run.everywhere = everywhere;
        SceneStorage.of(level).add(run);
        // After a jump, the next world tick advances before showing the scene.
        if (clock > 0) run.jump(clock - 1);
        // Replace the previous phase's sky in the same tick.
        if (steps.stream().anyMatch(t -> t.step() instanceof SkyStep)) run.tellWatchers();
        return run;
    }

    /** Only steps without world state can be rebuilt from a clock alone. */
    public static void checkPresentation(List<SceneDefinition.Timed> steps) {
        for (var timed : steps) {
            if (!(timed.step() instanceof SkyStep
                    || timed.step() instanceof TitleStep
                    || timed.step() instanceof SoundStep)) {
                throw new IllegalArgumentException(
                        "Not a presentation step: " + timed.step().type());
            }
        }
    }

    /** The scenes that play in this level. */
    public static List<SceneRun> running(ServerLevel level) {
        return SceneStorage.of(level).runs.values().stream().filter(run -> !run.isOver()).toList();
    }

    public static boolean isRunning(ServerLevel level, UUID run) {
        SceneRun found = SceneStorage.of(level).runs.get(run);
        return found != null && !found.isOver();
    }

    public static void stop(ServerLevel level, SceneRun run) {
        run.end(EndReason.STOPPED);
        SceneStorage.of(level).sweep();
    }

    /** For building and testing: moves the clock of a run to this tick. */
    public static void jump(SceneRun run, int tick) {
        run.jump(tick);
    }

    /**
     * For tests: saves the run and reads it back, as a restart of the server does. Returns the run
     * that takes its place.
     */
    public static Optional<SceneRun> reload(ServerLevel level, SceneRun run) {
        SceneStorage storage = SceneStorage.of(level);
        var saved = run.save();
        storage.runs.remove(run.uuid());
        Optional<SceneRun> back = SceneRun.load(saved, level, storage);
        back.ifPresent(storage::add);
        return back;
    }
}
