package io.github.virtuouz.slop.core.api.gear.effect;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** What must be true for an effect to act. All conditions of an effect must be. */
public interface Condition {
    ResourceLocation type();

    boolean test(EffectContext context);

    /** For the tooltip, such as "against enemies with blood". */
    default Component describe() {
        return Component.translatable(type().toLanguageKey("condition"));
    }
}
