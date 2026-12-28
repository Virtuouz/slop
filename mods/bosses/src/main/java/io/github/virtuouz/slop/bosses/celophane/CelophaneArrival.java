package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.scene.EndReason;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.SceneSteps;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * When she comes. All of it is decided from what the End has saved:
 *
 * <ul>
 *   <li>The first dragon of a world dies: she is due, and her scene starts. It stays due until the
 *       scene can start, also over restarts.
 *   <li>The dragon had already died before the mod was there, or this is a later dragon: nothing.
 *   <li>A second dragon is summoned and dies while her scene plays: nothing more; her beam waits
 *       while a dragon lives or is being summoned.
 *   <li>Her arrival is switched off when the first dragon dies: she doesn't come, also not once it
 *       is switched on again. {@link #call} brings her all the same.
 *   <li>A {@link SkyShard} is used on the exit portal: she is called.
 *   <li>Everyone who fought her is dead or gone: she leaves, and the shard comes back.
 *   <li>The scene is stopped by an operator, or she is removed during it: called off.
 * </ul>
 */
public final class CelophaneArrival {
    /** Where her coming stands. */
    public enum State {
        /** Nothing has called her. */
        NONE,
        /** Called, and her scene has yet to start. */
        DUE,
        PLAYING,
        /** She came, or it was called off. */
        DONE
    }

    public static final ResourceLocation ENTRANCE = SlopBosses.id("celophane_entrance");
    public static final ResourceLocation RETURN = SlopBosses.id("celophane_return");

    /** What her beam clears. */
    static final ResourceLocation ISLAND = SlopBosses.id("end_island");

    /** The middle of the End's main island, where the scenes play. */
    static final Vec3 MIDDLE = new Vec3(0.5, 64, 0.5);

    private CelophaneArrival() {}

    public static void register() {
        ArrivalSettings.register();
        SkyShard.register();
        SceneSteps.register(ArrivalStep.TYPE, ArrivalStep.CODEC);
        SceneSteps.register(DescendStep.TYPE, DescendStep.CODEC);
        SceneSteps.register(BeamClearStep.TYPE, BeamClearStep.CODEC);
        SceneSteps.register(ArrivedStep.TYPE, ArrivedStep.CODEC);
        BeamClearStep.register();
        IslandChunks.register();
        CelophaneBattle.register();
        ServerTickEvents.END_WORLD_TICK.register(CelophaneArrival::tick);
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            Entity.RemovalReason reason = entity.getRemovalReason();
            // Her death is told before this, and then she isn't the visitor any more.
            if (reason != null
                    && reason.shouldDestroy()
                    && entity instanceof Boss boss
                    && SkyShard.isVisitor(boss)) {
                SkyShard.lost(ArrivalSaved.get(level));
            }
        });
    }

    /** The dragon of the fight has died. */
    public static void dragonDied(ServerLevel end, boolean first) {
        if (!first || end.dimension() != Level.END) {
            return;
        }
        ArrivalSaved saved = ArrivalSaved.get(end);
        if (saved.state != State.NONE) {
            return;
        }
        saved.called = false;
        saved.scene = null;
        set(saved, ArrivalSettings.arrives() ? State.DUE : State.DONE, null);
    }

    /**
     * Calls her, whatever happened before, and clears the island anew: for what summons her again.
     * The setting that keeps her from coming after the first dragon doesn't count here. False if
     * she is already on her way.
     */
    public static boolean call(ServerLevel end) {
        return call(end, null);
    }

    /**
     * @param scene what is played, or null for the usual one
     */
    static boolean call(ServerLevel end, @Nullable ResourceLocation scene) {
        ArrivalSaved saved = ArrivalSaved.get(end);
        if (end.dimension() != Level.END
                || saved.state == State.DUE
                || saved.state == State.PLAYING) {
            return false;
        }
        saved.cleared = false;
        saved.called = true;
        saved.scene = scene;
        set(saved, State.DUE, null);
        return true;
    }

    public static State state(ServerLevel end) {
        return ArrivalSaved.get(end).state;
    }

    /** For tests: saves what the End remembers and reads it back, as a restart does. */
    public static void reload(ServerLevel end) {
        ArrivalSaved.reload(end);
    }

    /** For tests: as in a world where nothing has called her yet. */
    public static void forget(ServerLevel end) {
        ArrivalSaved saved = ArrivalSaved.get(end);
        saved.cleared = false;
        saved.clearing = false;
        saved.seen = false;
        saved.called = false;
        saved.scene = null;
        saved.spent = false;
        saved.her = null;
        saved.wonAt = -1;
        saved.given = false;
        saved.owed = 0;
        set(saved, State.NONE, null);
    }

    /** For tests: as in a world she has come to once. */
    public static void cameBefore(ServerLevel end) {
        ArrivalSaved.get(end).seen = true;
    }

    static boolean isArrivalRun(ServerLevel level, UUID run) {
        if (level.dimension() != Level.END) {
            return false;
        }
        ArrivalSaved saved = ArrivalSaved.get(level);
        return saved.state == State.PLAYING && run.equals(saved.run);
    }

    /** She has taken her place. */
    static void arrived(ServerLevel level, UUID run, Boss boss) {
        if (isArrivalRun(level, run)) {
            ArrivalSaved saved = ArrivalSaved.get(level);
            saved.seen = true;
            saved.her = boss.fightId();
            saved.herPlace = boss.blockPosition();
            set(saved, State.DONE, null);
        }
    }

    static void ended(ServerLevel level, UUID run, EndReason reason) {
        if (!isArrivalRun(level, run)) {
            return;
        }
        ArrivalSaved saved = ArrivalSaved.get(level);
        switch (reason) {
            // Something got in its way: again, once it can.
            case REPLACED, EMPTY, RESTART -> set(saved, State.DUE, null);
            case COMPLETED -> {
                saved.seen = true;
                set(saved, State.DONE, null);
            }
            case STOPPED, ENTITY_REMOVED, BROKEN -> {
                set(saved, State.DONE, null);
                SkyShard.lost(saved);
            }
        }
    }

    private static void set(ArrivalSaved saved, State state, UUID run) {
        saved.state = state;
        saved.run = run;
        saved.setDirty();
    }

    /** How many chunks of the island are held loaded for the clearing. For tests. */
    public static int heldChunks() {
        return IslandChunks.held();
    }

    /**
     * The island's chunks are held while her scene plays and until what was built is gone, so that
     * the reset reaches all of it and she can come down to her place wherever the players are. Not
     * while nobody is there: the scene and the reset wait then.
     */
    private static void chunks(ServerLevel level, ArrivalSaved saved) {
        if (saved.clearing && !ArenaReset.isRunning(level)) {
            saved.clearing = false;
            saved.setDirty();
        }
        boolean coming =
                saved.state == State.PLAYING
                        && Scenes.running(level).stream()
                                .anyMatch(run -> run.uuid().equals(saved.run) && !run.isPaused());
        IslandChunks.tick(level, !level.players().isEmpty() && (coming || saved.clearing));
    }

    private static void tick(ServerLevel level) {
        if (level.dimension() != Level.END) {
            return;
        }
        ArrivalSaved saved = ArrivalSaved.get(level);
        chunks(level, saved);
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        boolean wanted = saved.called || ArrivalSettings.arrives();
        if (saved.state == State.PLAYING) {
            SceneRun run =
                    Scenes.running(level).stream()
                            .filter(other -> other.uuid().equals(saved.run))
                            .findFirst()
                            .orElse(null);
            if (run == null) {
                // The run was lost, as when a save couldn't be read.
                set(saved, State.DUE, null);
            } else if (!wanted) {
                Scenes.stop(level, run);
            }
        } else if (saved.state == State.DUE) {
            if (wanted) {
                start(level, saved);
            } else {
                set(saved, State.DONE, null);
            }
        }
        SkyShard.tick(level, saved);
    }

    /** Starts her scene if nothing holds it back. Otherwise it is tried again every second. */
    static void start(ServerLevel level, ArrivalSaved saved) {
        // While a gate holds her back, she waits without telling every second why.
        if (!Gates.check(level.getServer(), Gates.spawnGate(Bosses.type("celophane"))).open()) {
            return;
        }
        // A data pack may have taken away the scene it was called with.
        ResourceLocation scene =
                saved.scene != null && Scenes.definitions().containsKey(saved.scene)
                        ? saved.scene
                        : saved.seen ? RETURN : ENTRANCE;
        Scenes.play(level, scene, MIDDLE).ifPresent(run -> set(saved, State.PLAYING, run.uuid()));
    }
}
