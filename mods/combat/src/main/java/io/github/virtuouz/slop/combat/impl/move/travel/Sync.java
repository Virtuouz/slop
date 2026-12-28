package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Tells players' games what the engine decided. Only on the server's thread. */
public final class Sync {
    /** Where everybody in a move stood last, and which way their blows go. */
    private static final Map<UUID, Footing> STOOD = new HashMap<>();

    private record Newcomer(ServerPlayer viewer, Entity seen) {}

    private static final List<Newcomer> NEWCOMERS = new ArrayList<>();

    private static final ResourceLocation AFTER =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "after_moves");

    private Sync() {}

    public static void register() {
        // They arrive on the server's thread.
        ServerPlayNetworking.registerGlobalReceiver(
                InputMessage.TYPE, (message, context) -> Inbox.read(context.player(), message));
        EntityTrackingEvents.START_TRACKING.register((seen, viewer) -> comes(viewer, seen));
        ServerTickEvents.START_SERVER_TICK.register(server -> Walk.before());
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER);
        ServerTickEvents.END_SERVER_TICK.register(
                AFTER,
                server -> {
                    late();
                    Walk.tick(server.getTickCount());
                    Past.tick(server.getTickCount());
                });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Inbox.forget(handler.player.getUUID());
            Walk.forget(handler.player);
            Past.forget(handler.player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STOOD.clear();
            NEWCOMERS.clear();
            Inbox.clear();
            Walk.clear();
            Past.clear();
        });
    }

    /** A move began, went on in another node or locked a thrown weapon. */
    public static void changed(Fighter fighter, Run run, Footing footing) {
        LivingEntity body = fighter.body();
        STOOD.put(body.getUUID(), footing);
        if (body instanceof ServerPlayer player) {
            Walk.of(player).runs(run);
            Inbox.acted(player, run.action());
        }
        RunMessage message = about(body, run, footing);
        tell(body, message);
    }

    /** The engine moved a body in a move for a tick. */
    static void stood(LivingEntity body, Footing footing) {
        STOOD.replace(body.getUUID(), footing);
    }

    public static void met(Fighter fighter, Contact contact, boolean hurt) {
        LivingEntity body = fighter.body();
        // On the wire the time counts from the start of the node.
        double start = Engine.of(body).map(Run::start).orElse(contact.time());
        Contact told =
                new Contact(
                        contact.attacker(),
                        contact.action(),
                        contact.blow(),
                        contact.side(),
                        contact.time() - start,
                        contact.victim(),
                        contact.place());
        tell(body, new ContactMessage(told, hurt));
    }

    public static void over(Fighter fighter, Run run, End end) {
        LivingEntity body = fighter.body();
        STOOD.remove(body.getUUID());
        int answered = 0;
        if (body instanceof ServerPlayer player) {
            Walk.of(player).rests();
            answered = Inbox.answered(player);
        }
        tell(body, new EndMessage(body.getId(), answered, run.action(), end));
    }

    /** What a body does now, for its own game too if it is a player's. */
    static RunMessage about(LivingEntity body, Run run, Footing footing) {
        int answered = body instanceof ServerPlayer player ? Inbox.answered(player) : 0;
        return RunMessage.of(body.getId(), answered, run, footing.to(), footing.tick());
    }

    private static void tell(LivingEntity body, CustomPacketPayload message) {
        if (body instanceof ServerPlayer player) {
            send(player, message);
        }
        for (ServerPlayer viewer : PlayerLookup.tracking(body)) {
            if (viewer != body) {
                send(viewer, message);
            }
        }
    }

    static void send(ServerPlayer to, CustomPacketPayload message) {
        // Without a connection there is only a body, such as in tests and of other mods.
        if (to.connection != null && ServerPlayNetworking.canSend(to, message.type())) {
            ServerPlayNetworking.send(to, message);
        }
    }

    /** Somebody comes into view. Their game hears of the body itself only later in this tick. */
    static void comes(ServerPlayer viewer, Entity seen) {
        if (STOOD.containsKey(seen.getUUID())) {
            NEWCOMERS.add(new Newcomer(viewer, seen));
        }
    }

    /** At the very end of a tick, after the engine. */
    static void late() {
        for (Newcomer newcomer : List.copyOf(NEWCOMERS)) {
            if (newcomer.seen instanceof LivingEntity body && !newcomer.viewer.isRemoved()) {
                Footing footing = STOOD.get(body.getUUID());
                Engine.of(body)
                        .filter(run -> footing != null)
                        .ifPresent(run -> send(newcomer.viewer, about(body, run, footing)));
            }
        }
        NEWCOMERS.clear();
    }
}
