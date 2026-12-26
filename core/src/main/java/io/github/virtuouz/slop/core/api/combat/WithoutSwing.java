package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/**
 * Damage that no swing dealt, such as an arrow's. A combat engine makes swings stronger and nothing
 * else, so whatever a boss has against stronger players must leave this alone.
 *
 * <p>All projectiles are in it. A mod adds damage of its own, such as a spell's, to the tag {@code
 * slop_core:without_swing} of damage types.
 */
public final class WithoutSwing {
    public static final TagKey<DamageType> TAG =
            TagKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath("slop_core", "without_swing"));

    private WithoutSwing() {}

    public static boolean is(DamageSource source) {
        return source.is(TAG);
    }
}
