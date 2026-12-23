package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;

/** Keywords for blazes, piglins, phantoms and evokers. */
final class RaiderKeywords {
    // How often auras and summoners look again. Aura effects last twice as long.
    private static final int SCAN_TICKS = 20;

    private RaiderKeywords() {}

    static void register() {
        Behaviors.add(Keywords.WHITEFLAME, new Whiteflame());
        Behaviors.add(Keywords.SMOKE, HitKeywords.debuff(MobEffects.BLINDNESS));
        Behaviors.add(Keywords.GILDED, new Gilded());
        Behaviors.add(Keywords.WARBAND, new Warband());
        Behaviors.add(Keywords.UMBRAL, HitKeywords.debuff(MobEffects.DARKNESS));
        Behaviors.add(Keywords.TALONS, HitKeywords.debuff(MobEffects.LEVITATION));
        Behaviors.add(Keywords.HEXBOUND, new Hexbound());
        Behaviors.add(Keywords.LEGION, new Legion());
    }

    private static final class Whiteflame implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            if (!hit.blocked()
                    && hit.source().getDirectEntity() instanceof SmallFireball
                    && Effects.canAffect(hit.target())) {
                Effects.give(hit, MobEffects.WEAKNESS, values);
            }
        }
    }

    private static final class Gilded implements Behavior {
        @Override
        public void onAssign(Mob mob, Values values) {
            AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
            if (armor != null) {
                armor.addOrReplacePermanentModifier(
                        new AttributeModifier(
                                SlopMobAffixes.id(values.keyword().id()),
                                values.get("armor"),
                                AttributeModifier.Operation.ADD_VALUE));
            }
        }

        @Override
        public void onDeath(Mob mob, DamageSource source, Values values) {
            if (!(mob.getKillCredit() instanceof Player)
                    || AffixedMobs.get(mob).summoned()
                    || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
                return;
            }
            int min = values.whole("gold_ingots_min");
            int max = Math.max(min, values.whole("gold_ingots_max"));
            int count = mob.getRandom().nextIntBetweenInclusive(min, max);
            if (count > 0) {
                mob.spawnAtLocation(new ItemStack(Items.GOLD_INGOT, count));
            }
        }
    }

    private static final class Warband implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            if (!Cooldowns.use(mob, values.keyword().id(), SCAN_TICKS)) {
                return;
            }
            for (Mob ally : Effects.alliesNear(mob, values.get("range"))) {
                if ((ally.getType() == EntityType.PIGLIN
                                || ally.getType() == EntityType.PIGLIN_BRUTE)
                        && !AffixedMobs.get(ally).tier().isMiniboss()) {
                    Effects.give(
                            ally,
                            MobEffects.DAMAGE_BOOST,
                            SCAN_TICKS * 2,
                            values.whole("strength_level"),
                            mob);
                }
            }
        }
    }

    private static final class Hexbound implements Behavior {
        @Override
        public void tick(Mob mob, Values values) {
            if (!Cooldowns.use(mob, values.keyword().id(), SCAN_TICKS)) {
                return;
            }
            for (ServerPlayer player : Effects.playersNear(mob, values.get("range"))) {
                Effects.give(
                        player, MobEffects.WEAKNESS, SCAN_TICKS * 2, values.whole("level"), mob);
            }
        }
    }

    private static final class Legion implements Behavior {
        private static final String SCAN = Keywords.LEGION.id() + ".scan";

        @Override
        public void tick(Mob mob, Values values) {
            String cooldown = values.keyword().id();
            if (!Cooldowns.use(mob, SCAN, SCAN_TICKS) || !Cooldowns.ready(mob, cooldown)) {
                return;
            }
            LivingEntity target = mob.getTarget();
            if (target == null || !Effects.canAffect(target) || !mob.hasLineOfSight(target)) {
                return;
            }
            if (!Summons.call(
                            mob,
                            EntityType.VINDICATOR,
                            values.whole("count"),
                            values.whole("max"),
                            vindicator -> {})
                    .isEmpty()) {
                Cooldowns.start(mob, cooldown, values.ticks("cooldown_seconds"));
                mob.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 1);
            }
        }
    }
}
