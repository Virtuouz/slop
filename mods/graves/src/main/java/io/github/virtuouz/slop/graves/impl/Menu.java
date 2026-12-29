package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.impl.MenuMessages.Again;
import io.github.virtuouz.slop.graves.impl.MenuMessages.Ask;
import io.github.virtuouz.slop.graves.impl.MenuMessages.Entry;
import io.github.virtuouz.slop.graves.impl.MenuMessages.Listing;
import io.github.virtuouz.slop.graves.impl.MenuMessages.Note;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server's side of the menu of deaths. A player only ever hears of their own graves, and what
 * comes too soon after the last wish is dropped before anything is looked up.
 */
public final class Menu {
    /** Ticks between two wishes of one kind. */
    static final int GAP = 10;

    private static final Map<UUID, Integer> ASKED = new HashMap<>();
    private static final Map<UUID, Integer> WANTED = new HashMap<>();

    private Menu() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Ask.TYPE, Ask.CODEC);
        PayloadTypeRegistry.playC2S().register(Again.TYPE, Again.CODEC);
        PayloadTypeRegistry.playS2C().register(Listing.TYPE, Listing.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Ask.TYPE, (message, context) -> ask(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(
                Again.TYPE, (message, context) -> again(context.player(), message.grave()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ASKED.remove(handler.player.getUUID());
            WANTED.remove(handler.player.getUUID());
        });
    }

    static void ask(ServerPlayer player) {
        if (soon(ASKED, player)) {
            return;
        }
        send(player, Note.NONE);
    }

    static void again(ServerPlayer player, UUID grave) {
        if (soon(WANTED, player)) {
            return;
        }
        send(player, compass(player, grave));
    }

    /** A compass for one of the player's own graves that stands in the world. */
    static Note compass(ServerPlayer player, UUID grave) {
        if (!Graves.compass(player, grave)) {
            return Note.REFUSED;
        }
        return Compasses.has(player, grave) ? Note.GIVEN : Note.WAITS;
    }

    /** Whether this wish comes too soon. Commands ask here too. */
    static boolean compassTooSoon(ServerPlayer player) {
        return soon(WANTED, player);
    }

    private static boolean soon(Map<UUID, Integer> last, ServerPlayer player) {
        int now = player.server.getTickCount();
        Integer before = last.get(player.getUUID());
        // The count starts again with each server.
        if (before != null && now >= before && now - before < GAP) {
            return true;
        }
        last.put(player.getUUID(), now);
        return false;
    }

    static Listing list(ServerPlayer player, Note note) {
        List<Grave> graves = Graves.of(player.server, player.getUUID());
        List<Entry> entries = graves.stream().limit(MenuMessages.MOST).map(Menu::entry).toList();
        return new Listing(entries, graves.size() - entries.size(), note);
    }

    private static Entry entry(Grave grave) {
        return new Entry(
                grave.id(),
                grave.cause(),
                grave.level(),
                BlockPos.containing(grave.position()),
                grave.secondsLeft(),
                grave.state());
    }

    private static void send(ServerPlayer player, Note note) {
        Messages.send(player, list(player, note));
    }
}
