package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamPath;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.mixin.EndDragonFightAccessor;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import io.github.virtuouz.slop.bosses.scene.EndReason;
import io.github.virtuouz.slop.bosses.scene.SceneStep;
import io.github.virtuouz.slop.bosses.scene.StepContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Her beam, from her face over the island, and with its column what players built there goes. The
 * scene's clock stands until the beam is over. The island is cleared once, only for the arrival the
 * End has called, and only when the column has stood: a scene played by command, or jumped past
 * this step, clears nothing.
 *
 * @param to what the column sweeps over, east and south of the origin, at the height of her feet
 * @param area the {@code arena_reset} area to clear
 */
record BeamClearStep(String target, ResourceLocation beam, List<Vec3> to, ResourceLocation area)
        implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("celophane_beam");
    static final MapCodec<BeamClearStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.STRING.fieldOf("target").forGetter(BeamClearStep::target),
                                    ResourceLocation.CODEC
                                            .fieldOf("beam")
                                            .forGetter(BeamClearStep::beam),
                                    Vec3.CODEC
                                            .listOf(1, 16)
                                            .fieldOf("to")
                                            .forGetter(BeamClearStep::to),
                                    ResourceLocation.CODEC
                                            .fieldOf("area")
                                            .forGetter(BeamClearStep::area))
                            .apply(i, BeamClearStep::new));

    // From the middle of her head's hitbox to the opening of her face.
    private static final Vec3 FACE = new Vec3(0, -0.9, 0.3);

    // The beams of running scenes. They are not saved: after a restart one is fired again.
    private static final Map<UUID, BeamHandle> FIRED = new ConcurrentHashMap<>();

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> FIRED.clear());
    }

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return 0;
    }

    @Override
    public boolean mayHold() {
        return true;
    }

    @Override
    public boolean run(StepContext context) {
        if (context.skipping()) {
            stop(context.run());
            return true;
        }
        ServerLevel level = context.level();
        // Struck: the column has run its course and the island was seen to.
        boolean struck = context.data().getBoolean("struck");
        BeamHandle fired = FIRED.get(context.run());
        // Only its fire is left.
        if (struck && (fired == null || fired.over() || fired.phase() == BeamPhase.FIRE)) {
            return true;
        }
        if (!(context.placed(target).orElse(null) instanceof Boss boss)) {
            return context.gone(target);
        }
        if (fired == null || fired.over()) {
            // A beam that ended before its column, as when everyone left, is fired anew.
            if (dragonAbout(level)) {
                return false;
            }
            if (waitsForIsland(context)) {
                return false;
            }
            Vec3 origin = context.origin();
            BeamPath path =
                    BeamPath.sweep(
                            to.stream()
                                    .map(p -> new Vec3(origin.x + p.x, boss.getY(), origin.z + p.z))
                                    .toList());
            Optional<BeamHandle> handle =
                    GreatBeams.fire(
                            level, beam, BeamSource.of(boss, "head", FACE), path, boss);
            if (handle.isEmpty()) {
                SlopBosses.LOGGER.warn("Her scene can't fire the beam {}", beam);
                return true;
            }
            FIRED.put(context.run(), handle.get());
            var definition = handle.get().definition().timing();
            boss.play("beam_charge", ticks(definition.charge() + definition.silence() + 1));
            return false;
        }
        BeamPhase phase = fired.phase();
        if (phase == BeamPhase.COLUMN && !boss.animation().equals("beam_fire")) {
            boss.play("beam_fire", ticks(fired.definition().timing().column()) + 5);
        }
        if (phase == BeamPhase.FADE && boss.animation().equals("beam_fire")) {
            boss.play("beam_end", 30);
        }
        // Struck only once the column is over: a restart in its middle shows all of it again.
        if (phase.compareTo(BeamPhase.COLUMN) >= 0 && clear(context) && phase != BeamPhase.COLUMN) {
            context.data().putBoolean("struck", true);
        }
        return false;
    }

    /** False while another reset is running there: asked again next tick. */
    private boolean clear(StepContext context) {
        ServerLevel level = context.level();
        if (!CelophaneArrival.isArrivalRun(level, context.run())) {
            return true;
        }
        ArrivalSaved saved = ArrivalSaved.get(level);
        if (saved.cleared) {
            return true;
        }
        if (ArenaReset.isRunning(level) || waitsForIsland(context)) {
            return false;
        }
        Vec3 origin = context.origin();
        List<Vec3> way = to.stream().map(p -> new Vec3(origin.x + p.x, 0, origin.z + p.z)).toList();
        double length = 0;
        for (int i = 1; i < way.size(); i++) {
            length += way.get(i).subtract(way.get(i - 1)).horizontalDistance();
        }
        double column = GreatBeams.definition(beam).map(b -> b.timing().column()).orElse(1.0);
        ArenaReset.start(level, area, new Sweep(way, length / column))
                .ifPresent(reason -> SlopBosses.LOGGER.warn("Her beam clears nothing: {}", reason));
        saved.cleared = true;
        saved.clearing = ArenaReset.isRunning(level);
        saved.setDirty();
        return true;
    }

    /** Whether the island that is to be cleared isn't all there yet. */
    private boolean waitsForIsland(StepContext context) {
        ServerLevel level = context.level();
        return CelophaneArrival.isArrivalRun(level, context.run())
                && !ArrivalSaved.get(level).cleared
                && !IslandChunks.ready(level);
    }

    /** A dragon lives or is being summoned: her beam stays out of that. */
    private static boolean dragonAbout(ServerLevel level) {
        var fight = level.getDragonFight();
        return !level.getDragons().isEmpty()
                || fight != null
                        && ((EndDragonFightAccessor) fight).slop_bosses$respawnStage() != null;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    private static void stop(UUID run) {
        BeamHandle fired = FIRED.remove(run);
        if (fired != null) {
            fired.cancel();
        }
    }

    @Override
    public void ended(StepContext context, EndReason reason) {
        if (reason == EndReason.COMPLETED) {
            FIRED.remove(context.run());
        } else {
            stop(context.run());
        }
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.contains(target)
                ? Optional.empty()
                : Optional.of("no earlier step places \"" + target + "\"");
    }
}
