package io.github.virtuouz.slop.core.api.gear.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import net.minecraft.resources.ResourceLocation;

public final class Conditions {
    private Conditions() {}

    /**
     * @param codec reads the fields next to {@code type} in an effect file
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends Condition> codec) {
        EffectTypes.CONDITIONS.register(id, codec);
    }

    /** For data of a mod's own that holds conditions. Any may be in it, also ones added later. */
    public static Codec<Condition> codec() {
        return Codec.lazyInitialized(EffectTypes.CONDITIONS::codec);
    }
}
