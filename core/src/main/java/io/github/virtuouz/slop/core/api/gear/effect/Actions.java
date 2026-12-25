package io.github.virtuouz.slop.core.api.gear.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import net.minecraft.resources.ResourceLocation;

public final class Actions {
    private Actions() {}

    /**
     * @param codec reads the fields next to {@code type} in an effect file
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends Action> codec) {
        EffectTypes.ACTIONS.register(id, codec);
    }

    /** For actions that hold other actions. Any of them may be in it, also ones added later. */
    public static Codec<Action> codec() {
        return Codec.lazyInitialized(EffectTypes.ACTIONS::codec);
    }
}
