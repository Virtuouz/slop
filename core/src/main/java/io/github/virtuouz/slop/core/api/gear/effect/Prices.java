package io.github.virtuouz.slop.core.api.gear.effect;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.score.Price;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import net.minecraft.resources.ResourceLocation;

public final class Prices {
    /**
     * That of an effect without {@code price} and {@code share} in its file. It is never rolled and
     * costs nothing; whoever gives it to a piece of gear says how strong it is.
     */
    public static final PriceType FREE =
            new PriceType() {
                @Override
                public ResourceLocation type() {
                    return EffectTypes.id("free");
                }

                @Override
                public Price price() {
                    // Written into a roll all the same, it does nothing.
                    return hitsPerSecond -> Double.POSITIVE_INFINITY;
                }
            };

    private Prices() {}

    /**
     * @param codec reads the fields next to {@code type} in an effect file
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends PriceType> codec) {
        EffectTypes.PRICES.register(id, codec);
    }
}
