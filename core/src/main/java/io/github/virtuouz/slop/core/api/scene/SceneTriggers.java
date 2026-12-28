package io.github.virtuouz.slop.core.api.scene;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.scene.step.DragonFightEnded;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The trigger types. A mod registers one, and calls {@link #fire} when it happens: every scene that
 * names it starts, without the scene or this mod knowing more.
 */
public final class SceneTriggers {
    static final TypeRegistry<SceneTrigger> TYPES =
            new TypeRegistry<>("trigger", SceneTrigger::type);

    static {
        register(DragonFightEnded.TYPE, DragonFightEnded.CODEC);
    }

    private SceneTriggers() {}

    public static void register(ResourceLocation id, MapCodec<? extends SceneTrigger> codec) {
        TYPES.register(id, codec);
    }

    /**
     * Starts every scene with a trigger of this class that wants it, in the order of their ids.
     * Scenes that find their place taken don't start, unless they replace the other.
     */
    public static <T extends SceneTrigger> void fire(
            Class<T> type, Predicate<T> wants, ServerLevel level, Vec3 origin) {
        Scenes.definitions().entrySet().stream()
                .filter(entry ->
                        entry.getValue().triggers().stream()
                                .anyMatch(t -> type.isInstance(t) && wants.test(type.cast(t))))
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> Scenes.play(level, entry.getKey(), origin));
    }
}
