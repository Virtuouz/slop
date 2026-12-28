package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.mixin.PlayerListInvoker;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/**
 * Players and graves are saved in different files, and a crash can fall between two writes. So each
 * time items go from a player into a grave or back, it gets the next number. The grave's file names
 * it, and the player's own file says how far it has come. On joining the two are compared: a move
 * that the player's file doesn't know never happened, and is taken back.
 */
final class Moves {
    private static final AttachmentType<Long> DONE =
            AttachmentRegistry.create(
                    SlopGraves.id("moves"),
                    builder -> builder.persistent(Codec.LONG).copyOnDeath());

    private Moves() {}

    static void register() {}

    /** As if the player had been saved without this mod. For tests. */
    static void forget(ServerPlayer player) {
        player.removeAttached(DONE);
    }

    @Nullable
    static Long done(ServerPlayer player) {
        return player.getAttached(DONE);
    }

    static long next(ServerPlayer player) {
        return player.getAttachedOrElse(DONE, 0L) + 1;
    }

    static void set(ServerPlayer player, long move) {
        player.setAttached(DONE, move);
    }

    /** Saves the player at once instead of at the next autosave. */
    static void save(ServerPlayer player) {
        var list = player.server.getPlayerList();
        ServerPlayer present = list.getPlayer(player.getUUID());
        if (present == null || present == player) {
            ((PlayerListInvoker) list).slopGraves$save(player);
        }
    }

    /**
     * When the file was written that a player just joined with, in milliseconds. Without one they
     * have nothing that could be in a grave as well, so then it is as late as can be.
     */
    static long savedAt(ServerPlayer player) {
        Path file =
                player.server
                        .getWorldPath(LevelResource.PLAYER_DATA_DIR)
                        .resolve(player.getStringUUID() + ".dat");
        try {
            return Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : Long.MAX_VALUE;
        } catch (IOException e) {
            SlopGraves.LOGGER.warn("The time of {} can't be read", file, e);
            return Long.MAX_VALUE;
        }
    }

    /**
     * Whether {@link #save} was enough. The host of a singleplayer world is loaded from level.dat,
     * which is only written with the world.
     */
    static boolean ownFileCounts(ServerPlayer player) {
        return !player.server.isSingleplayerOwner(player.getGameProfile());
    }
}
