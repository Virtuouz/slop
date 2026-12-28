package io.github.virtuouz.slop.events;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Whose skin the Borrowed Face may wear. A player's own no counts before the server's yes. */
final class Faces {
    static final ResourceLocation KEEPS = SlopEvents.id("keeps_face");
    // One of the game's own skins, for when nobody lends theirs.
    private static final GameProfile STRANGER = new GameProfile(new UUID(0x226, 0x226), "Stranger");

    private Faces() {}

    static boolean lends(MinecraftServer server, UUID player) {
        return !Facts.player(server, player).happened(KEEPS);
    }

    static void keep(MinecraftServer server, UUID player, boolean keep) {
        Facts.player(server, player).set(KEEPS, keep ? 1 : 0);
    }

    /** Somebody else who is online, or the player's own. */
    static GameProfile pick(ServerPlayer anchor) {
        var server = anchor.serverLevel().getServer();
        if (!SlopEvents.CONFIG.get().faces()) return STRANGER;
        var others = new ArrayList<ServerPlayer>(server.getPlayerList().getPlayers());
        others.removeIf(player -> player == anchor || !lends(server, player.getUUID()));
        if (!others.isEmpty())
            return others.get(anchor.getRandom().nextInt(others.size())).getGameProfile();
        return lends(server, anchor.getUUID()) ? anchor.getGameProfile() : STRANGER;
    }
}
