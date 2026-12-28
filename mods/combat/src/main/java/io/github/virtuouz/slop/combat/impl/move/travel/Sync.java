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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Tells players' games what the engine decided. Only on the server's thread. */
public final class Sync {
    /** Where everybody in a move stood last, and which way their blows go. */
    private static final Map<UUID, Footing> STOOD = new HashMap<>();

    /** A creature may be this far from where its file alone takes it before players hear of it. */
    private static final double ASTRAY = 0.05;

    /** Where players' games think that each creature in a move is, if their line were quick. */
    private static final Map<UUID, Vec3> TOLD = new HashMap<>();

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
            TOLD.clear();
            NEWCOMERS.clear();
            Inbox.clear();
            Walk.clear();
            Past.clear();
        });
    }

    /**
     * A move began, went on in another node or locked a thrown weapon.
     *
     * @param joined it began in the moment in which the last one ended
     */
    public static void changed(Fighter fighter, Run run, Footing footing, boolean joined) {
        LivingEntity body = fighter.body();
        STOOD.put(body.getUUID(), footing);
        if (!(body instanceof Player)) {
            TOLD.put(body.getUUID(), footing.to().feet());
        }
        if (body instanceof ServerPlayer player) {
            Walk.of(player).runs(run);
            Inbox.acted(player, run.action());
        }
        tell(body, about(body, run, footing, joined));
    }

    /**
     * The engine moved a body in a move for a tick. Players' games move a creature by its file, so
     * they only hear of what the file doesn't say: a wall, a fall or a push, and while it turns
     * after somebody, whom they see a little late.
     */
    static void stood(LivingEntity body, Run run, Footing footing) {
        if (STOOD.replace(body.getUUID(), footing) == null || body instanceof Player) {
            return;
        }
        Vec3 is = footing.to().feet();
        Vec3 told =
                TOLD.getOrDefault(body.getUUID(), footing.from().feet())
                        .add(Travel.wanted(run, footing.from(), footing.tick()));
        double at = run.tick(footing.tick());
        boolean turns =
                footing.tick() % 2 == 0
                        && !run.step().isEmpty()
                        && run.part().turn().stream()
                                .anyMatch(turn -> at >= turn.first() && at <= turn.end() + 2);
        if (turns || told.distanceTo(is) > ASTRAY) {
            told = is;
            tell(body, about(body, run, footing, false));
        }
        TOLD.put(body.getUUID(), told);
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
        TOLD.remove(body.getUUID());
        int answered = 0;
        if (body instanceof ServerPlayer player) {
            Walk.of(player).rests();
            answered = Inbox.answered(player);
        }
        tell(body, new EndMessage(body.getId(), answered, run.action(), end));
    }

    /** What a body does now, for its own game too if it is a player's. */
    static RunMessage about(LivingEntity body, Run run, Footing footing, boolean joined) {
        int answered = body instanceof ServerPlayer player ? Inbox.answered(player) : 0;
        return RunMessage.of(body.getId(), answered, run, footing.to(), footing.tick(), joined);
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
                        .ifPresent(run -> send(newcomer.viewer, about(body, run, footing, false)));
            }
        }
        NEWCOMERS.clear();
    }
}
