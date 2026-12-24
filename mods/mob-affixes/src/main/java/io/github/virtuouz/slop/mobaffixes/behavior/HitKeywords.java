package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** Universal keywords that do something to whatever the mob hits. */
final class HitKeywords {
    private HitKeywords() {}

    static void register() {
        Behaviors.add(Keywords.VENOMOUS, debuff(MobEffects.POISON));
        Behaviors.add(Keywords.FROSTBOUND, debuff(MobEffects.MOVEMENT_SLOWDOWN));
        Behaviors.add(Keywords.ENFEEBLING, debuff(MobEffects.WEAKNESS));
        Behaviors.add(Keywords.WITHERING, debuff(MobEffects.WITHER));
        Behaviors.add(Keywords.LEVITATION, new Levitation());
        Behaviors.add(Keywords.LEECH, new Leech());
        Behaviors.add(Keywords.CORROSIVE, new Corrosive());
        Behaviors.add(Keywords.RUIN, new Ruin());
    }

    /** Gives an effect on every hit that isn't blocked, from the "seconds" and "level" values. */
    static Behavior debuff(Holder<MobEffect> effect) {
        return new Behavior() {
            @Override
            public void onHit(Hit hit, Values values) {
                if (!hit.blocked() && Effects.canAffect(hit.target())) {
                    Effects.give(hit, effect, values);
                }
            }
        };
    }

    /**
     * Damages the item unless the target had durability damage from this keyword a moment ago. The
     * timer is on the target, so several mobs share it.
     */
    private static void wear(
            LivingEntity target, ItemStack item, EquipmentSlot slot, Values values) {
        if (item.isDamageableItem()
                && Cooldowns.use(
                        target, values.keyword().id(), values.ticks("player_cooldown_seconds"))) {
            item.hurtAndBreak(values.whole("durability_damage"), target, slot);
        }
    }

    private static final class Levitation implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            if (!hit.blocked()
                    && Effects.canAffect(hit.target())
                    && Cooldowns.use(
                            hit.mob(), values.keyword().id(), values.ticks("cooldown_seconds"))) {
                Effects.give(hit, MobEffects.LEVITATION, values);
            }
        }
    }

    private static final class Leech implements Behavior {
        private static final String HEALING = Keywords.LEECH.id() + ".healing";
        private static final String NEXT_HEAL = Keywords.LEECH.id() + ".next_heal";

        @Override
        public void onHit(Hit hit, Values values) {
            if (hit.blocked() || !Effects.canAffect(hit.target())) {
                return;
            }
            Effects.give(hit, MobEffects.HUNGER, values);

            Mob mob = hit.mob();
            int ticks = values.ticks("regeneration_seconds");
            int level = values.whole("regeneration_level");
            if (ticks <= 0 || level <= 0) {
                return;
            }
            if (mob.canBeAffected(
                    new MobEffectInstance(MobEffects.REGENERATION, ticks, level - 1))) {
                Effects.give(mob, MobEffects.REGENERATION, ticks, level, mob);
            } else {
                // Undead can't have Regeneration, so tick() heals them at the same rate.
                if (Cooldowns.ready(mob, HEALING)) {
                    Cooldowns.start(mob, NEXT_HEAL, healInterval(level));
                }
                Cooldowns.start(mob, HEALING, ticks + 1);
            }
        }

        @Override
        public void tick(Mob mob, Values values) {
            if (!Cooldowns.ready(mob, HEALING) && Cooldowns.ready(mob, NEXT_HEAL)) {
                mob.heal(Fight.flatHeal(mob, 1));
                Cooldowns.start(mob, NEXT_HEAL, healInterval(values.whole("regeneration_level")));
            }
        }

        /** Vanilla Regeneration heals 1 HP this often. */
        private static int healInterval(int level) {
            return Math.max(1, 50 >> (level - 1));
        }
    }

    private static final class Corrosive implements Behavior {
        private static final List<EquipmentSlot> ARMOR =
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET);

        @Override
        public void onHit(Hit hit, Values values) {
            LivingEntity target = hit.target();
            if (hit.blocked() || !Effects.canAffect(target)) {
                return;
            }
            List<EquipmentSlot> worn = new ArrayList<>();
            for (EquipmentSlot slot : ARMOR) {
                ItemStack item = target.getItemBySlot(slot);
                if (item.getItem() instanceof ArmorItem && item.isDamageableItem()) {
                    worn.add(slot);
                }
            }
            if (!worn.isEmpty()) {
                EquipmentSlot slot = worn.get(hit.mob().getRandom().nextInt(worn.size()));
                wear(target, target.getItemBySlot(slot), slot, values);
            }
        }
    }

    private static final class Ruin implements Behavior {
        @Override
        public void onHit(Hit hit, Values values) {
            LivingEntity target = hit.target();
            if (!Effects.canAffect(target)) {
                return;
            }
            if (hit.blocked()) {
                // Empty if the hit itself broke the shield.
                wear(
                        target,
                        target.getUseItem(),
                        LivingEntity.getSlotForHand(target.getUsedItemHand()),
                        values);
            } else {
                wear(target, target.getMainHandItem(), EquipmentSlot.MAINHAND, values);
            }
        }
    }
}
