package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Miniboss prefixes. */
final class MinibossPrefixKeywords {
    private static final int AURA_SCAN_TICKS = 20;
    private static final int BLINDNESS_WARNING_TICKS = 30;
    private static final int LEAP_FLIGHT_TICKS = 15;
    // Vanilla physics of a mob in the air: the share of its speed it keeps each tick.
    private static final double AIR_DRAG = 0.91;
    private static final double FALL_DRAG = 0.98;

    private MinibossPrefixKeywords() {}

    static void register() {
        Behaviors.add(Keywords.ANCIENT, new Ancient());
        Behaviors.add(Keywords.INFERNAL, new Infernal());
        Behaviors.add(
                Keywords.ABYSSAL,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        darken(mob, values);
                    }
                });
        Behaviors.add(Keywords.TITANIC, new Titanic());
        Behaviors.add(Keywords.ASCENDED, new Ascended());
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

    /** A hidden effect without an end. Milk or a command can take it away, so call every tick. */
    private static void keep(Mob mob, Holder<MobEffect> effect, int level) {
        if (level > 0 && !mob.hasEffect(effect)) {
            mob.addEffect(
                    new MobEffectInstance(
                            effect, MobEffectInstance.INFINITE_DURATION, level - 1, false, false));
        }
    }

    private static void darken(Mob mob, Values values) {
        String timer = values.keyword().id();
        double range = values.get("range");
        if (!Cooldowns.ready(mob, timer) || Effects.playersNear(mob, range).isEmpty()) {
            return;
        }
        Cooldowns.start(mob, timer, values.ticks("interval_seconds"));
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 spot = mob.position();
        AreaAttacks.warn(
                level,
                spot,
                BLINDNESS_WARNING_TICKS,
                ParticleTypes.SQUID_INK,
                range,
                SoundEvents.WARDEN_SONIC_CHARGE);
        Delayed.run(
                level,
                BLINDNESS_WARNING_TICKS,
                () -> {
                    if (!mob.isAlive() || mob.isRemoved()) {
                        return;
                    }
                    for (ServerPlayer player : level.players()) {
                        if (Effects.canAffect(player)
                                && player.distanceToSqr(spot) <= range * range) {
                            Effects.give(
                                    player,
                                    MobEffects.BLINDNESS,
                                    values.ticks("blindness_seconds"),
                                    1,
                                    mob);
                        }
                    }
                });
    }

    private static final class Ancient implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            modify(
                    mob,
                    values.keyword(),
                    Attributes.KNOCKBACK_RESISTANCE,
                    values.get("knockback_resistance"),
                    Operation.ADD_VALUE);
            keep(mob, MobEffects.DAMAGE_RESISTANCE, values.whole("resistance_level"));
        }

        @Override
        public void tick(Mob mob, Values values) {
            keep(mob, MobEffects.DAMAGE_RESISTANCE, values.whole("resistance_level"));
        }
    }

    private static final class Infernal implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            keep(mob, MobEffects.FIRE_RESISTANCE, 1);
        }

        @Override
        public void tick(Mob mob, Values values) {
            keep(mob, MobEffects.FIRE_RESISTANCE, 1);
            if (!Cooldowns.use(mob, values.keyword().id(), AURA_SCAN_TICKS)) {
                return;
            }
            double range = values.get("range");
            for (ServerPlayer player : Effects.playersNear(mob, range)) {
                player.igniteForTicks(values.ticks("ignite_seconds"));
            }
            ServerLevel level = (ServerLevel) mob.level();
            for (int i = 0; i < 32; i++) {
                double angle = Math.PI * 2 * i / 32;
                level.sendParticles(
                        ParticleTypes.FLAME,
                        mob.getX() + Math.cos(angle) * range,
                        mob.getY() + 0.2,
                        mob.getZ() + Math.sin(angle) * range,
                        1,
                        0,
                        0,
                        0,
                        0);
            }
        }
    }

    private static final class Titanic implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            // 1 is all of it.
            modify(mob, values.keyword(), Attributes.KNOCKBACK_RESISTANCE, 1, Operation.ADD_VALUE);
        }

        @Override
        public void onHit(Hit hit, Values values) {
            LivingEntity target = hit.target();
            boolean melee =
                    hit.source().is(DamageTypes.MOB_ATTACK)
                            || hit.source().is(DamageTypes.MOB_ATTACK_NO_AGGRO);
            if (hit.blocked() || !melee || !Effects.canAffect(target)) {
                return;
            }
            double strength =
                    values.get("launch_strength")
                            * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (strength <= 0) {
                return;
            }
            Vec3 away =
                    target.position()
                            .subtract(hit.mob().position())
                            .multiply(1, 0, 1)
                            .normalize()
                            .scale(strength);
            // Later, because the game may still add its own knockback, which would cap the height.
            Delayed.run(
                    (ServerLevel) target.level(),
                    0,
                    () -> {
                        target.setDeltaMovement(away.x, strength, away.z);
                        target.hasImpulse = true;
                        target.hurtMarked = true; // sends the motion to a player's client
                    });
        }
    }

    private static final class Ascended implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            modify(
                    mob,
                    values.keyword(),
                    Attributes.MOVEMENT_SPEED,
                    values.get("speed_bonus"),
                    Operation.ADD_MULTIPLIED_TOTAL);
            keep(mob, MobEffects.JUMP, values.whole("jump_boost_level"));
        }

        @Override
        public void tick(Mob mob, Values values) {
            keep(mob, MobEffects.JUMP, values.whole("jump_boost_level"));
            String airborne = values.keyword().id() + ".airborne";
            if (!Cooldowns.ready(mob, airborne)) {
                // No fall damage until it has landed from its own leap.
                mob.resetFallDistance();
                if (mob.onGround() || mob.isInWater() || mob.isInLava()) {
                    Cooldowns.start(mob, airborne, 0);
                }
                return;
            }
            LivingEntity target = mob.getTarget();
            if (!mob.onGround()
                    || mob.isPassenger()
                    || target == null
                    || target.level() != mob.level()
                    || !Effects.canAffect(target)) {
                return;
            }
            double distance = mob.distanceTo(target);
            if (distance < values.get("leap_min_distance")
                    || distance > values.get("leap_max_distance")
                    || !mob.hasLineOfSight(target)
                    || !Cooldowns.use(
                            mob, values.keyword().id(), values.ticks("leap_cooldown_seconds"))) {
                return;
            }
            leap(mob, target.position().subtract(mob.position()));
            Cooldowns.start(mob, airborne, Integer.MAX_VALUE);
        }

        /** Sets the speed that carries the mob that far in one jump. */
        private static void leap(Mob mob, Vec3 way) {
            double horizontalTicks = (1 - Math.pow(AIR_DRAG, LEAP_FLIGHT_TICKS)) / (1 - AIR_DRAG);
            double verticalTicks = (1 - Math.pow(FALL_DRAG, LEAP_FLIGHT_TICKS)) / (1 - FALL_DRAG);
            double terminal = -mob.getGravity() * FALL_DRAG / (1 - FALL_DRAG);
            // A lower target is jumped at as if level, or the mob would only slide off its ledge.
            double rise = Math.max(way.y, 0);
            double up = terminal + (rise - terminal * LEAP_FLIGHT_TICKS) / verticalTicks;
            mob.setDeltaMovement(way.x / horizontalTicks, up, way.z / horizontalTicks);
            mob.setOnGround(false);
            mob.hasImpulse = true;
            mob.playSound(SoundEvents.GOAT_LONG_JUMP, 2, 0.8F);
            ((ServerLevel) mob.level())
                    .sendParticles(
                            ParticleTypes.CLOUD,
                            mob.getX(),
                            mob.getY(),
                            mob.getZ(),
                            12,
                            0.4,
                            0.1,
                            0.4,
                            0.02);
        }
    }
}
