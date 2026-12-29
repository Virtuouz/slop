package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.InCombat;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Graves;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * When Sorrow comes and goes. It comes to where a player wakes after a death, once they are there
 * and nobody fights. Nothing of this is saved: what is for sale is in the graves, and whoever joins
 * again is expected again.
 */
final class Visits {
    // Not while their game still shows how the world loads.
    private static final int SOON = 5;
    private static final int AGAIN = 5;
    // How often no room was found before the player hears of it.
    private static final int TRIES = 3;

    private static final double THERE = 48;
    private static final double FIGHT = 32;
    // Players who wake this near to each other share one.
    private static final double SHARED = 24;

    /** A player with something to buy back. */
    private static final class Guest {
        /** Seconds of their time that it still waits. */
        int left;

        /** Seconds until it is tried again. */
        int wait = SOON;

        int failed;
        @Nullable Sorrow sorrow;
    }

    private static final Map<UUID, Guest> GUESTS = new HashMap<>();
    private static final Set<Sorrow> HERE = new HashSet<>();

    private Visits() {}

    static void forget() {
        GUESTS.clear();
        HERE.clear();
    }

    /** They died, joined or a grave of theirs was saved. */
    static void expect(ServerPlayer player) {
        int seconds = (int) Math.ceil(SlopGraves.CONFIG.get().merchant().minutes() * 60);
        if (seconds > 0 && hasSaved(player)) {
            Guest guest = GUESTS.computeIfAbsent(player.getUUID(), id -> new Guest());
            guest.left = seconds;
            // They may wake somewhere else now.
            if (guest.sorrow != null && !isAt(guest.sorrow, wakes(player))) {
                guest.sorrow = null;
                guest.wait = SOON;
            }
        }
    }

    private static boolean isAt(Sorrow sorrow, GlobalPos place) {
        return !sorrow.isRemoved()
                && !sorrow.isLeaving()
                && sorrow.level().dimension() == place.dimension()
                && sorrow.position().closerThan(Vec3.atBottomCenterOf(place.pos()), SHARED);
    }

    private static boolean hasSaved(ServerPlayer player) {
        return !Graves.saved(player.server, player.getUUID()).isEmpty();
    }

    @Nullable
    static Sorrow of(ServerPlayer player) {
        Guest guest = GUESTS.get(player.getUUID());
        return guest == null ? null : guest.sorrow;
    }

    static boolean isExpected(ServerPlayer player) {
        return GUESTS.containsKey(player.getUUID());
    }

