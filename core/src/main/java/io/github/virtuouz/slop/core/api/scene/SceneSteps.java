package io.github.virtuouz.slop.core.api.scene;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.scene.step.BuiltInSteps;
import net.minecraft.resources.ResourceLocation;

/** The step types. Mods add their own with {@link #register}. */
public final class SceneSteps {
    static final TypeRegistry<SceneStep> TYPES = new TypeRegistry<>("step", SceneStep::type);

    static {
        BuiltInSteps.register();
    }

    private SceneSteps() {}

    /** A step's settings can't use the names {@code type}, {@code at} and {@code safe}. */
    public static void register(ResourceLocation id, MapCodec<? extends SceneStep> codec) {
        TYPES.register(id, codec);
    }
}
