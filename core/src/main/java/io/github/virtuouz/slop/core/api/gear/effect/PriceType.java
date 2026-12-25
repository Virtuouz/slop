package io.github.virtuouz.slop.core.api.gear.effect;

import io.github.virtuouz.slop.core.api.gear.score.Price;
import net.minecraft.resources.ResourceLocation;

/** How the {@code price} of an effect is calculated. */
public interface PriceType {
    ResourceLocation type();

    /** What one unit of the effect's strength costs. */
    Price price();
}
