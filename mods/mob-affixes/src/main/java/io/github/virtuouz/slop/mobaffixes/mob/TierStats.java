package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.MinibossSettings;
import io.github.virtuouz.slop.mobaffixes.config.TierSettings;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The health, damage and armor that come from the tier itself. */
public final class TierStats {
    private static final ResourceLocation TIER = SlopMobAffixes.id("tier");

    private TierStats() {}

    /** Called once, when the mob gets its tier. The game saves the result with the mob. */
    static void apply(Mob mob, Tier tier) {
        if (tier == Tier.NONE) {
            return;
        }
        if (tier.isMiniboss()) {
            fix(mob, tier);
        } else {
            TierSettings settings = SlopMobAffixes.CONFIG.get().tiers().normal(tier);
            multiply(mob, Attributes.MAX_HEALTH, settings.health());
            multiply(mob, Attributes.ATTACK_DAMAGE, settings.damage());
        }
        mob.setHealth(mob.getMaxHealth());
    }

    /**
     * Sets a miniboss's fixed values, and drops bonuses the game gave it, such as leader zombies.
     */
    private static void fix(Mob mob, Tier tier) {
        MinibossSettings settings = SlopMobAffixes.CONFIG.get().tiers().miniboss(tier);
        fix(mob, Attributes.MAX_HEALTH, settings.health());
        fix(mob, Attributes.ATTACK_DAMAGE, settings.damage());
        fix(mob, Attributes.ARMOR, settings.armor());
        fix(mob, Attributes.ARMOR_TOUGHNESS, settings.toughness());
    }

    private static void fix(Mob mob, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            Set.copyOf(instance.getModifiers()).forEach(instance::removeModifier);
            instance.setBaseValue(value);
        }
    }

    private static void multiply(Mob mob, Holder<Attribute> attribute, double multiplier) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(
                    new AttributeModifier(TIER, multiplier - 1, Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /**
     * Damage that isn't a melee hit, such as arrows, magic and blasts, ignores the damage
     * attribute, so the tier's bonus is applied here instead.
     */
    public static float scaleDamage(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof Mob mob)
                || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.THORNS)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        Tier tier = AffixedMobs.get(mob).tier();
        if (tier == Tier.NONE) {
            return amount;
        }
        var tiers = SlopMobAffixes.CONFIG.get().tiers();
        return (float)
                (amount
                        * (tier.isMiniboss()
                                ? tiers.miniboss(tier).otherDamage()
                                : tiers.normal(tier).damage()));
    }
}
