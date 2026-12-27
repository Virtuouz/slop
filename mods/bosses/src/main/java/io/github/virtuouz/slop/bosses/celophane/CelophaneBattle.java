package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Whether her fight goes on in the End, for all that depends on it: the way out through the exit
 * portal, the broken island, and that nobody summons a dragon meanwhile.
 *
 * <p>It is asked anew each time and hardly anything of it is remembered, so nothing stays shut
 * after a crash or when she has been removed.
 */
public final class CelophaneBattle {
    // Not longer than such a line stays, and no more often.
    private static final int SAY_TICKS = 60;

    private static final Map<UUID, Long> SAID = new HashMap<>();

    private CelophaneBattle() {}

    static void register() {
        IslandBreaks.keptBy(CelophaneBattle::goesOn);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SAID.clear());
    }

    /**
     * She lives and somebody is in her fight, in whatever body, or it is between two of her lives.
     * Not while she only arrives, nor once the fight is won, lost or called off.
     */
    public static boolean goesOn(ServerLevel end) {
        if (end.dimension() != Level.END) {
            return false;
        }
        if (BetweenLives.of(end).isPaused("celophane")) {
            return true;
        }
        for (Entity entity : ((LargeEntities) end).slop_bosses$large()) {
            if (entity instanceof Boss boss
                    && boss.began() == Bosses.type("celophane")
                    && boss.isAlive()
                    && boss.fight().engaged()) {
                return true;
            }
        }
        return false;
    }

    /** Whether the exit portal lets nobody and nothing through now. Tells a player why. */
    public static boolean blocksExit(ServerLevel level, Entity entity) {
        if (!goesOn(level)) {
            return false;
        }
        if (entity instanceof ServerPlayer player) {
            say(player, "exit");
        }
        return true;
    }

    /**
     * Whether no dragon can be summoned now: its towers would be raised where the ground is
     * missing, and be there twice once it is back.
     */
    public static boolean blocksDragon(ServerLevel level) {
        return goesOn(level) || level.dimension() == Level.END && IslandBreaks.isOpen(level);
    }

    /** A line above the hotbar, at most every few seconds. */
    public static void say(ServerPlayer player, String why) {
        long now = player.serverLevel().getGameTime();
        Long before = SAID.get(player.getUUID());
        if (before == null || now - before >= SAY_TICKS || now < before) {
            SAID.put(player.getUUID(), now);
            player.displayClientMessage(
                    Component.translatable("message.slop_bosses.celophane." + why), true);
        }
    }
}
