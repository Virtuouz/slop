package io.github.virtuouz.slop.mobaffixes.miniboss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;

/** The minibosses that players have killed, newest first. Saved on the overworld. */
public final class KillLog {
    private static final int KEPT = 100;

    /**
     * @param time in milliseconds since 1970
     */
    public record Kill(String player, Component boss, long time) {
        private static final Codec<Kill> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.STRING.fieldOf("player").forGetter(Kill::player),
                                        ComponentSerialization.CODEC
                                                .fieldOf("boss")
                                                .forGetter(Kill::boss),
                                        Codec.LONG.fieldOf("time").forGetter(Kill::time))
                                .apply(i, Kill::new));
    }

    private static final AttachmentType<List<Kill>> KILLS =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("kill_log"), Kill.CODEC.listOf());

    private KillLog() {}

    static void register() {
        // Loading the class registers the attachment, which has to happen before a world loads.
    }

    static void add(MinecraftServer server, String player, Mob boss) {
        List<Kill> kills = new ArrayList<>(all(server));
        kills.addFirst(new Kill(player, boss.getName(), System.currentTimeMillis()));
        server.overworld()
                .setAttached(KILLS, List.copyOf(kills.subList(0, Math.min(KEPT, kills.size()))));
    }

    public static List<Kill> all(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(KILLS, List.of());
    }
}
