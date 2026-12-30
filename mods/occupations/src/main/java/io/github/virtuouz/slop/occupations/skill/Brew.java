package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/** The bottle and splash are vanilla, including friendly fire. */
record Brew(
        int range, int windup, int cooldown, int heals, Optional<TagKey<EntityType<?>>> patients)
        implements Skill {
    static final MapCodec<Brew> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.intRange(2, 10)
                                            .optionalFieldOf("range", 10)
                                            .forGetter(Brew::range),
                                    Codec.intRange(10, 200)
                                            .optionalFieldOf("windup_ticks", 18)
                                            .forGetter(Brew::windup),
                                    Codec.intRange(20, 1200)
                                            .optionalFieldOf("cooldown_ticks", 50)
                                            .forGetter(Brew::cooldown),
                                    Codec.intRange(0, 32)
                                            .optionalFieldOf("heals", 2)
                                            .forGetter(Brew::heals),
                                    TagKey.codec(Registries.ENTITY_TYPE)
                                            .optionalFieldOf("patients")
                                            .forGetter(Brew::patients))
                            .apply(i, Brew::new));
    private static final AttachmentType<Fight> HEALS = Fight.counter("heals");

    @Override
    public Type type() {
        return Type.BREW;
    }

    @Override
    public Runnable start(Mob mob) {
        Runnable end = Fight.start(mob, HEALS, new Throw(mob));
        if (!(mob instanceof Piglin piglin)) return end;
        // A piglin's brain otherwise walks it into its own splash between throws.
        Runnable hold =
                Goals.add(
                        Goals.actions(mob),
                        1,
                        new Goal() {
                            @Override
                            public boolean canUse() {
                                return piglin.getTarget() instanceof Player player
                                        && Fight.fighting(piglin, player)
                                        && piglin.closerThan(player, range)
                                        && piglin.hasLineOfSight(player);
                            }

                            @Override
                            public boolean requiresUpdateEveryTick() {
                                return true;
                            }

                            @Override
                            public void tick() {
                                piglin.getNavigation().stop();
                                piglin.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                            }
                        });
        return () -> {
            hold.run();
            end.run();
        };
    }

    private final class Throw extends Goal {
        private final Mob mob;
        private final ServerLevel level;
        private Player enemy;
        private LivingEntity recipient;
        private boolean helping;
        private int left;
        private long next;

        Throw(Mob mob) {
            this.mob = mob;
            level = (ServerLevel) mob.level();
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private boolean friend(Mob ally) {
            if (mob.isAlliedTo(ally)) return true;
            return patients.isPresent()
                    && ally.getType().is(patients.get())
                    && mob.getTeam() == null
                    && ally.getTeam() == null
                    && mob.getTarget() != ally
                    && ally.getTarget() != mob;
        }

        private boolean wounded(Mob ally) {
            return ally != mob
                    && friend(ally)
                    && ally.isAlive()
                    && ally.getHealth() < ally.getMaxHealth()
                    && !ally.isInvertedHealAndHarm()
                    && inReach(ally);
        }

        private boolean inReach(LivingEntity target) {
            return mob.closerThan(target, range) && mob.hasLineOfSight(target);
        }

        @Override
        public boolean canUse() {
            if (level.getGameTime() < next
                    || !(mob.getTarget() instanceof Player player)
                    || !Fight.fighting(mob, player)) {
                return false;
            }
            enemy = player;
            recipient = null;
            if (Fight.ready(mob, HEALS, heals)) {
                recipient =
                        level
                                .getEntitiesOfClass(
                                        Mob.class,
                                        mob.getBoundingBox().inflate(range),
                                        this::wounded)
                                .stream()
                                .min(Comparator.comparingDouble(Mob::getHealth))
                                .orElse(null);
            }
            helping = recipient != null;
            if (!helping) {
                recipient = enemy;
            }
            return inReach(recipient);
        }

        @Override
        public void start() {
            left = windup;
            mob.getNavigation().stop();
            mob.setAggressive(true);
            mob.playSound(SoundEvents.BOTTLE_FILL, 1.5F, helping ? 1.3F : 0.75F);
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0;
        }

        @Override
        public void tick() {
            if (left <= 0) {
                return;
            }
            if (!Fight.fighting(mob, enemy)
                    || !inReach(recipient)
                    || helping && (!wounded((Mob) recipient) || !Fight.ready(mob, HEALS, heals))) {
                left = 0;
                return;
            }
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(recipient, 30, 30);
            if (left % 3 == 0) {
                level.sendParticles(
                        helping ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.WITCH,
                        mob.getX(),
                        mob.getEyeY() + 0.2,
                        mob.getZ(),
                        5,
                        0.3,
                        0.15,
                        0.3,
                        0.03);
            }
            if (--left > 0) {
                return;
            }

            ThrownPotion bottle = new ThrownPotion(level, mob);
            bottle.setItem(
                    PotionContents.createItemStack(
                            Items.SPLASH_POTION, helping ? Potions.HEALING : Potions.HARMING));
            Vec3 aim = recipient.position().add(0, 0.5, 0).subtract(bottle.position());
            // Allow for gravity over the flight. No tracking once it leaves the hand.
            double distance = aim.horizontalDistance();
            bottle.shoot(aim.x, aim.y + 0.048 * distance * distance, aim.z, 0.8F, 0);
            mob.swing(InteractionHand.MAIN_HAND);
            mob.playSound(SoundEvents.WITCH_THROW, 1, 1);
            level.addFreshEntity(bottle);
            if (helping) {
                Fight.spend(mob, HEALS, cooldown);
            }
            next = level.getGameTime() + cooldown;
        }

        @Override
        public void stop() {
            mob.setAggressive(false);
            recipient = null;
            enemy = null;
        }
    }
}
