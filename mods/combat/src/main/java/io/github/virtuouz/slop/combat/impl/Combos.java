package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Tells of the end of each light combo, once, as {@link CombatSignals#COMBO} says it. Swings and
 * moves count for themselves when a combo is full. Each combo has an object of theirs that stands
 * for it, so that neither ends one of the other's.
 */
public final class Combos {
    private static final class Combo {
        final Object of;
        @Nullable LivingEntity last;

        Combo(Object of) {
            this.of = of;
        }
    }

    private static final Map<UUID, Combo> RUNNING = new HashMap<>();

    private Combos() {}

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> RUNNING.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> RUNNING.clear());
    }

    /** The first click of a combo. Whatever ran before is broken. */
    public static void begins(ServerPlayer player, Object of) {
        breaks(player);
        RUNNING.put(player.getUUID(), new Combo(of));
    }

    /** A light attack hit an enemy. After a break this begins what is left of the combo. */
    public static void hits(ServerPlayer player, Object of, LivingEntity enemy) {
        Combo combo = RUNNING.get(player.getUUID());
        if (combo == null || combo.of != of) {
            begins(player, of);
            combo = RUNNING.get(player.getUUID());
        }
        combo.last = enemy;
    }

    /** It is over, if it still ran. */
    public static void over(ServerPlayer player, @Nullable Object of, boolean full) {
        Combo combo = RUNNING.get(player.getUUID());
        if (combo != null && combo.of == of) {
            RUNNING.remove(player.getUUID());
            CombatSignals.COMBO.invoker().onCombo(player, combo.last, full);
        }
    }

    /** Breaks whatever runs, such as for a heavy attack. */
    public static void breaks(ServerPlayer player) {
        Combo combo = RUNNING.get(player.getUUID());
        if (combo != null) {
            over(player, combo.of, false);
        }
    }
}
