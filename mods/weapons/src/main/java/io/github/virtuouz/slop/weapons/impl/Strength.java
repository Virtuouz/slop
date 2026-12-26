package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.weapons.api.score.EnchantmentPower;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import net.minecraft.core.HolderLookup;

/**
 * How strong one of our weapons is, in power points: the level of its materials times what its
 * {@link Base} rolled. What the materials gain and pay beside that is in {@link Trades}.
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

    /**
     * What the weapon is worth to loot, enchantments aside.
     *
     * @see GearScore
     */
    static double score(HolderLookup.Provider registries, WeaponData data, PowerCurve curve) {
        double speed = data.base().map(Base::speed).orElse(1.0);
        return GearScore.of(
                power(registries, data, curve) / IRON * speed * trade(registries, data).damage(),
                extras(registries, data),
                data.effects().size(),
                data.gems().size());
    }

    /** What the weapon must roll for damage to have a score within the asked ones. */
    static Range asked(HolderLookup.Provider registries, WeaponData data, ScoreRange score) {
        double crafted =
                crafted(registries, data)
                        / IRON
                        * data.base().map(Base::speed).orElse(1.0)
                        * trade(registries, data).damage();
        GearScore.Extras extras = extras(registries, data);
        int effects = data.effects().size();
        int gems = data.gems().size();
        return new Range(
                GearScore.strength(score.min(), extras, effects, gems) / crafted,
                GearScore.strength(score.max(), extras, effects, gems) / crafted);
    }

    private static GearScore.Extras extras(HolderLookup.Provider registries, WeaponData data) {
        Trade trade = trade(registries, data);
        Base base = data.base().orElse(Base.CRAFTED);
        return new GearScore.Extras(
                base.reach(),
                base.durability() * trade.durability(),
                base.block() / Math.sqrt(trade.blockLeak() * trade.blockCost()),
                trade.armor());
    }

    /** As with Slop Combat, so that a weapon has the same score whether that is there or not. */
    private static Trade trade(HolderLookup.Provider registries, WeaponData data) {
        return Trades.of(registries, data, true, LesserSpells.exist());
    }

    /** The power of a crafted weapon of iron. */
    static final double IRON = Material.IRON_LEVEL * EnchantmentPower.SWORD_SPEED;
}
