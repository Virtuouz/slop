package io.github.virtuouz.slop.core.api.gear.effect;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What an effect does. To hurt the target use {@link Effects#damage}, which keeps the rules for
 * effect damage.
 */
public interface Action {
    ResourceLocation type();

    void run(EffectContext context);

    /** For the tooltip, with the numbers of a weapon on which the effect has this strength. */
    default Component describe(double strength) {
        return Component.translatable(type().toLanguageKey("action"));
    }
}
