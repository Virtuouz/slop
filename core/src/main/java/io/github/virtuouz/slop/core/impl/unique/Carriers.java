package io.github.virtuouz.slop.core.impl.unique;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.unique.Unique.Kind;
import io.github.virtuouz.slop.core.mixin.MobDropAccessor;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/** The occupation supplies the fighter and its AI. Only a piece it fought with can fall. */
final class Carriers {
    private Carriers() {}

    private record Kit(ResourceLocation id, EquipmentSlot slot, boolean used) {
        static final Codec<Kit> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC.fieldOf("id").forGetter(Kit::id),
                                        EquipmentSlot.CODEC.fieldOf("slot").forGetter(Kit::slot),
                                        Codec.BOOL.fieldOf("used").forGetter(Kit::used))
                                .apply(i, Kit::new));

        boolean matches(ItemStack stack) {
            return Gear.identity(stack).named().filter(id::equals).isPresent();
        }
    }

    private static final AttachmentType<Kit> KIT =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_core:carrier"),
                    builder -> builder.persistent(Kit.CODEC));

    static void register() {
        Occupations.CHANGED.register((mob, before, now) -> {
            mob.removeAttached(KIT);
            if (now.isEmpty() || !(mob.level() instanceof ServerLevel level)) return;
            var choices = UniqueDrops.entries(Kind.CARRIER, now.get());
            if (choices.isEmpty()) return;
            var entry = choices.get(mob.getRandom().nextInt(choices.size()));
            entry.make(level, mob.getRandom())
                    .ifPresent(stack -> {
                        EquipmentSlot slot = mob.getEquipmentSlotForItem(stack);
                        // Keep anything the mob picked up, perhaps a player's own gear.
                        if (((MobDropAccessor) mob).slopCore$dropChance(slot) > 1) return;
                        mob.setItemSlot(slot, stack);
                        mob.setDropChance(slot, 0);
                        mob.setAttached(KIT, new Kit(entry.id(), slot, false));
                    });
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (!blocked && taken > 0) hit(source);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            hit(source);
            if (victim instanceof Mob mob && mob.hasAttached(KIT)) drop(mob);
        });
    }

    private static void hit(DamageSource source) {
        if (!(source.getEntity() instanceof Mob mob)) return;
        Kit kit = mob.getAttached(KIT);
        if (kit == null || kit.used || kit.slot.isArmor()) return;
        ItemStack weapon = source.getWeaponItem();
        if (weapon != null && kit.matches(weapon))
            mob.setAttached(KIT, new Kit(kit.id, kit.slot, true));
    }

    private static void drop(Mob mob) {
        Kit kit = mob.removeAttached(KIT);
        if (kit == null
                || !(kit.used || kit.slot.isArmor())
                || !(mob.getKillCredit() instanceof Player player)
                || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        ItemStack stack = mob.getItemBySlot(kit.slot);
        if (!kit.matches(stack) || !Mobs.earnsLoot(player, mob)) return;
        Occupations.of(mob).stream()
                .flatMap(id -> UniqueDrops.entries(Kind.CARRIER, id).stream())
                .filter(entry -> entry.id().equals(kit.id))
                .findFirst()
                .filter(entry -> entry.won(mob.getRandom()))
                .ifPresent(entry -> {
                    mob.setItemSlot(kit.slot, ItemStack.EMPTY);
                    mob.spawnAtLocation(stack);
                });
    }
}
