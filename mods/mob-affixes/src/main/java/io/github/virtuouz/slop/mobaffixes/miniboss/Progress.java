package io.github.virtuouz.slop.mobaffixes.miniboss;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** How far the server has got, which decides the tiers that can spawn. */
public final class Progress {
    /** Saved on the overworld. */
    private static final AttachmentType<Boolean> NETHER_ENTERED =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("nether_entered"), Codec.BOOL);

    private Progress() {}

    static void register() {
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
                (player, from, to) -> checkNether(to));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> checkNether(handler.player.serverLevel()));
    }

    private static void checkNether(ServerLevel level) {
        if (level.dimension() == Level.NETHER) {
            level.getServer().overworld().setAttached(NETHER_ENTERED, true);
        }
    }

    public static Tier highestTier(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        // The game remembers the dragon itself, so worlds from before this mod count too.
        boolean dragonKilled =
                end != null
                        && end.getDragonFight() != null
                        && end.getDragonFight().hasPreviouslyKilledDragon();
        return SlopMobAffixes.CONFIG
                .get()
                .unlocks()
                .highest(server.overworld().hasAttached(NETHER_ENTERED), dragonKilled);
    }
}
