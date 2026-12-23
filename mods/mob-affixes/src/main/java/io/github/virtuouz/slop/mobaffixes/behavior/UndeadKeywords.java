package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;

/** Keywords of zombies, skeletons and creepers. */
final class UndeadKeywords {
    private UndeadKeywords() {}

    static void register() {
        Behaviors.add(Keywords.ROTTING, new Rotting());
        Behaviors.add(Keywords.HORDE, new Horde());
        Behaviors.add(Keywords.HEXED, HitKeywords.debuff(MobEffects.WEAKNESS));
        Behaviors.add(Keywords.FROST, HitKeywords.debuff(MobEffects.MOVEMENT_SLOWDOWN));
        Behaviors.add(Keywords.UNSTABLE, new Unstable());
        Behaviors.add(Keywords.MIASMA, new Miasma());
    }

    private static final class Rotting implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            if (!hit.blocked() && Effects.canAffect(hit.target())) {
                Effects.give(hit, MobEffects.HUNGER, values);
                Effects.give(hit, MobEffects.CONFUSION, values);
            }
        }
    }

    private static final class Horde implements Behavior {
        @Override
        public void onHurt(Mob mob, DamageSource source, Values values) {
            LivingEntity foe =
                    source.getEntity() instanceof LivingEntity attacker && attacker != mob
                            ? attacker
                            : mob.getTarget();
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            String key = values.keyword().id();
            if (foe == null
                    || !Effects.canAffect(foe)
                    || foe.distanceToSqr(mob) > range * range
                    || !Cooldowns.ready(mob, key)) {
                return;
            }
            List<Zombie> called =
                    Summons.call(
                            mob,
                            EntityType.ZOMBIE,
                            values.whole("count"),
                            values.whole("max"),
                            zombie -> {});
            if (called.isEmpty()) {
                return;
            }
            Cooldowns.start(mob, key, values.ticks("cooldown_seconds"));
            if (mob.getTarget() == null) {
                called.forEach(zombie -> zombie.setTarget(foe));
            }
            mob.level()
                    .playSound(
                            null,
                            mob.blockPosition(),
                            SoundEvents.ZOMBIE_INFECT,
                            SoundSource.HOSTILE,
                            1,
                            0.6F);
        }
    }

    private static final class Unstable implements Behavior {
        private static final int VANILLA_FUSE = 30;

        @Override
        public void onAssign(Mob mob, Values values) {
            if (mob instanceof Creeper && !AffixedMobs.get(mob).tier().isMiniboss()) {
                // From the vanilla fuse, not the current one, so it is never shortened twice.
                double fuse = VANILLA_FUSE * (1 - values.get("fuse_reduction"));
                ((CreeperAccessor) mob)
                        .slop_mob_affixes$setFuse(Math.max(1, (int) Math.round(fuse)));
            }
        }
    }

    private static final class Miasma implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            // A creeper that survives its blast stands in its own cloud.
            mob.removeEffect(MobEffects.POISON);
        }

        @Override
        public void onBlast(Creeper creeper, Values values) {
            int ticks = values.ticks("cloud_seconds");
            int level = values.whole("level");
            float radius = (float) values.get("radius");
            if (ticks <= 0 || level <= 0 || radius <= 0) {
                return;
            }
            AreaEffectCloud cloud =
                    new AreaEffectCloud(
                            creeper.level(), creeper.getX(), creeper.getY(), creeper.getZ());
            cloud.setOwner(creeper);
            cloud.setRadius(radius);
            cloud.setDuration(ticks);
            cloud.addEffect(new MobEffectInstance(MobEffects.POISON, ticks, level - 1));
            creeper.level().addFreshEntity(cloud);
        }
    }
}
