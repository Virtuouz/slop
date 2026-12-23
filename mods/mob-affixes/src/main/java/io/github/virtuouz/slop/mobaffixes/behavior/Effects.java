package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Small things many keywords need. */
public final class Effects {
    private Effects() {}

    /**
     * Gives an effect. Giving it again refreshes the time and never raises the level.
     *
     * @param level as players see it, so 1 is level I. 0 gives nothing.
     */
    public static void give(
            LivingEntity target, Holder<MobEffect> effect, int ticks, int level, Entity from) {
        if (ticks > 0 && level > 0) {
            target.addEffect(new MobEffectInstance(effect, ticks, level - 1), from);
        }
    }

    /** Gives an effect using the keyword's "seconds" and "level" values. */
    public static void give(Hit hit, Holder<MobEffect> effect, Values values) {
        give(hit.target(), effect, values.ticks("seconds"), values.whole("level"), hit.mob());
    }

    /** Alive, not an armor stand, and not a player in creative or spectator mode. */
    public static boolean canAffect(Entity entity) {
        return entity instanceof LivingEntity
                && entity.isAlive()
                && !(entity instanceof ArmorStand)
                && !(entity instanceof Player player
                        && (player.isCreative() || player.isSpectator()));
    }

    /** Players a mob may affect: alive, and not in creative or spectator mode. */
    public static List<ServerPlayer> playersNear(Entity center, double range) {
        return center.level()
                .getEntitiesOfClass(
                        ServerPlayer.class,
                        center.getBoundingBox().inflate(range),
                        player ->
                                player.isAlive()
                                        && !player.isCreative()
                                        && !player.isSpectator()
                                        && player.distanceToSqr(center) <= range * range);
    }

    /** Other hostile mobs around it. */
    public static List<Mob> alliesNear(Mob mob, double range) {
        return mob.level()
                .getEntitiesOfClass(
                        Mob.class,
                        mob.getBoundingBox().inflate(range),
                        other ->
                                other != mob
                                        && other.isAlive()
                                        && other instanceof Enemy
                                        && other.distanceToSqr(mob) <= range * range);
    }
}
