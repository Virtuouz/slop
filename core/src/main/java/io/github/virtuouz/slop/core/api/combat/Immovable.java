package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.gear.Harm;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Creatures that no gem, effect or spell of a player throws, pulls, holds or swaps: bosses, what
 * belongs to a boss's fight ({@link Called}), and whatever a mod names in the tag {@code
 * slop_core:immovable} of entity types. The one place that decides it, so ask here. For players see
 * {@link MayMove}.
 */
public final class Immovable {
    public static final TagKey<EntityType<?>> TAG =
            TagKey.create(
                    Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath("slop_core", "immovable"));

    private Immovable() {}

    /** On the server. */
    public static boolean is(LivingEntity creature) {
        return creature.getType().is(TAG) || Called.is(creature) || Harm.isBoss(creature);
    }
}
