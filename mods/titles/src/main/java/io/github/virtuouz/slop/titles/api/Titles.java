package io.github.virtuouz.slop.titles.api;

import io.github.virtuouz.slop.titles.impl.ServerTitles;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Titles from a server. Players without the mod get the game's own titles instead. To keep Slop
 * Titles optional, call this from a class that is only loaded if the mod is there.
 *
 * <p>For what only a player's own game shows there is {@code client.api.ClientTitles}.
 */
public final class Titles {
    private Titles() {}

    /** Whether this player's game has the mod. */
    public static boolean installed(ServerPlayer player) {
        return ServerTitles.installed(player);
    }

    /** Shows a card. Whether at once, later or not at all is decided by its importance. */
    public static void show(ServerPlayer player, TitleCard card) {
        ServerTitles.show(player, card);
    }

    /**
     * Shows a card of a data pack, {@code data/<namespace>/titles/card/}.
     *
     * @return whether there is one with this ID
     */
    public static boolean show(ServerPlayer player, ResourceLocation card) {
        return ServerTitles.show(player, card);
    }

    /** Adds a kind of trigger, so that data packs can write triggers for it. */
    public static void registerKind(ResourceLocation kind) {
        ServerTitles.registerKind(kind);
    }

    /**
     * Something of a registered kind has happened to this player. Shows the card of the trigger
     * that fits best, if there is any.
     *
     * @param subject what it was, which triggers name under {@code of}
     * @param name for cards without a name of their own
     * @param hasTag whether the subject is in a tag, for triggers that name one
     */
    public static void moment(
            ServerPlayer player,
            ResourceLocation kind,
            ResourceLocation subject,
            Component name,
            Predicate<ResourceLocation> hasTag) {
        ServerTitles.moment(player, kind, subject, name, hasTag);
    }

    /**
     * Tells players' games more about a boss bar, now and when others join it. Call it again when
     * something changes; the same again costs nothing.
     */
    public static void describe(ServerBossEvent bar, BarInfo info) {
        ServerTitles.describe(bar, info);
    }
}
