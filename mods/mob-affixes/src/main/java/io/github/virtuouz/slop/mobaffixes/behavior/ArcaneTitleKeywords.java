package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Titles for witches and evokers, and the registration of the Void Herald. */
final class ArcaneTitleKeywords {
    private static final int SCAN_TICKS = 20;

    private ArcaneTitleKeywords() {}

    static void register() {
        Behaviors.add(Keywords.VOID_HERALD, new VoidHeraldMoves());
        Behaviors.add(Keywords.HEXMOTHER, new Hexmother());
        Behaviors.add(Keywords.ARCHSUMMONER, new Archsummoner());
    }

    private static boolean inRange(Mob mob, LivingEntity target) {
        return target.level() == mob.level()
                && Effects.canAffect(target)
                && mob.distanceTo(target) <= mob.getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    /** The target an attack may start on, or null. */
    private static LivingEntity target(Mob mob) {
        LivingEntity target = mob.getTarget();
        return target != null && inRange(mob, target) && mob.hasLineOfSight(target) ? target : null;
    }

    private static final class Hexmother implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.use(mob, cooldown + ".scan", SCAN_TICKS)
                    || !Cooldowns.ready(mob, cooldown)) {
                return;
            }
            LivingEntity target = target(mob);
            if (target == null) {
                return;
            }
            Cooldowns.start(mob, cooldown, values.ticks("cooldown_seconds"));
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 spot = target.position();
            double radius = values.get("radius");
            int warning = values.ticks("warning_seconds");
            AreaAttacks.warn(
                    level, spot, warning, ParticleTypes.WITCH, radius, SoundEvents.WITCH_CELEBRATE);
            Delayed.run(level, warning, () -> curse(mob, spot, radius, values));
        }

        private static void curse(Mob mob, Vec3 spot, double radius, Values values) {
            if (!mob.isAlive() || mob.isRemoved()) {
                return;
            }
            int ticks = values.ticks("effect_seconds");
            AABB area = new AABB(spot, spot).inflate(radius);
            for (ServerPlayer player :
                    mob.level().getEntitiesOfClass(ServerPlayer.class, area, Effects::canAffect)) {
                double x = player.getX() - spot.x;
                double z = player.getZ() - spot.z;
                if (x * x + z * z <= radius * radius) {
                    Effects.give(player, MobEffects.WEAKNESS, ticks, 1, mob);
                    Effects.give(player, MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, mob);
                    Effects.give(player, MobEffects.POISON, ticks, 1, mob);
                }
            }
        }
    }

    private static final class Archsummoner implements Behavior {
        // The resistance lasts twice this, so it ends within a second of the last mob dying.
        private static final int CHECK_TICKS = 10;
        // How long the vexes of a vanilla evoker live.
        private static final int VEX_MIN_LIFE_SECONDS = 30;
        private static final int VEX_MAX_LIFE_SECONDS = 119;

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.use(mob, cooldown + ".scan", CHECK_TICKS)) {
                return;
            }
            if (Cooldowns.ready(mob, cooldown) && target(mob) != null) {
                callWave(mob, values);
            }
            int level = values.whole("resistance_level");
            if (level > 0 && !Summons.of(mob).isEmpty()) {
                mob.addEffect(
                        new MobEffectInstance(
                                MobEffects.DAMAGE_RESISTANCE,
                                CHECK_TICKS * 2,
                                level - 1,
                                false,
                                false,
                                false));
            }
        }

        private static void callWave(Mob mob, Values values) {
            int max = values.whole("max");
            int vindicators =
                    Summons.call(
                                    mob,
                                    EntityType.VINDICATOR,
                                    values.whole("vindicators"),
                                    max,
                                    Archsummoner::giveKeyword)
                            .size();
            int vexes =
                    Summons.call(
                                    mob,
                                    EntityType.VEX,
                                    values.whole("vexes"),
                                    max,
                                    vex -> serve(vex, mob))
                            .size();
            if (vindicators + vexes > 0) {
                Cooldowns.start(mob, values.keyword().id(), values.ticks("cooldown_seconds"));
                mob.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 1);
            }
        }

        private static void serve(Vex vex, Mob evoker) {
            vex.setOwner(evoker);
            vex.setBoundOrigin(vex.blockPosition());
            vex.setLimitedLife(
                    20
                            * vex.getRandom()
                                    .nextIntBetweenInclusive(
                                            VEX_MIN_LIFE_SECONDS, VEX_MAX_LIFE_SECONDS));
            giveKeyword(vex);
        }

        private static void giveKeyword(Mob called) {
            if (AffixedMobs.isEligible(called)) {
                AffixRoller roller =
                        new AffixRoller(SlopMobAffixes.CONFIG.get(), called.getRandom());
                AffixedMobs.assign(
                        called,
                        Tier.LEATHER,
                        roller.rollKeywords(Tier.LEATHER, AffixedMobs.typeOf(called), true),
                        true);
            }
        }
    }
}
