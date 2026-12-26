package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Whether her fight goes on in the End, for all that depends on it: the way out through the exit
 * portal, the broken island, and that nobody summons a dragon meanwhile.
 *
 * <p>It is asked anew each time and hardly anything of it is remembered, so nothing stays shut
 * after a crash or when she has been removed.
 */
public final class CelophaneBattle {
    /** The longest pause between two of her lives. */
    public static final int LONGEST_PAUSE = 20 * 60 * 5;

    // Not longer than such a line stays, and no more often.
    private static final int SAY_TICKS = 60;

    private static final Map<UUID, Long> SAID = new HashMap<>();

    private CelophaneBattle() {}

    static void register() {
        IslandBreaks.keptBy(CelophaneBattle::goesOn);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SAID.clear());
    }

    /**
     * She lives and somebody is in her fight, or {@link #pause} said that she isn't done. Not while
     * she only arrives, nor once she has given up because nobody was left.
     */
    public static boolean goesOn(ServerLevel end) {
        if (end.dimension() != Level.END) {
            return false;
        }
        if (Pause.get(end).until > end.getGameTime()) {
            return true;
        }
        for (Entity entity : ((LargeEntities) end).slop_bosses$large()) {
            if (entity instanceof Boss boss
                    && boss.behavior() instanceof CelophaneFight
                    && boss.isAlive()
                    && boss.fight().engaged()) {
                return true;
            }
        }
        return false;
    }

    /**
     * She seems dead, but her fight goes on. For the time between two of her lives; it is saved,
     * and ends by itself. Call it with 0 if she won't come back after all.
     *
     * @param ticks how long at most, up to {@link #LONGEST_PAUSE}
     */
    public static void pause(ServerLevel end, int ticks) {
        Pause pause = Pause.get(end);
        pause.until = end.getGameTime() + Math.clamp(ticks, 0, LONGEST_PAUSE);
        pause.setDirty();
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

    private static final class Pause extends SavedData {
        private static final String NAME = "slop_bosses_celophane_pause";

        long until;

        static Pause get(ServerLevel end) {
            return end.getDataStorage()
                    .computeIfAbsent(
                            new SavedData.Factory<>(
                                    Pause::new,
                                    (tag, registries) -> {
                                        Pause pause = new Pause();
                                        pause.until = tag.getLong("until");
                                        return pause;
                                    },
                                    null),
                            NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLong("until", until);
            return tag;
        }
    }
}
