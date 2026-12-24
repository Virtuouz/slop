package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Keywords that change the mob itself or its allies. */
final class StatKeywords {
    // How often auras look again. Their effects last twice as long, so they don't flicker.
    private static final int PACK_SCAN_TICKS = 20;
    private static final int VENGEANCE_CHECK_TICKS = 10;

    private StatKeywords() {}

    static void register() {
        Behaviors.add(
                Keywords.ARMORED,
                new Behavior() {
                    @Override
                    public void onAssign(Mob mob, Values values) {
                        Keyword keyword = values.keyword();
                        modify(
                                mob,
                                keyword,
                                Attributes.ARMOR,
                                values.get("armor"),
                                Operation.ADD_VALUE);
                        modify(
                                mob,
                                keyword,
                                Attributes.ARMOR_TOUGHNESS,
                                values.get("toughness"),
                                Operation.ADD_VALUE);
                    }
                });
        Behaviors.add(
                Keywords.SWIFT,
                new Behavior() {
                    @Override
                    public void onAssign(Mob mob, Values values) {
                        modify(
                                mob,
                                values.keyword(),
                                Attributes.MOVEMENT_SPEED,
                                values.get("speed_bonus"),
                                Operation.ADD_MULTIPLIED_TOTAL);
                    }
                });
        Behaviors.add(
                Keywords.BRUTAL,
                new Behavior() {
                    @Override
                    public void onAssign(Mob mob, Values values) {
                        modify(
                                mob,
                                values.keyword(),
                                Attributes.ATTACK_DAMAGE,
                                values.get("damage_bonus"),
                                Operation.ADD_MULTIPLIED_TOTAL);
                    }

                    @Override
                    public double otherDamageMultiplier(Mob mob, Values values) {
                        // A miniboss's damage is fixed.
                        return AffixedMobs.get(mob).tier().isMiniboss()
                                ? 1
                                : 1 + values.get("damage_bonus");
                    }
                });
        Behaviors.add(
                Keywords.STALWART,
                new Behavior() {
                    @Override
                    public void onAssign(Mob mob, Values values) {
                        modify(
                                mob,
                                values.keyword(),
                                Attributes.MAX_HEALTH,
                                values.get("health_bonus"),
                                Operation.ADD_MULTIPLIED_TOTAL);
                        modify(
                                mob,
                                values.keyword(),
                                Attributes.KNOCKBACK_RESISTANCE,
                                values.get("knockback_resistance"),
                                Operation.ADD_VALUE);
                    }
                });
        Behaviors.add(Keywords.MOLTEN, new Molten());
        Behaviors.add(Keywords.PHANTOM, new Phantom());
        Behaviors.add(
                Keywords.REGENERATING,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        if (Cooldowns.every(
                                mob, values.keyword().id(), values.ticks("interval_seconds"))) {
                            mob.heal(Fight.flatHeal(mob, values.get("heal")));
                        }
                    }
                });
        Behaviors.add(Keywords.PACK, new Pack());
        Behaviors.add(Keywords.VENGEANCE, new Vengeance());
    }

    private static void modify(
            Mob mob,
            Keyword keyword,
            Holder<Attribute> attribute,
            double amount,
            Operation operation) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(
                    new AttributeModifier(SlopMobAffixes.id(keyword.id()), amount, operation));
        }
    }

    private static final class Molten implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            resistFire(mob);
        }

        @Override
        public void tick(Mob mob, Values values) {
            // Milk or a command can take it away.
            resistFire(mob);
        }

        @Override
        public void onHit(Hit hit, Values values) {
            if (!hit.blocked()) {
                hit.target().igniteForTicks(values.ticks("ignite_seconds"));
            }
        }

        private static void resistFire(Mob mob) {
            if (!mob.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                mob.addEffect(
                        new MobEffectInstance(
                                MobEffects.FIRE_RESISTANCE,
                                MobEffectInstance.INFINITE_DURATION,
                                0,
                                false,
                                false));
            }
        }
    }

    private static final class Phantom implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            int ticks = values.ticks("invisible_seconds");
            if (Cooldowns.every(mob, values.keyword().id(), values.ticks("interval_seconds"))
                    && ticks > 0) {
                // No particles. The game hides the name of an invisible mob by itself.
                mob.addEffect(
                        new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false));
            }
        }
    }

    private static final class Pack implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            if (!Cooldowns.use(mob, values.keyword().id(), PACK_SCAN_TICKS)) {
                return;
            }
            int ticks = PACK_SCAN_TICKS * 2;
            for (Mob ally : Effects.alliesNear(mob, values.get("range"))) {
                Effects.give(
                        ally, MobEffects.MOVEMENT_SPEED, ticks, values.whole("speed_level"), mob);
                if (!AffixedMobs.get(ally).tier().isMiniboss()) {
                    Effects.give(
                            ally,
                            MobEffects.DAMAGE_BOOST,
                            ticks,
                            values.whole("strength_level"),
                            mob);
                }
            }
        }
    }

    private static final class Vengeance implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            // Left to run out after healing, so Strength from elsewhere is never removed.
            if (mob.getHealth() < mob.getMaxHealth() * values.get("below_health")
                    && Cooldowns.use(mob, values.keyword().id(), VENGEANCE_CHECK_TICKS)) {
                Effects.give(
                        mob,
                        MobEffects.DAMAGE_BOOST,
                        VENGEANCE_CHECK_TICKS * 2,
                        values.whole("strength_level"),
                        mob);
            }
        }
    }
}
