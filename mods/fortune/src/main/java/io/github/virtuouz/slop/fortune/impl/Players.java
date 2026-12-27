package io.github.virtuouz.slop.fortune.impl;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.fortune.SharedPlace;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How well players are equipped, and who is together. */
public final class Players {
    /**
     * The score a player is taken at, saved with them. It isn't kept through a death: whoever lost
     * everything starts from what they have left, and has their old score back the moment they put
     * their gear on again.
     */
    private static final AttachmentType<Double> KEPT =
            AttachmentRegistry.createPersistent(SlopFortune.id("score"), Codec.DOUBLE);

    /** Looked up once a second, so that a spawning mob never searches for structures. */
    private static final Map<UUID, SharedPlace> PLACES = new HashMap<>();

    private static final int PAUSE = 20;
    private static final int SLOTS = 4;
    // e^-3 is a twentieth: so little of the difference is left after the time in the config.
    private static final double FALL = 3;

    private Players() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if ((server.getTickCount() + player.getId()) % PAUSE == 0) {
                    update(player, PAUSE);
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> PLACES.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLACES.clear());
    }

    /** Whether loot and mobs go by this player. */
    static boolean counts(ServerPlayer player) {
        return player.isAlive() && player.gameMode.isSurvival();
    }

    /**
     * Rises at once and falls slowly.
     *
     * @param ticks how long the player has played since the last time
     */
    static void update(ServerPlayer player, int ticks) {
        if (!counts(player)) {
            return;
        }
        double now = worn(player);
        double kept = player.getAttachedOrElse(KEPT, now);
        double minutes = SlopFortune.CONFIG.get().fallMinutes();
        double left = minutes <= 0 ? 0 : Math.exp(-FALL * ticks / (minutes * 60 * 20));
        player.setAttached(KEPT, kept <= now ? now : now + (kept - now) * left);

        BlockPos pos = player.blockPosition();
        SharedPlace before = PLACES.get(player.getUUID());
        if (before == null || !isIn(before, player.serverLevel(), pos)) {
            SharedPlace.at(player.serverLevel(), pos)
                    .ifPresentOrElse(
                            place -> PLACES.put(player.getUUID(), place),
                            () -> PLACES.remove(player.getUUID()));
        }
    }

    // Worlds may have the same place at the same spot, so the structure has to be there as well.
    private static boolean isIn(SharedPlace place, ServerLevel level, BlockPos pos) {
        return place.bounds().isInside(pos)
                && level.structureManager().getAllStructuresAt(pos).containsKey(place.structure());
    }

    /** What the player is taken at. */
    static double score(ServerPlayer player) {
        return player.hasAttached(KEPT) ? player.getAttachedOrThrow(KEPT) : worn(player);
    }

    static Optional<SharedPlace> place(ServerPlayer player) {
        return Optional.ofNullable(PLACES.get(player.getUUID()));
    }

    /** What the player has right now: the best weapon at hand, and the armor on the body. */
    static double worn(ServerPlayer player) {
        FortuneConfig config = SlopFortune.CONFIG.get();
        double armor = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                armor +=
                        Math.max(
                                config.emptySlot(),
                                Worth.of(player.getItemBySlot(slot), player.registryAccess())
                                        .orElse(0));
            }
        }
        double weapon = weapon(player, player.getOffhandItem());
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            weapon = Math.max(weapon, weapon(player, player.getInventory().getItem(slot)));
        }
        weapon = Math.max(config.emptySlot(), weapon);
        double share = config.weaponPercent() / 100;
        return share * weapon + (1 - share) * armor / SLOTS;
    }

    private static double weapon(ServerPlayer player, ItemStack stack) {
        return Worth.isHeld(stack) ? Worth.of(stack, player.registryAccess()).orElse(0) : 0;
    }

    /** Everybody who belongs together there, or nobody. */
    static List<ServerPlayer> group(ServerLevel level, Vec3 at, @Nullable ServerPlayer opener) {
        List<ServerPlayer> all = level.players().stream().filter(Players::counts).toList();
        if (opener != null && counts(opener) && opener.serverLevel() == level) {
            return around(all, opener);
        }
        // Whoever is in the place itself comes before somebody closer outside of it.
        BlockPos pos = BlockPos.containing(at);
        for (ServerPlayer player : all) {
            if (place(player).filter(place -> place.bounds().isInside(pos)).isPresent()) {
                return around(all, player);
            }
        }
        double far = SlopFortune.CONFIG.get().farBlocks();
        ServerPlayer nearest = null;
        double least = far * far;
        for (ServerPlayer player : all) {
            double distance = player.distanceToSqr(at);
            if (distance <= least) {
                nearest = player;
                least = distance;
            }
        }
        return nearest == null ? List.of() : around(all, nearest);
    }

    private static List<ServerPlayer> around(List<ServerPlayer> all, ServerPlayer one) {
        Optional<SharedPlace> place = place(one);
        double near = SlopFortune.CONFIG.get().nearbyBlocks();
        return all.stream()
                .filter(player ->
                        player == one
                                || (place.isPresent()
                                        ? place(player).filter(place.get()::is).isPresent()
                                        : player.distanceToSqr(one) <= near * near))
                .toList();
    }

    /** The average, or empty for nobody. */
    static OptionalDouble average(List<ServerPlayer> group) {
        return group.stream().mapToDouble(Players::score).average();
    }
}
