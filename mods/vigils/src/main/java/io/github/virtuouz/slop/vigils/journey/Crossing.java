package io.github.virtuouz.slop.vigils.journey;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** The moment in which a traveler goes from one place to another. */
public final class Crossing {
    // How far animals are looked for that are with the traveler, in blocks.
    private static final double COMPANY = 24;

    private Crossing() {}

    /** Whether everything is loaded that is looked at on arriving. Never waits for it. */
    public static boolean isLoaded(ServerLevel level, BlockPos pos) {
        int around = SlopVigils.CONFIG.get().arriveWithin() + 1;
        for (int x = pos.getX() - around >> 4; x <= pos.getX() + around >> 4; x++) {
            for (int z = pos.getZ() - around >> 4; z <= pos.getZ() + around >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null
                        || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Puts them there and begins their rest. The place has to be safe and loaded.
     *
     * @param toward what they look at
     * @return why it came to nothing
     */
    public static Optional<Component> go(
            ServerPlayer player, ServerLevel level, Vec3 at, Vec3 toward) {
        // A safe landing can be several blocks closer to a boss than the fire or host.
        if (BossFights.reaches(level, at)) {
            return Optional.of(Component.translatable("slop_vigils.why.boss_there"));
        }
        leaveBehind(player);
        Vec3 look = toward.subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, at.x, at.y, at.z, yaw, 15);
        if (player.level() != level || player.position().distanceToSqr(at) > 4) {
            // Another mod said no.
            return Optional.of(Component.translatable("slop_vigils.why.held"));
        }
        player.resetFallDistance();
        Journeys.setRest(player, Math.round(SlopVigils.CONFIG.get().restMinutes() * 1200));
        return Optional.empty();
    }

    /** Only the player goes, with what they carry. Their animals wait where they are. */
    private static void leaveBehind(ServerPlayer player) {
        player.ejectPassengers();
        for (Entity entity :
                player.level().getEntities(player, player.getBoundingBox().inflate(COMPANY))) {
            if (entity instanceof Leashable tied && tied.getLeashHolder() == player) {
                // Else the lead would only tear later, wherever its end is then.
                tied.dropLeash(true, true);
            }
            if (entity instanceof TamableAnimal pet && pet.isOwnedBy(player)) {
                pet.setOrderedToSit(true);
            }
        }
    }
}
