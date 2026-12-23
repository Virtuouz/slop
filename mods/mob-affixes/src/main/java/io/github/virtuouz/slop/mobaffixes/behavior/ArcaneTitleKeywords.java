package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Optional;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Titles for endermen, witches and evokers. */
final class ArcaneTitleKeywords {
    private static final int SCAN_TICKS = 20;

    private ArcaneTitleKeywords() {}

    static void register() {
        Behaviors.add(Keywords.VOID_HERALD, new VoidHerald());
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

    private static final class VoidHerald implements Behavior {
        private static final int WARNING_TICKS = 30;
        private static final double WARNING_RADIUS = 1.5;
        private static final double[] DISTANCES_BEHIND = {2, 1.5, 3};
        private static final int[] HEIGHTS = {0, 1, -1};

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            String warning = cooldown + ".warning";
            if (!Cooldowns.ready(mob, cooldown) || !Cooldowns.ready(mob, warning)) {
                return;
            }
            LivingEntity target = target(mob);
            if (target == null || mob.isPassenger() || behind(mob, target).isEmpty()) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            Cooldowns.start(mob, warning, WARNING_TICKS + 1);
            AreaAttacks.warn(
                    level,
                    target.position(),
                    WARNING_TICKS,
                    ParticleTypes.PORTAL,
                    WARNING_RADIUS,
                    SoundEvents.ENDERMAN_STARE);
            Delayed.run(level, WARNING_TICKS, () -> arrive(mob, target, values));
        }

        private static void arrive(Mob mob, LivingEntity target, Values values) {
            if (!mob.isAlive() || mob.isRemoved() || mob.isPassenger() || !inRange(mob, target)) {
                return;
            }
            Optional<Vec3> spot = behind(mob, target);
            if (spot.isEmpty()) {
                return;
            }
            Vec3 from = mob.position();
            mob.getNavigation().stop();
            mob.teleportTo(spot.get().x, spot.get().y, spot.get().z);
            mob.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            show(mob, from);
            show(mob, spot.get());
            Effects.give(target, MobEffects.BLINDNESS, values.ticks("blindness_seconds"), 1, mob);
            Cooldowns.start(mob, values.keyword().id(), values.ticks("cooldown_seconds"));
        }

        /** A safe place for the mob just behind where the target is looking. */
        private static Optional<Vec3> behind(Mob mob, LivingEntity target) {
            Vec3 back = Vec3.directionFromRotation(0, target.getViewYRot(1)).scale(-1);
            for (double distance : DISTANCES_BEHIND) {
                for (int height : HEIGHTS) {
                    Vec3 spot =
                            new Vec3(
                                    target.getX() + back.x * distance,
                                    target.getBlockY() + height,
                                    target.getZ() + back.z * distance);
                    if (safe(mob, spot)) {
                        return Optional.of(spot);
                    }
                }
            }
            return Optional.empty();
        }

        private static boolean safe(Mob mob, Vec3 spot) {
            Level level = mob.level();
            BlockPos below = BlockPos.containing(spot.x, spot.y - 0.5, spot.z);
            AABB box = mob.getDimensions(Pose.STANDING).makeBoundingBox(spot);
            return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    && level.noCollision(mob, box)
                    && !level.containsAnyLiquid(box);
        }

        private static void show(Mob mob, Vec3 spot) {
            ServerLevel level = (ServerLevel) mob.level();
            double half = mob.getBbHeight() / 2;
            level.sendParticles(
                    ParticleTypes.PORTAL, spot.x, spot.y + half, spot.z, 32, 0.3, half, 0.3, 0.5);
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
