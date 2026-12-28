package io.github.virtuouz.slop.magic.impl.cast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The time until a spell can be cast again. It belongs to the player and the spell, whatever they
 * hold, and is saved with the player: death, leaving the game and a restart don't end it. It goes
 * on while the player is away, but not while the server is.
 */
public final class Cooldowns {
    /**
     * @param until the world's age at which the spell is ready
     * @param ticks how long that takes in all
     */
    public record Cooldown(long until, int ticks) {
        static final Codec<Cooldown> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.LONG.fieldOf("until").forGetter(Cooldown::until),
                                        Codec.INT.fieldOf("ticks").forGetter(Cooldown::ticks))
                                .apply(i, Cooldown::new));

        /** Never more than all of it, even in another world that is younger. */
        int left(long now) {
            return Math.clamp(until - now, 0, Math.max(0, ticks));
        }
    }

    // By name and not by what a data pack has now, so that a spell that is gone does no harm.
    private static AttachmentType<Map<ResourceLocation, Cooldown>> cooldowns;

    private Cooldowns() {}

    static void register() {
        cooldowns =
                AttachmentRegistry.create(
                        SlopMagic.id("cooldowns"),
                        builder ->
                                builder.persistent(
                                                Codec.unboundedMap(
                                                        ResourceLocation.CODEC, Cooldown.CODEC))
                                        .copyOnDeath());
    }

    private static long now(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    private static Map<ResourceLocation, Cooldown> all(ServerPlayer player) {
        return player.getAttachedOrElse(cooldowns, Map.of());
    }

    /** How many ticks are left, 0 if none. */
    public static int left(ServerPlayer player, ResourceLocation spell) {
        Cooldown cooldown = all(player).get(spell);
        return cooldown == null ? 0 : cooldown.left(now(player));
    }

    /** The one that runs, if any. */
    public static Optional<Cooldown> running(ServerPlayer player, ResourceLocation spell) {
        return left(player, spell) > 0 ? Optional.of(all(player).get(spell)) : Optional.empty();
    }

    /** Starts one. A longer one that still runs stays. */
    static void start(ServerPlayer player, ResourceLocation spell, int ticks) {
        if (ticks > left(player, spell)) {
            set(player, spell, ticks);
        }
        send(player);
    }

    /** Ends one sooner, such as after a kill. */
    public static void shorten(ServerPlayer player, ResourceLocation spell, int ticks) {
        if (ticks < left(player, spell)) {
            set(player, spell, ticks);
            send(player);
        }
    }

    public static void end(ServerPlayer player) {
        player.removeAttached(cooldowns);
        send(player);
    }

    private static void set(ServerPlayer player, ResourceLocation spell, int ticks) {
        long now = now(player);
        Map<ResourceLocation, Cooldown> next = new HashMap<>(all(player));
        next.values().removeIf(cooldown -> cooldown.left(now) == 0);
        next.put(spell, new Cooldown(now + ticks, ticks));
        player.setAttached(cooldowns, Map.copyOf(next));
    }

    /** Tells the player's game about all that run. */
    static void send(ServerPlayer player) {
        long now = now(player);
        List<Messages.Cooldown> running = new ArrayList<>();
        all(player)
                .forEach((spell, cooldown) -> {
                    int left = cooldown.left(now);
                    if (left > 0) {
                        running.add(new Messages.Cooldown(spell, left, cooldown.ticks()));
                    }
                });
        Messages.send(player, new Messages.Cooldowns(running));
    }
}
