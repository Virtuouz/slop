package io.github.virtuouz.slop.core.api.scene;

import net.minecraft.resources.ResourceLocation;

/** Something that starts a scene, with its settings. Register types with {@link SceneTriggers}. */
public interface SceneTrigger {
    /** The id it was registered with. */
    ResourceLocation type();
}
