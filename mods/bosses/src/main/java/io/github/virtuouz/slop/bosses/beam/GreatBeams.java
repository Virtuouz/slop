package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.core.api.scene.SceneSteps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Great beams, for boss fights and scenes. Server thread only.
 *
 * <pre>{@code
 * BeamHandle beam = GreatBeams.fire(level, id, BeamSource.of(boss, "head", Vec3.ZERO),
 *         BeamPath.sweep(List.of(left, right)), boss);
 * }</pre>
 *
 * <p>A beam is not saved: a restart ends it.
 */
public final class GreatBeams {
    private static final List<ServerBeam> RUNNING = new ArrayList<>();
    private static final List<BeamSweepListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static volatile Map<ResourceLocation, BeamDefinition> definitions = Map.of();

    private GreatBeams() {}

    public static void register() {
        BeamMessages.register();
        SceneSteps.register(BeamStep.TYPE, BeamStep.CODEC);
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(BeamLoader.ID, BeamLoader::new);
        ServerTickEvents.END_WORLD_TICK.register(GreatBeams::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            RUNNING.clear();
            BeamStep.forget();
        });
    }

    static void loaded(Map<ResourceLocation, BeamDefinition> read) {
        definitions = read;
    }

    public static Optional<BeamDefinition> definition(ResourceLocation id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public static Set<ResourceLocation> definitions() {
        return definitions.keySet();
    }

    /**
     * Fires the beam of this data file.
     *
     * @param caster who is named as the killer, and is spared
     * @return nothing if there is no such beam or the source has no start
     */
    public static Optional<BeamHandle> fire(
            ServerLevel level,
            ResourceLocation id,
            BeamSource source,
            BeamPath path,
            @Nullable Entity caster) {
        return definition(id)
                .flatMap(definition -> fire(level, id, definition, source, path, caster));
    }

    /** Fires a beam whose data the caller made, under a name of its own. */
    public static Optional<BeamHandle> fire(
            ServerLevel level,
            ResourceLocation id,
            BeamDefinition definition,
            BeamSource source,
            BeamPath path,
            @Nullable Entity caster) {
        var start = source.start();
        if (start == null) {
            return Optional.empty();
        }
        ServerBeam beam = new ServerBeam(level, id, definition, source, start, path, caster);
        RUNNING.add(beam);
        return Optional.of(beam);
    }

    /** The beams that run in this level. */
    public static List<BeamHandle> running(ServerLevel level) {
        return List.copyOf(RUNNING.stream().filter(beam -> beam.level() == level).toList());
    }

    /** For what a column does to the ground, such as clearing an arena. */
    public static void onSweep(BeamSweepListener listener) {
        LISTENERS.add(listener);
    }

    private static void tick(ServerLevel level) {
        // Over a copy: what a hit sets off may fire another.
        for (ServerBeam beam : List.copyOf(RUNNING)) {
            if (beam.level() == level) {
                beam.tick(LISTENERS);
            }
        }
        RUNNING.removeIf(ServerBeam::over);
    }
}
