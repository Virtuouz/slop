package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.function.Consumer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        Behaviors.add(Keywords.WALKING_CATACLYSM, new CataclysmMoves());
        Behaviors.add(Keywords.SILK_TYRANT, new SilkTyrantMoves());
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
}
