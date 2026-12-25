package io.github.virtuouz.slop.weapons.impl.effect;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.weapons.impl.Parts;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;

/** What sets effects off. */
public final class EffectHooks {
    /** How ready a swing must be, as for vanilla's critical and sweeping hits. */
    private static final float FULL_SWING = 0.9F;

    /** How far away a player hears that a boss entered its weak state. */
    private static final double EXPOSED_RANGE = 32;

    private EffectHooks() {}

    public static void register() {
        EffectTypes.register();
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player) {
                EffectEngine.fire(EffectTypes.HIT, player, target, damage);
                if (heavy) {
                    EffectEngine.fire(EffectTypes.HEAVY_HIT, player, target, damage);
                }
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
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getDirectEntity() instanceof ServerPlayer player
                    && player != entity
                    && !source.is(EffectEngine.DAMAGE)) {
                EffectEngine.fire(EffectTypes.KILL, player, entity);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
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
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> EffectEngine.clear());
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
        // Gems first: the hit counts for them even if an effect then kills.
        Gems.hit(player, target, damage);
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
