package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Universal keywords with an action of their own: teleports, lightning, blasts and loot. */
final class ActionKeywords {
    private static final int BLINK_TRIES = 16;

    /** Leaves dropped loot, XP, armor stands and other things that aren't alive untouched. */
    private static final ExplosionDamageCalculator ONLY_THE_LIVING =
            new ExplosionDamageCalculator() {
                @Override
                public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                    return Effects.canAffect(entity);
                }

                @Override
                public float getKnockbackMultiplier(Entity entity) {
                    return Effects.canAffect(entity) ? 1 : 0;
                }
            };

    private ActionKeywords() {}

    static void register() {
        Behaviors.add(
                Keywords.BLINKING,
                new Behavior() {
                    @Override
                    public void onHurt(Mob mob, DamageSource source, Values values) {
                        blink(mob, values);
                    }
                });
        Behaviors.add(
                Keywords.STORM,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        callStorm(mob, values);
                    }
                });
        Behaviors.add(
                Keywords.DETONATION,
                new Behavior() {
                    @Override
                    public void onDeath(Mob mob, DamageSource source, Values values) {
                        detonate(mob, values);
                    }
                });
        Behaviors.add(
                Keywords.FORTUNE,
                new Behavior() {
                    @Override
                    public double xpMultiplier(Mob mob, Values values) {
                        return values.get("bonus_xp_multiplier");
                    }

                    @Override
                    public int extraLootRolls(Mob mob, Values values) {
                        return values.whole("extra_loot_rolls");
                    }
                });
    }

    private static void blink(Mob mob, Values values) {
        String timer = values.keyword().id();
        if (mob.isPassenger()
                || !Cooldowns.ready(mob, timer)
                || mob.getRandom().nextDouble() >= values.get("chance")) {
            return;
        }
        double range = values.get("range");
        int height = (int) range;
        Vec3 from = mob.position();
        for (int i = 0; i < BLINK_TRIES; i++) {
            double x = from.x + (mob.getRandom().nextDouble() * 2 - 1) * range;
            double y = mob.getBlockY() + mob.getRandom().nextInt(height * 2 + 1) - height;
            double z = from.z + (mob.getRandom().nextDouble() * 2 - 1) * range;
            // Looks down for ground, and stays put if that spot is blocked or wet.
            if (!mob.randomTeleport(x, y, z, false)) {
                continue;
            }
            if (mob.position().distanceTo(from) > range) {
                mob.teleportTo(from.x, from.y, from.z);
                continue;
            }
            Cooldowns.start(mob, timer, values.ticks("cooldown_seconds"));
            showBlink(mob, from);
            showBlink(mob, mob.position());
            return;
        }
    }

    private static void showBlink(Mob mob, Vec3 spot) {
        ServerLevel level = (ServerLevel) mob.level();
        double half = mob.getBbHeight() / 2;
        Fx.particles(
                level,
                ParticleTypes.PORTAL,
                spot.x,
                spot.y + half,
                spot.z,
                32,
                0.3,
                half,
                0.3,
                0.5);
        level.playSound(
                null,
                spot.x,
                spot.y,
                spot.z,
                SoundEvents.ENDERMAN_TELEPORT,
                mob.getSoundSource(),
                1,
                1);
    }

    private static void callStorm(Mob mob, Values values) {
        String timer = values.keyword().id();
        LivingEntity target = mob.getTarget();
        if (target == null
                || !target.isAlive()
                || target.level() != mob.level()
                || !Effects.canAffect(target)
                || !Cooldowns.ready(mob, timer)
                || mob.distanceTo(target) > mob.getAttributeValue(Attributes.FOLLOW_RANGE)
                || !mob.hasLineOfSight(target)
                || !Cooldowns.every(mob, timer, values.ticks("interval_seconds"))) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 spot = target.position();
        int warning = values.ticks("warning_seconds");
        AreaAttacks.warn(
                level,
                spot,
                warning,
                ParticleTypes.ELECTRIC_SPARK,
                AreaAttacks.STRIKE_RADIUS,
                SoundEvents.BEACON_ACTIVATE);
        Delayed.run(
                level,
                warning,
                () -> {
                    if (mob.isAlive() && !mob.isRemoved()) {
                        AreaAttacks.strike(level, spot, mob, (float) values.get("damage"));
                    }
                });
    }

    private static void detonate(Mob mob, Values values) {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 spot = mob.position();
        float power = (float) values.get("power");
        int delay = values.ticks("delay_seconds");
        AreaAttacks.warn(
                level, spot, delay, ParticleTypes.FLAME, power * 2, SoundEvents.CREEPER_PRIMED);
        Delayed.run(
                level,
                delay,
                () ->
                        Behaviors.withoutHits(() ->
                                level.explode(
                                        mob,
                                        level.damageSources().explosion(mob, mob),
                                        ONLY_THE_LIVING,
                                        spot,
                                        power,
                                        false,
                                        Level.ExplosionInteraction.NONE)));
    }
}
