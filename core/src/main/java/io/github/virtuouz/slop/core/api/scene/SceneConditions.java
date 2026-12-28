package io.github.virtuouz.slop.core.api.scene;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.scene.step.BuiltInConditions;
import net.minecraft.resources.ResourceLocation;

/** The condition types. Mods add their own with {@link #register}. */
public final class SceneConditions {
    private static final TypeRegistry<SceneCondition> TYPES =
            new TypeRegistry<>("condition", SceneCondition::type);

    static {
        BuiltInConditions.register();
    }

    private SceneConditions() {}

    public static void register(ResourceLocation id, MapCodec<? extends SceneCondition> codec) {
        TYPES.register(id, codec);
    }

    /** Reads {@code {"type": ..., ...}}. */
    public static MapCodec<SceneCondition> codec() {
        return TYPES.codec();
    }
}
