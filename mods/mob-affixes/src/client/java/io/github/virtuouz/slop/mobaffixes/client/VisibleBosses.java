package io.github.virtuouz.slop.mobaffixes.client;

import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** What the server last said about each titled miniboss in sight, and what draws it. */
public final class VisibleBosses {
    private static final Map<Integer, BossPoses.Pose> POSES = new HashMap<>();
    private static final Map<String, EntityRenderer<?>> RENDERERS = new HashMap<>();
    private static Function<EntityRendererProvider.Context, Map<String, EntityRenderer<?>>>
            factory = context -> Map.of();

    private VisibleBosses() {}

    static void put(BossPoses.Pose pose) {
        POSES.put(pose.entity(), pose);
    }

    static void remove(int entity) {
        POSES.remove(entity);
    }

    static void clear() {
        POSES.clear();
    }

    @Nullable
    public static BossPoses.Pose pose(Entity entity) {
        return POSES.get(entity.getId());
    }

    /**
     * @param renderers makes the renderer for each title that has a model
     */
    public static void setFactory(
            Function<EntityRendererProvider.Context, Map<String, EntityRenderer<?>>> renderers) {
        factory = renderers;
    }

    /** The game makes all its renderers again whenever resource packs are reloaded. */
    public static void reload(EntityRendererProvider.Context context) {
        RENDERERS.clear();
        RENDERERS.putAll(factory.apply(context));
    }

    /** The custom renderer, or null for the mob's own. */
    @Nullable
    public static EntityRenderer<?> renderer(Entity entity) {
        BossPoses.Pose pose = POSES.get(entity.getId());
        return pose == null ? null : RENDERERS.get(pose.title());
    }
}
