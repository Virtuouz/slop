package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;

/** Miniboss suffixes that any mob can have. */
final class MinibossEndingKeywords {
    // Copied on conversion, so a drowned that was a zombie can't revive a second time.
    private static final AttachmentType<Boolean> REVIVED =
            AttachmentRegistry.create(
                    SlopMobAffixes.id("undying_used"),
                    builder -> builder.persistent(Codec.BOOL).copyOnDeath());

    /** Warlords of these types call their own kind. Others call zombies. */
    private static final Set<EntityType<?>> GROUND_MONSTERS =
            Set.of(
                    EntityType.ZOMBIE,
                    EntityType.ZOMBIE_VILLAGER,
                    EntityType.HUSK,
                    EntityType.DROWNED,
                    EntityType.SKELETON,
                    EntityType.STRAY,
                    EntityType.BOGGED,
                    EntityType.WITHER_SKELETON,
                    EntityType.CREEPER,
                    EntityType.SPIDER,
                    EntityType.CAVE_SPIDER,
                    EntityType.ENDERMAN,
                    EntityType.WITCH,
                    EntityType.PIGLIN,
                    EntityType.ZOMBIFIED_PIGLIN,
                    EntityType.VINDICATOR,
                    EntityType.PILLAGER);

    private static final int SCAN_TICKS = 20;

    private MinibossEndingKeywords() {}

    static void register() {
        Behaviors.add(Keywords.UNDYING, new Undying());
        Behaviors.add(Keywords.WARLORD, new Warlord());
        Behaviors.add(Keywords.DEVOURER, new Devourer());
        Behaviors.add(Keywords.SHIELDBREAKER, new Shieldbreaker());
        Behaviors.add(Keywords.STORMCALLER, new Stormcaller());
    }

    /** A living target the mob can see. */
    private static LivingEntity visibleTarget(Mob mob) {
        LivingEntity target = mob.getTarget();
        return target != null
                        && target.level() == mob.level()
                        && Effects.canAffect(target)
                        && mob.distanceTo(target) <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)
                        && mob.hasLineOfSight(target)
                ? target
                : null;
    }

    private static final class Undying implements Behavior {
        @Override
        public boolean preventDeath(Mob mob, DamageSource source, Values values) {
            if (mob.hasAttached(REVIVED)) {
                return false;
            }
            mob.setAttached(REVIVED, true);
            mob.setHealth((float) (mob.getMaxHealth() * values.get("revive_health")));
            mob.clearFire();
            for (MobEffectInstance effect : List.copyOf(mob.getActiveEffects())) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    mob.removeEffect(effect.getEffect());
                }
            }
            // The client shows the totem particles and plays its sound.
            mob.level().broadcastEntityEvent(mob, (byte) 35);
            return true;
        }
    }

    private static final class Warlord implements Behavior {
        private static final String SCAN = Keywords.WARLORD.id() + ".scan";

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.use(mob, SCAN, SCAN_TICKS)
                    || !Cooldowns.ready(mob, cooldown)
                    || visibleTarget(mob) == null) {
                return;
            }
            EntityType<?> type =
                    GROUND_MONSTERS.contains(mob.getType()) ? mob.getType() : EntityType.ZOMBIE;
            if (call(mob, type, values)) {
                Cooldowns.start(mob, cooldown, values.ticks("cooldown_seconds"));
                mob.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.8F);
            }
        }

        @SuppressWarnings("unchecked")
        private boolean call(Mob caller, EntityType<?> type, Values values) {
            return !Summons.call(
                            caller,
                            (EntityType<Mob>) type,
                            values.whole("count"),
                            values.whole("max"),
                            this::enlist)
                    .isEmpty();
        }

        private void enlist(Mob minion) {
            // Zombified piglins would no longer count towards the limit.
            if (minion instanceof AbstractPiglin piglin) {
                piglin.setImmuneToZombification(true);
            }
            AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), minion.getRandom());
            AffixedMobs.assign(
                    minion,
                    Tier.LEATHER,
                    roller.rollKeywords(Tier.LEATHER, AffixedMobs.typeOf(minion), true),
                    true);
        }
    }

    private static final class Devourer implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            LivingEntity target = hit.target();
            if (hit.blocked() || !Effects.canAffect(target)) {
                return;
            }
            List<Holder<MobEffect>> buffs = new ArrayList<>();
            for (MobEffectInstance effect : target.getActiveEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) {
                    buffs.add(effect.getEffect());
                }
            }
            Mob mob = hit.mob();
            if (buffs.isEmpty()
                    || !target.removeEffect(buffs.get(mob.getRandom().nextInt(buffs.size())))) {
                return;
            }
            mob.heal((float) (mob.getMaxHealth() * values.get("heal")));
            ((ServerLevel) mob.level())
                    .sendParticles(
                            ParticleTypes.HEART,
                            mob.getX(),
                            mob.getY(1),
                            mob.getZ(),
                            5,
                            .3,
                            .2,
                            .3,
                            0);
        }
    }

    private static final class Shieldbreaker implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            LivingEntity target = hit.target();
            if (!Effects.canAffect(target)) {
                return;
            }
            disableShields(target, values.ticks("shield_disabled_seconds"));
            Effects.give(
                    target,
                    MobEffects.WEAKNESS,
                    values.ticks("weakness_seconds"),
                    values.whole("weakness_level"),
                    hit.mob());
        }

        /** Also sets the time when vanilla already disabled the shield for an axe. */
        private void disableShields(LivingEntity target, int ticks) {
            ItemStack used = target.isUsingItem() ? target.getUseItem() : ItemStack.EMPTY;
            boolean blocking = !used.isEmpty() && used.getUseAnimation() == UseAnim.BLOCK;
            if (target instanceof Player player && ticks > 0) {
                boolean disabled = blocking;
                if (blocking) {
                    player.getCooldowns().addCooldown(used.getItem(), ticks);
                }
                for (InteractionHand hand : InteractionHand.values()) {
                    if (player.getItemInHand(hand).is(Items.SHIELD)) {
                        player.getCooldowns().addCooldown(Items.SHIELD, ticks);
                        disabled = true;
                    }
                }
                if (disabled) {
                    // The shield break sound.
                    player.level().broadcastEntityEvent(player, (byte) 30);
                }
            }
            if (blocking && ticks > 0) {
                target.stopUsingItem();
            }
        }
    }

    private static final class Stormcaller implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            String timer = values.keyword().id();
            if (!Cooldowns.ready(mob, timer)) {
                return;
            }
            LivingEntity target = visibleTarget(mob);
            if (target == null || !Cooldowns.every(mob, timer, values.ticks("interval_seconds"))) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            int strikes = values.whole("strikes");
            int warning = values.ticks("warning_seconds");
            double first = mob.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < strikes; i++) {
                Vec3 spot = target.position();
                if (i > 0) {
                    // Beside the target's area, leaving a side open to run to.
                    double angle = first + Math.PI * 2 * (i - 1) / strikes;
                    double distance = AreaAttacks.STRIKE_RADIUS * 2;
                    spot = spot.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
                }
                strikeLater(level, mob, spot, warning, (float) values.get("damage"));
            }
        }

        private void strikeLater(ServerLevel level, Mob mob, Vec3 spot, int warning, float damage) {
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
                            AreaAttacks.strike(level, spot, mob, damage);
                        }
                    });
        }
    }
}
