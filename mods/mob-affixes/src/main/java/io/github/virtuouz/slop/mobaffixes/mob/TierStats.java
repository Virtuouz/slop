package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.WithoutSwing;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.config.MinibossSettings;
import io.github.virtuouz.slop.mobaffixes.config.TierSettings;
import java.util.List;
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
    }

    private static void fix(Mob mob, Tier tier) {
        for (Holder<Attribute> attribute :
                List.of(
                        Attributes.MAX_HEALTH,
                        Attributes.ATTACK_DAMAGE,
                        Attributes.ARMOR,
                        Attributes.ARMOR_TOUGHNESS)) {
            AttributeInstance instance = mob.getAttribute(attribute);
            if (instance != null) {
                instance.setBaseValue(fixedValue(tier, attribute));
            }
        }
    }

    /** The miniboss's fixed value for an attribute, or infinity if it isn't fixed. */
    private static double fixedValue(Tier tier, Holder<Attribute> attribute) {
        MinibossSettings settings = SlopMobAffixes.CONFIG.get().tiers().miniboss(tier);
        if (attribute.equals(Attributes.MAX_HEALTH)) {
            return settings.health();
        } else if (attribute.equals(Attributes.ATTACK_DAMAGE)) {
            return settings.damage();
        } else if (attribute.equals(Attributes.ARMOR)) {
            return settings.armor();
        } else if (attribute.equals(Attributes.ARMOR_TOUGHNESS)) {
            return settings.toughness();
        }
        return Double.POSITIVE_INFINITY;
    }

    /** Keeps weapons, armor, effects and keywords from raising a miniboss's fixed values. */
    public static double limit(Mob mob, Holder<Attribute> attribute, double value) {
        Tier tier = AffixedMobs.get(mob).tier();
        return tier.isMiniboss() ? Math.min(value, fixedValue(tier, attribute)) : value;
    }

    private static void multiply(Mob mob, Holder<Attribute> attribute, double multiplier) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(
                    new AttributeModifier(TIER, multiplier - 1, Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /**
     * How many times more each health point counts for with Slop Combat. 1 without it, and for what
     * no swing dealt, as Slop Combat makes only swings stronger.
     */
    public static double combatToughness(Mob mob, DamageSource source) {
        Tier tier = AffixedMobs.get(mob).tier();
        return CombatSignals.isActive() && tier.isMiniboss() && !WithoutSwing.is(source)
                ? 1 + SlopMobAffixes.CONFIG.get().tiers().miniboss(tier).combatHealth() / 100
                : 1;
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
        AffixConfig config = SlopMobAffixes.CONFIG.get();
        double scaled =
                amount
                        * Behaviors.otherDamageMultiplier(mob)
                        * (tier.isMiniboss()
                                ? config.tiers().miniboss(tier).otherDamage()
                                : config.tiers().normal(tier).otherDamage());
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            scaled = Math.min(scaled, config.maxBlastDamage());
            if (!tier.isMiniboss()) {
                scaled = Math.max(scaled, amount); // never weaker than the same mob without a tier
            }
        }
        return (float) scaled;
    }
}
