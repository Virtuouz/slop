package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.mobaffixes.mixin.MobDropAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

/**
 * The Diamond skeleton has no bow: he throws {@link BoneShard}s (#87). Only the plain skeleton:
 * strays, bogged and wither skeletons keep their weapons.
 */
public final class BoneShards {
    /** The name of the throw, as the tier look knows its animation. */
    static final String THROW = "bone_throw";

    private BoneShards() {}

    static void register() {
        // What it turns into has a bow again: a skeleton frozen in powder snow becomes a stray.
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, keepEquipment) -> {
            if (throwsShards(previous)
                    && converted instanceof AbstractSkeleton
                    && converted.getMainHandItem().isEmpty()) {
                converted.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            }
        });
    }

    /** Whether it is a skeleton that fights without a bow. */
    public static boolean throwsShards(Mob mob) {
        return mob.getType() == EntityType.SKELETON
                && AffixedMobs.get(mob).tier() == Tier.DIAMOND
                && !Behaviors.hasOwnMoves(mob);
    }

    /**
     * Takes the bow from one that throws, such as one that just appeared or was saved by an older
     * version, and gives it the goal to throw instead.
     */
    static void disarm(Mob mob) {
        if (!(mob instanceof AbstractSkeleton skeleton) || !throwsShards(mob)) {
            return;
        }
        takeBows(mob);
        skeleton.reassessWeaponGoal();
    }

    static void takeBows(Mob mob) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = mob.getItemInHand(hand);
            if (!(held.getItem() instanceof ProjectileWeaponItem) || !throwsShards(mob)) {
                continue;
            }
            EquipmentSlot slot =
                    hand == InteractionHand.MAIN_HAND
                            ? EquipmentSlot.MAINHAND
                            : EquipmentSlot.OFFHAND;
            // One it picked up is a player's, so it lies at its feet instead of being lost.
            if (((MobDropAccessor) mob).slop_mob_affixes$getDropChance(slot) > 1) {
                mob.spawnAtLocation(held);
            }
            mob.stopUsingItem();
            mob.setItemSlot(slot, ItemStack.EMPTY);
            // Players may have been shown the bow as the mob appeared, before its first tick. The
            // game doesn't notice that it is gone again, so they are told here.
            if (mob.level() instanceof ServerLevel level) {
                level.getChunkSource()
                        .broadcast(
                                mob,
                                new ClientboundSetEquipmentPacket(
                                        mob.getId(), List.of(Pair.of(slot, ItemStack.EMPTY))));
            }
        }
    }
}
