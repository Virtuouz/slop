package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Called;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Gets whoever would be buried, or would fall, to where they can stand. */
final class Rescue {
    private Rescue() {}

    /**
     * Whoever is stuck in blocks stands on top of them instead, and whoever is in the air now comes
     * down gently.
     */
    static void lift(LivingEntity living) {
        if (!unstick(living)
                && living instanceof ServerPlayer player
                && !player.isFallFlying()
                && !player.getAbilities().flying
                && free(player, player.getBoundingBox().move(0, -1.5, 0))) {
            player.resetFallDistance();
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
        }
    }

    /** False if it isn't stuck. */
    static boolean unstick(LivingEntity living) {
        Entity stuck = living.getRootVehicle();
        if (free(stuck, stuck.getBoundingBox())) {
            return false;
        }
        int top = living.level().getMaxBuildHeight() + 1;
        for (int y = stuck.getBlockY() + 1; y <= top; y++) {
            if (free(stuck, stuck.getBoundingBox().move(0, y - stuck.getY(), 0))) {
                put(living, new Vec3(stuck.getX(), y, stuck.getZ()));
                break;
            }
        }
        return true;
    }

    /** Whether not even crawling would do. */
    static boolean buried(LivingEntity living) {
        return !free(
                living, EntityDimensions.scalable(0.6F, 0.6F).makeBoundingBox(living.position()));
    }

    /** Whether somebody would miss it. Everything else falls with the ground. */
    static boolean cared(Entity entity) {
        if (entity instanceof ItemEntity item) {
            // There is only this one, and without it nobody calls her again.
            return item.getItem().is(SkyShard.item());
        }
        if (!(entity instanceof Mob mob) || mob instanceof Boss || Called.is(mob)) {
            return false;
        }
        return mob instanceof AbstractVillager
                || mob.hasCustomName()
                || mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null
                || mob instanceof AbstractHorse horse && horse.isTamed();
    }

    /** With whatever it rides. */
    static void put(Entity one, Vec3 at) {
        Entity all = one.getRootVehicle();
        all.teleportTo(at.x, at.y, at.z);
        all.setDeltaMovement(Vec3.ZERO);
        all.hurtMarked = true;
        all.resetFallDistance();
        one.resetFallDistance();
    }

    /** Whether nothing holds them up but the ground. */
    static boolean walks(ServerPlayer player) {
        return !player.isSpectator() && !player.getAbilities().flying;
    }

    private static boolean free(Entity entity, AABB box) {
        ServerLevel level = (ServerLevel) entity.level();
        return !level.getBlockCollisions(entity, box.deflate(1.0E-4)).iterator().hasNext();
    }
}
