package io.github.virtuouz.slop.weapons.api.effect;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** When an effect goes off. */
public interface Trigger {
    /** The ID it was registered with. */
    ResourceLocation type();

    /** What has to be {@linkplain Effects#fire fired} for it. */
    default ResourceLocation event() {
        return type();
    }

    /** Goes off on every how many of those, counted per player and effect. */
    default int count() {
        return 1;
    }

    /** True if nothing fires it without Slop Combat, so it isn't rolled and sleeps without. */
    default boolean needsEngine() {
        return false;
    }

    /** For the tooltip, such as "On hit". */
    default Component describe() {
        return Component.translatable(type().toLanguageKey("trigger"), count());
    }
}
