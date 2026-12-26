package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Creatures that only exist as part of a boss's fight: what it calls, and what stands at its side.
 * They are monsters like others to a weapon. But whoever hands out something for monsters, or makes
 * them stronger, leaves these out.
 *
 * <p>A mod names its own in the tag {@code slop_core:called} of entity types.
 */
public final class Called {
    public static final TagKey<EntityType<?>> TAG =
            TagKey.create(
                    Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath("slop_core", "called"));

    private Called() {}

    /** On both sides. */
    public static boolean is(Entity entity) {
        return entity.getType().is(TAG);
    }
}
