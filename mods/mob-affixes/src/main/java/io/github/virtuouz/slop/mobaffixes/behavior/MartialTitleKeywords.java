package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Titles for zombies, skeletons, creepers and spiders. */
final class MartialTitleKeywords {
    private MartialTitleKeywords() {}

    static void register() {
        Behaviors.add(
                Keywords.GRAVELORD,
                new Court<>(
                        EntityType.ZOMBIE,
                        SoundEvents.ZOMBIE_VILLAGER_CONVERTED,
                        zombie -> {
                            equip(zombie, EquipmentSlot.HEAD, Items.IRON_HELMET);
                            equip(zombie, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
                            equip(zombie, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
                            equip(zombie, EquipmentSlot.FEET, Items.IRON_BOOTS);
                        }));
        Behaviors.add(
                Keywords.BONE_SOVEREIGN,
                new Court<>(
                        EntityType.SKELETON,
                        SoundEvents.SKELETON_CONVERTED_TO_STRAY,
                        // The helmet keeps daylight from burning them.
                        skeleton -> equip(skeleton, EquipmentSlot.HEAD, Items.IRON_HELMET)));
        Behaviors.add(Keywords.WALKING_CATACLYSM, new WalkingCataclysm());
        Behaviors.add(Keywords.SILK_TYRANT, new SilkTyrant());
    }

    /** Equipment that never drops, so a summoner can't be farmed for it. */
    private static void equip(Mob mob, EquipmentSlot slot, Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, 0);
    }

    /** The living target it can see and may attack, or null. */
    private static LivingEntity quarry(Mob mob) {
        LivingEntity target = mob.getTarget();
        return target != null && Effects.canAffect(target) && mob.hasLineOfSight(target)
                ? target
                : null;
    }

    /** Raises guards of one kind whenever it has someone to fight. */
    private static final class Court<T extends Mob> implements Behavior {
        private static final int SCAN_TICKS = 20;

        private final EntityType<T> type;
        private final SoundEvent sound;
        private final Consumer<T> equip;

        private Court(EntityType<T> type, SoundEvent sound, Consumer<T> equip) {
            this.type = type;
            this.sound = sound;
            this.equip = equip;
        }

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.use(mob, cooldown + ".scan", SCAN_TICKS)
                    || !Cooldowns.ready(mob, cooldown)
                    || quarry(mob) == null) {
                return;
            }
            if (!Summons.call(mob, type, values.whole("count"), values.whole("max"), equip)
                    .isEmpty()) {
                Cooldowns.start(mob, cooldown, values.ticks("cooldown_seconds"));
                mob.playSound(sound, 1.5F, 0.8F);
            }
        }
    }

    /** A creeper that survives its own blast, rests, and does it again. */
    private static final class WalkingCataclysm implements Behavior {
        private static final String REST = Keywords.WALKING_CATACLYSM.id() + ".rest";
        private static final int RING_PULSE_TICKS = 5;
        private static final int RING_POINTS = 64;

        @Override
        public void onAssign(Mob mob, Values values) {
            if (mob instanceof Creeper creeper) {
                setFuse(creeper, values);
            }
        }

        @Override
        public void tick(Mob mob, Values values) {
            if (!(mob instanceof Creeper creeper)) {
                return;
            }
            if (!Cooldowns.ready(creeper, REST)) {
                calm(creeper);
                return;
            }
            setFuse(creeper, values);
            CreeperAccessor fuse = (CreeperAccessor) creeper;
            // A fall adds to the swell, which would cut the warning short.
            if (fuse.slop_mob_affixes$getSwell() > fuse.slop_mob_affixes$getOldSwell() + 1) {
                fuse.slop_mob_affixes$setSwell(fuse.slop_mob_affixes$getOldSwell());
            }
            if (creeper.getSwellDir() > 0
                    && fuse.slop_mob_affixes$getSwell() % RING_PULSE_TICKS == 1) {
                showRadius(creeper, values);
            }
        }

        @Override
        public boolean replaceBlast(Creeper creeper, Values values) {
            // It isn't a melee hit, but it is how this mob attacks, so its hit keywords apply.
            creeper.level()
                    .explode(
                            creeper,
                            creeper.getX(),
                            creeper.getY(),
                            creeper.getZ(),
                            power(creeper, values),
                            Level.ExplosionInteraction.MOB);
            Behaviors.forEach(creeper, (behavior, other) -> behavior.onBlast(creeper, other));
            calm(creeper);
            Cooldowns.start(creeper, REST, values.ticks("cooldown_seconds"));
            return true;
        }

        private static void setFuse(Creeper creeper, Values values) {
            ((CreeperAccessor) creeper)
                    .slop_mob_affixes$setFuse(Math.max(1, values.ticks("warning_seconds")));
        }

        /** Doubled for a charged creeper, as in vanilla. */
        private static float power(Creeper creeper, Values values) {
            return (float) values.get("power") * (creeper.isPowered() ? 2 : 1);
        }

        private static void calm(Creeper creeper) {
            CreeperAccessor fuse = (CreeperAccessor) creeper;
            fuse.slop_mob_affixes$setSwell(0);
            fuse.slop_mob_affixes$setOldSwell(0);
            creeper.setSwellDir(-1);
            creeper.getEntityData().set(CreeperAccessor.slop_mob_affixes$ignitedData(), false);
        }

        /** A ring as far out as the blast can hurt. */
        private static void showRadius(Creeper creeper, Values values) {
            ServerLevel level = (ServerLevel) creeper.level();
            double radius = power(creeper, values) * 2;
            for (int i = 0; i < RING_POINTS; i++) {
                double angle = Math.PI * 2 * i / RING_POINTS;
                level.sendParticles(
                        ParticleTypes.FLAME,
                        creeper.getX() + Math.cos(angle) * radius,
                        creeper.getY() + 0.2,
                        creeper.getZ() + Math.sin(angle) * radius,
                        1,
                        0,
                        0,
                        0,
                        0);
            }
        }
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