    /** Once a second. */
    static void look(MinecraftServer server) {
        for (Sorrow sorrow : HERE) {
            // It doesn't stay for a boss or the blood moon, and comes back once that is over.
            if (!sorrow.isRemoved()
                    && isDreadful((ServerLevel) sorrow.level(), sorrow.position())) {
                sorrow.leave();
            }
        }
        GUESTS.entrySet()
                .removeIf(entry -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    return player == null || !hasSaved(player) || !look(player, entry.getValue());
                });
        HERE.removeIf(sorrow -> {
            if (!sorrow.isRemoved()
                    && !sorrow.isLeaving()
                    && !Deals.isBusy(sorrow)
                    && GUESTS.values().stream().noneMatch(guest -> guest.sorrow == sorrow)) {
                sorrow.leave();
            }
            return sorrow.isRemoved() || sorrow.isLeaving();
        });
    }

    /**
     * @return whether it still waits for them
     */
    private static boolean look(ServerPlayer player, Guest guest) {
        if (guest.sorrow != null) {
            // It also vanishes when nobody is near enough to keep its area loaded.
            if (guest.sorrow.isRemoved() || guest.sorrow.isLeaving()) {
                guest.sorrow = null;
                guest.wait = AGAIN;
                return true;
            }
            return Deals.isCustomer(player) || --guest.left > 0;
        }
        if (--guest.wait <= 0) {
            guest.wait = AGAIN;
            come(player, guest);
        }
        return true;
    }

    private static void come(ServerPlayer player, Guest guest) {
        GlobalPos wakes = wakes(player);
        ServerLevel level = player.serverLevel();
        BlockPos at = wakes.pos();
        if (wakes.dimension() != level.dimension()
                || !player.isAlive()
                || player.isSpectator()
                || Held.is(player)
                || !player.position().closerThan(Vec3.atBottomCenterOf(at), THERE)
                || !level.isPositionEntityTicking(at)
                || !isCalm(level, player, at)) {
            return;
        }
        for (Sorrow other : HERE) {
            if (isAt(other, wakes)) {
                guest.sorrow = other;
                greet(player, other);
                return;
            }
        }
        Stand stand = Stand.find(level, at);
        // The fight may be where it would stand.
        if (stand != null && isDreadful(level, stand.pos())) {
            return;
        }
        Sorrow sorrow =
                stand == null ? null : Sorrow.come(level, stand.pos(), stand.yaw(), Deals::use);
        if (sorrow == null) {
            if (++guest.failed == TRIES) {
                player.sendSystemMessage(
                        Words.text(
                                        "message.slop_graves.no_room",
                                        "Something wants to come to where you wake, but finds no"
                                                + " open, level ground there.")
                                .withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        HERE.add(sorrow);
        guest.sorrow = sorrow;
        guest.failed = 0;
        level.playSound(
                null,
                stand.pos().x,
                stand.pos().y,
                stand.pos().z,
                SoundEvents.HORSE_BREATHE,
                SoundSource.NEUTRAL,
                1,
                0.6F);
        greet(player, sorrow);
    }

    /** Says where it is, as it may stand behind the house. */
    private static void greet(ServerPlayer player, Sorrow sorrow) {
        Vec3 way = sorrow.position().subtract(player.position());
        Direction side = Direction.getNearest(way.x, 0, way.z);
        player.sendSystemMessage(
                Words.text(
                                "message.slop_graves.came",
                                "Hooves, and nobody riding. It has what your grave held. %s blocks"
                                        + " to the %s.",
                                Math.max(1, Math.round(way.horizontalDistance())),
                                Words.text(
                                        "direction.slop_graves." + side.getName(), side.getName()))
                        .withStyle(ChatFormatting.GOLD));
    }

    /** Their bed, their campfire or the like, else where the world begins. */
    private static GlobalPos wakes(ServerPlayer player) {
        BlockPos own = player.getRespawnPosition();
        if (own != null) {
            return GlobalPos.of(player.getRespawnDimension(), own);
        }
        ServerLevel first = player.server.overworld();
        BlockPos spawn = first.getSharedSpawnPos();
        return GlobalPos.of(
                Level.OVERWORLD,
                first.isLoaded(spawn)
                        ? first.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn)
                        : spawn);
    }

    private static boolean isDreadful(ServerLevel level, Vec3 pos) {
        BlockPos at = BlockPos.containing(pos);
        return WorldEvents.runningAt(level, WorldEvents.BLOOD_MOON, at)
                || BossFights.reaches(level, pos)
                || level.isRaided(at);
    }

    private static boolean isCalm(ServerLevel level, ServerPlayer player, BlockPos at) {
        Vec3 pos = Vec3.atBottomCenterOf(at);
        int calm = (int) Math.round(SlopGraves.CONFIG.get().merchant().calmSeconds() * 20);
        List<ServerPlayer> near =
                level.getPlayers(one -> one == player || one.position().closerThan(pos, FIGHT));
        return !isDreadful(level, pos)
                && near.stream()
                        .noneMatch(one ->
                                calm > 0 && InCombat.within(one, calm) || BossFights.includes(one))
                && level.getEntitiesOfClass(
                                Mob.class,
                                AABB.ofSize(pos, 2 * FIGHT, FIGHT, 2 * FIGHT),
                                mob -> mob.isAlive() && mob.getTarget() instanceof Player)
                        .isEmpty();
    }
}
