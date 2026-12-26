package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.weapons.api.score.EnchantmentPower;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import net.minecraft.core.HolderLookup;

/**
 * How strong one of our weapons is, in power points: the level of its materials times what its
 * {@link io.github.virtuouz.slop.weapons.impl.data.Base} rolled. What the materials gain and pay
 * beside that is in {@link Trades}.
 */
final class Strength {
    private Strength() {}

    /** Weapons from before materials had levels, and named ones, go by the score stored on them. */
    static double power(HolderLookup.Provider registries, WeaponData data, PowerCurve curve) {
        return data.base()
                .map(base -> crafted(registries, data) * base.damage())
                .orElseGet(() -> curve.budget(data.score().orElse(0.0)));
    }

    /** The power of a crafted weapon of these materials. */
    static double crafted(HolderLookup.Provider registries, WeaponData data) {
        return level(registries, data) * EnchantmentPower.SWORD_SPEED;
    }

    /**
     * The head's level counts for two thirds, the handle's for one, as with all that materials do.
     * So each part brings its own share, and a cheap one never gets the level of a dear one.
     */
    static double level(HolderLookup.Provider registries, WeaponData data) {
        return Trade.mix(
                level(registries, data, Part.Slot.BLADE),
                level(registries, data, Part.Slot.HANDLE));
    }

    private static double level(HolderLookup.Provider registries, WeaponData data, Part.Slot slot) {
        return data.material(slot)
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id))
                .map(Material::level)
                .orElse(Material.IRON_LEVEL);
    }

    /** The factors on these materials that give a power within the asked one. */
    static Range asked(HolderLookup.Provider registries, WeaponData data, Range power) {
        double crafted = crafted(registries, data);
        return new Range(power.min() / crafted, power.max() / crafted);
    }
}
