package io.github.virtuouz.slop.weapons.api.effect;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.weapons.impl.effect.EffectTypes;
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
}
