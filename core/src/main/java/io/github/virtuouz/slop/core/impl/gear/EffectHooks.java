package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;

/** What sets effects off. */
public final class EffectHooks {
    /** How ready a swing must be, as for vanilla's critical and sweeping hits. */
    public static final float FULL_SWING = 0.9F;

    /** How far away a player hears that a boss entered its weak state. */
    private static final double EXPOSED_RANGE = 32;

    private EffectHooks() {}

    public static void register() {
        EffectTypes.register();
        GearSettings.register();
        CombatSignals.SWING.register((attacker, heavy) -> ActiveGems.attacked(attacker));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            // One that was saved in flight or in the ground doesn't move yet or any more.
            if ((entity instanceof AbstractArrow || entity instanceof AbstractHurtingProjectile)
                    && !(entity instanceof AbstractArrow arrow
                            && arrow.getWeaponItem() != null
                            && arrow.getWeaponItem().getItem() instanceof DrawnBow)
                    && entity.tickCount == 0
                    && entity.getDeltaMovement().lengthSqr() > 0.01
                    && ((Projectile) entity).getOwner() instanceof ServerPlayer player) {
                ActiveGems.attacked(player);
            }
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player) {
                EffectEngine.fire(EffectTypes.HIT, player, target, damage);
                if (heavy) {
                    EffectEngine.fire(EffectTypes.HEAVY_HIT, player, target, damage);
                }
            }
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player) {
                ActiveGems.hit(player, target, damage);
            }
        });
        CombatSignals.BLOCK.register(
                (defender, source, prevented) -> blocked(EffectTypes.BLOCK, defender, source));
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) ->
                blocked(EffectTypes.PERFECT_BLOCK, defender, source));
        CombatSignals.ROLL.register(
                (player, start, direction) -> EffectEngine.fire(EffectTypes.ROLL, player, null));
        WeakStates.STARTED.register(boss -> {
            if (boss.level() instanceof ServerLevel level) {
                for (ServerPlayer player : level.players()) {
                    if (player.distanceTo(boss) <= EXPOSED_RANGE) {
                        EffectEngine.fire(EffectTypes.TARGET_EXPOSED, player, boss);
                    }
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(EffectHooks::killed);
        CombatSignals.FELLED.register(EffectHooks::killed);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player
                    && taken > 0
                    && source.getEntity() instanceof ServerPlayer other
                    && other != player) {
                Friends.quarrel(player, other);
            }
            if (entity instanceof ServerPlayer player
                    && taken > 0
                    && !source.is(EffectEngine.DAMAGE)) {
                EffectEngine.fire(
                        EffectTypes.HURT,
                        player,
                        source.getEntity() instanceof LivingEntity other && other != player
                                ? other
                                : null);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(Parts.EFFECTS.server(EffectHooks::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            EffectEngine.clear();
            Friends.clear();
        });
    }

    private static void killed(LivingEntity entity, DamageSource source) {
        if (source.getDirectEntity() instanceof ServerPlayer player
                && player != entity
                && !source.is(EffectEngine.DAMAGE)) {
            EffectEngine.fire(EffectTypes.KILL, player, entity);
        }
    }

    /** What an attack on this entity hurts, or null. */
    public static LivingEntity living(Entity target) {
        Entity whole = target instanceof EnderDragonPart part ? part.parentMob : target;
        return whole instanceof LivingEntity living ? living : null;
    }

    /** A vanilla attack that did damage. With the combat engine its signals count instead. */
    public static void vanillaHit(
            ServerPlayer player, LivingEntity target, float strength, float damage) {
        // As the engine does: a hit that armor or resistance swallowed whole is none.
        if (CombatSignals.isActive() || strength <= FULL_SWING || damage <= 0) {
            return;
        }
        EffectEngine.fire(EffectTypes.HIT, player, target, damage);
    }

    private static void blocked(
            net.minecraft.resources.ResourceLocation event,
            LivingEntity defender,
            DamageSource source) {
        if (defender instanceof ServerPlayer player) {
            EffectEngine.fire(
                    event, player, source.getEntity() instanceof LivingEntity other ? other : null);
        }
    }

    private static void tick(MinecraftServer server) {
        Afflictions.tick(server);
        // Once a second is enough, and only the main hand of players is looked at.
        boolean second = server.getTickCount() % 20 == 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            RolledBoosts.tick(player);
            StatReturn.tick(player);
            if (second && player.isAlive()) {
                EffectEngine.fire(EffectTypes.WHILE_HELD, player, null);
            }
        }
    }
}
