package io.github.virtuouz.slop.weapons.api.effect;

import io.github.virtuouz.slop.weapons.api.score.Price;
import net.minecraft.resources.ResourceLocation;

/** How the {@code price} of an effect is calculated. */
public interface PriceType {
    ResourceLocation type();

    /** What one unit of the effect's strength costs. */
    Price price();
}
