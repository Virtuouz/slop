package io.github.virtuouz.slop.core.api.gear.effect;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import net.minecraft.resources.ResourceLocation;

public final class Prices {
    private Prices() {}

    /**
     * @param codec reads the fields next to {@code type} in an effect file
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends PriceType> codec) {
        EffectTypes.PRICES.register(id, codec);
    }
}
