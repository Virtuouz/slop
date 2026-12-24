package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Titles for zombies, skeletons, creepers and spiders. */
final class MartialTitleKeywords {
    private MartialTitleKeywords() {}

    static void register() {
        Behaviors.add(Keywords.GRAVELORD, new GravelordMoves());
        Behaviors.add(Keywords.BONE_SOVEREIGN, new BoneSovereignMoves());
        Behaviors.add(Keywords.WALKING_CATACLYSM, new CataclysmMoves());
        Behaviors.add(Keywords.SILK_TYRANT, new SilkTyrant());
    }

    /** The living target it can see and may attack, or null. */
    private static LivingEntity quarry(Mob mob) {
        LivingEntity target = mob.getTarget();
        return target != null && Effects.canAffect(target) && mob.hasLineOfSight(target)
                ? target
                : null;
    }

    /** Webs a marked spot, then leaps at its target. */
    private static final class SilkTyrant implements Behavior {
        private static final int WARNING_TICKS = 30;
        private static final double MARK_RADIUS = 2;
        // A leap this high stays in the air for about as long as LEAP_REACH assumes.
        private static final double LEAP_HEIGHT = 0.5;
        private static final double LEAP_REACH = 7.5;
        private static final double LEAP_MAX_SPEED = 1.5;

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.ready(mob, cooldown)) {
                return;
            }
            LivingEntity target = quarry(mob);
            if (target == null
                    || mob.distanceTo(target) > mob.getAttributeValue(Attributes.FOLLOW_RANGE)) {
                return;
            }
            Cooldowns.start(mob, cooldown, values.ticks("cooldown_seconds"));
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 spot = target.position();
            BlockPos feet = target.blockPosition();
            AreaAttacks.warn(
                    level,
                    spot,
                    WARNING_TICKS,
                    ParticleTypes.ITEM_COBWEB,
                    MARK_RADIUS,
                    SoundEvents.SPIDER_AMBIENT);
            Delayed.run(
                    level,
                    WARNING_TICKS,
                    () -> {
                        if (!mob.isAlive() || mob.isRemoved()) {
                            return;
                        }
                        web(level, feet, values);
                        if (target.level() == level && Effects.canAffect(target)) {
                            pounce(mob, target);
                        }
                    });
        }

        /** Fills air at, under and then around the spot until enough webs are placed. */
        private static void web(ServerLevel level, BlockPos feet, Values values) {
            List<BlockPos> spots = new ArrayList<>(List.of(feet, feet.below()));
            for (BlockPos around : List.of(feet, feet.above())) {
                spots.add(around.north());
                spots.add(around.south());
                spots.add(around.east());
                spots.add(around.west());
                spots.add(around.north().east());
                spots.add(around.south().west());
                spots.add(around.north().west());
                spots.add(around.south().east());
            }
            int left = values.whole("webs");
            for (BlockPos pos : spots) {
                if (left > 0 && TemporaryWebs.place(level, pos, values.ticks("web_seconds"))) {
                    left--;
                }
            }
        }

        private static void pounce(Mob mob, LivingEntity target) {
            Vec3 way = target.position().subtract(mob.position()).multiply(1, 0, 1);
            double speed = Math.min(way.length() / LEAP_REACH, LEAP_MAX_SPEED);
            mob.setDeltaMovement(way.normalize().scale(speed).add(0, LEAP_HEIGHT, 0));
            mob.hurtMarked = true;
            mob.playSound(SoundEvents.SPIDER_HURT, 1.5F, 0.6F);
        }
    }
}
