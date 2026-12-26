package io.github.virtuouz.slop.bosses.scene;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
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

    public static void register() {
        SceneMessages.register();
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(SlopBosses.id("scenes"), SceneLoader::new);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SceneCommand.register(dispatcher));
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (level.tickRateManager().runsNormally()) {
                Parts.SCENES.enter();
                try {
                    SceneStorage.of(level).tick();
                } finally {
                    Parts.SCENES.exit();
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
