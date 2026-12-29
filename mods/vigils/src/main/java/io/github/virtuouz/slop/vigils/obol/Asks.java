package io.github.virtuouz.slop.vigils.obol;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.net.Messages;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Card;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Other;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.State;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Who wants to visit whom. A question waits for an answer for a while, and none means no. Without a
 * yes the same player can't be asked again by the same one for longer than that, so nobody can be
 * pestered. Questions are forgotten when the server stops.
 */
public final class Asks {
    // Whoever is let in while they jump or climb sets out as soon as they stand, within this time.
    private static final int SETS_OUT = 100;
    // Within this time both have to hold out their coins.
    private static final int PRESSING = 200;
    // A coin held out again and again is only told of once in this time.
    private static final int TOLD_AGAIN = 600;

    /** Whether others may ask this player. */
    private static final AttachmentType<Boolean> CLOSED =
            AttachmentRegistry.create(
                    SlopVigils.id("asks_closed"),
                    builder -> builder.persistent(Codec.BOOL).copyOnDeath());

    /** One player to another, in this order. */
    private record Way(UUID from, UUID to) {}

    private record Question(UUID to, int since) {}

    // Each by who asked: one can only ask one player at a time.
    private static final Map<UUID, Question> OPEN = new LinkedHashMap<>();
    private static final Map<UUID, Question> LET_IN = new LinkedHashMap<>();
    private static final Map<UUID, VisitTrip> ON_THE_WAY = new HashMap<>();
    private static final Map<Way, Integer> ASKED = new HashMap<>();
    private static final Map<Way, Integer> PRESSED = new HashMap<>();
    private static final Map<Way, Integer> TOLD = new HashMap<>();

    private Asks() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Asks::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (Map<?, ?> all : List.of(OPEN, LET_IN, ON_THE_WAY, ASKED, PRESSED, TOLD)) {
                all.clear();
            }
        });
    }

    private static Component say(String key, Object... values) {
        return Component.translatable("slop_vigils.obol." + key, values);
    }

    private static Component name(ServerPlayer player) {
        return Component.literal(player.getGameProfile().getName());
    }

    private static @Nullable ServerPlayer player(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    private static int askTicks() {
        return (int) Math.round(SlopVigils.CONFIG.get().coin().askSeconds() * 20);
    }

    /** How long until this player can ask that one again. */
    private static int wait(MinecraftServer server, UUID from, UUID to) {
        Integer last = ASKED.get(new Way(from, to));
        int again = (int) Math.round(SlopVigils.CONFIG.get().coin().askAgainSeconds() * 20);
        return last == null ? 0 : Math.max(0, last + again - server.getTickCount());
    }

    private static void card(ServerPlayer to, UUID who, String name, Card card, int ticks) {
        Messages.send(to, new ObolMessages.Visitor(who, name, card, ticks));
    }

    // Asking

    public static boolean isAskable(ServerPlayer player) {
        return !player.getAttachedOrElse(CLOSED, false);
    }

    /** Whether others may ask this player. Companions never have to. */
    public static void setAskable(ServerPlayer player, boolean on) {
        if (on) {
            player.removeAttached(CLOSED);
        } else {
            player.setAttached(CLOSED, true);
            for (UUID asker : askers(player.getUUID())) {
                answer(player, asker, false);
            }
        }
        look(player);
    }

    /** Those whose question to this player is still open, the first first. */
    public static List<UUID> askers(UUID of) {
        return OPEN.entrySet().stream()
                .filter(open -> open.getValue().to.equals(of))
                .map(Map.Entry::getKey)
                .toList();
    }

    public static void ask(ServerPlayer player, UUID whom) {
        if (Visits.tooFast(player)) {
            return;
        }
        refusal(player, whom).ifPresent(why -> Visits.tell(player, why));
        look(player);
    }

    /** Asks, or sets out at once to a companion. Returns why not. */
    private static Optional<Component> refusal(ServerPlayer player, UUID whom) {
        MinecraftServer server = player.server;
        ServerPlayer other = player(server, whom);
        if (other == null || other == player) {
            return Optional.of(say("nobody"));
        }
        if (Journeys.isOn(player) || LET_IN.containsKey(player.getUUID())) {
            return Optional.of(Component.translatable("slop_vigils.why.already"));
        }
        boolean companions = Companions.of(server).are(player.getUUID(), whom);
        VisitTrip trip = new VisitTrip(player, other, !companions);
        if (companions) {
            withdraw(server, player.getUUID());
            return start(player, other, trip);
        }
        if (!isAskable(other)) {
            return Optional.of(say("closed", name(other)));
        }
        Question open = OPEN.get(player.getUUID());
        if (open != null && open.to.equals(whom)) {
            return Optional.of(say("waiting", name(other)));
        }
        int wait = wait(server, player.getUUID(), whom);
        if (wait > 0) {
            return Optional.of(say("later", name(other), Journeys.clock(wait)));
        }
        // Nobody is disturbed for a journey that can't be.
        Optional<Component> hindrance = trip.hindrance(player);
        if (hindrance.isPresent()) {
            return hindrance;
        }
        withdraw(server, player.getUUID());
        int now = server.getTickCount();
        OPEN.put(player.getUUID(), new Question(whom, now));
        ASKED.put(new Way(player.getUUID(), whom), now);
        card(other, player.getUUID(), player.getGameProfile().getName(), Card.ASKS, askTicks());
        Visits.tell(player, say("asked", name(other)));
        return Optional.empty();
    }

    /** Takes back what they asked, if anything. */
    private static void withdraw(MinecraftServer server, UUID asker) {
        Question open = OPEN.remove(asker);
        ServerPlayer other = open == null ? null : player(server, open.to);
        if (other != null) {
            card(other, asker, "", Card.GONE, 0);
        }
    }

    /** Lets somebody in who has asked, or not. Also sends back who is already on the way. */
    public static void answer(ServerPlayer player, UUID asker, boolean yes) {
        ServerPlayer visitor = player(player.server, asker);
        Question open = OPEN.get(asker);
        if (open != null && open.to.equals(player.getUUID())) {
            withdraw(player.server, asker);
            if (visitor == null) {
                return;
            }
            if (yes) {
                ASKED.remove(new Way(asker, player.getUUID()));
                LET_IN.put(asker, new Question(player.getUUID(), player.server.getTickCount()));
            } else {
                Visits.tell(visitor, say("refused", name(player)));
            }
            return;
        }
        if (yes) {
            return;
        }
        Question letIn = LET_IN.get(asker);
        if (letIn != null && letIn.to.equals(player.getUUID())) {
            LET_IN.remove(asker);
            ASKED.put(new Way(asker, player.getUUID()), player.server.getTickCount());
            if (visitor != null) {
                Visits.tell(visitor, say("refused", name(player)));
            }
        }
        VisitTrip trip = ON_THE_WAY.get(asker);
        if (trip != null && trip.host().equals(player.getUUID())) {
            ASKED.put(new Way(asker, player.getUUID()), player.server.getTickCount());
            trip.sendBack();
        }
    }

    private static Optional<Component> start(
            ServerPlayer player, ServerPlayer other, VisitTrip trip) {
        Optional<Component> why = Journeys.start(player, trip);
        if (why.isEmpty()) {
            ON_THE_WAY.put(player.getUUID(), trip);
            card(other, player.getUUID(), player.getGameProfile().getName(), Card.COMES, 0);
        }
        return why;
    }

    /** A journey to somebody is over, one way or the other. */
    static void ended(ServerPlayer player, VisitTrip trip) {
        ON_THE_WAY.remove(player.getUUID(), trip);
        ServerPlayer other = player(player.server, trip.host());
        if (other != null) {
            card(other, player.getUUID(), "", Card.GONE, 0);
            Visits.tell(other, say(trip.hasArrived() ? "came" : "stays", name(player)));
        }
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        for (var open : List.copyOf(OPEN.entrySet())) {
            ServerPlayer asker = player(server, open.getKey());
            ServerPlayer other = player(server, open.getValue().to);
            if (asker == null || other == null || now - open.getValue().since >= askTicks()) {
                withdraw(server, open.getKey());
                if (asker != null) {
                    String name = other == null ? "left" : "silence";
                    Visits.tell(asker, say(name));
                }
            }
        }
        for (var letIn : List.copyOf(LET_IN.entrySet())) {
            ServerPlayer asker = player(server, letIn.getKey());
            ServerPlayer other = player(server, letIn.getValue().to);
            if (asker == null || other == null) {
                LET_IN.remove(letIn.getKey());
                if (asker != null) {
                    Visits.tell(asker, say("left"));
                }
            } else if (asker.onGround() || now - letIn.getValue().since >= SETS_OUT) {
                LET_IN.remove(letIn.getKey());
                start(asker, other, new VisitTrip(asker, other, true))
                        .ifPresent(why -> {
                            Visits.tell(asker, why);
                            Visits.tell(other, say("stays", name(asker)));
                        });
            }
        }
        if (now % 1200 == 0) {
            ASKED.keySet().removeIf(way -> wait(server, way.from, way.to) == 0);
            PRESSED.values().removeIf(at -> now - at > PRESSING);
            TOLD.values().removeIf(at -> now - at > TOLD_AGAIN);
        }
    }

    // Companions

    /** They held their coin against another player. */
    static void press(ServerPlayer player, ServerPlayer other) {
        if (Visits.tooFast(player) || Held.is(player) || player.isSpectator()) {
            return;
        }
        Companions companions = Companions.of(player.server);
        if (companions.are(player.getUUID(), other.getUUID())) {
            Visits.tell(player, say("already", name(other)));
            return;
        }
        int now = player.server.getTickCount();
        Integer theirs = PRESSED.get(new Way(other.getUUID(), player.getUUID()));
        if (theirs != null && now - theirs <= PRESSING && Obol.isInHand(other)) {
            PRESSED.remove(new Way(other.getUUID(), player.getUUID()));
            companions.join(player, other);
            Visits.tell(player, say("joined", name(other)));
            Visits.tell(other, say("joined", name(player)));
            player.serverLevel()
                    .playSound(
                            null,
                            player.blockPosition(),
                            SoundEvents.CHAIN_PLACE,
                            SoundSource.PLAYERS,
                            1,
                            1.6F);
            return;
        }
        if (!isAskable(other)) {
            Visits.tell(player, say("closed", name(other)));
            return;
        }
        Way way = new Way(player.getUUID(), other.getUUID());
        PRESSED.put(way, now);
        Visits.tell(player, say("held_out", name(other)));
        Integer told = TOLD.get(way);
        if (told == null || now - told > TOLD_AGAIN) {
            TOLD.put(way, now);
            Visits.tell(other, say("hold_yours", name(player)));
        }
    }

    public static void part(ServerPlayer player, UUID from) {
        if (Visits.tooFast(player)) {
            return;
        }
        if (Companions.of(player.server).part(player.getUUID(), from)) {
            ServerPlayer other = player(player.server, from);
            if (other != null) {
                Visits.tell(other, say("parted", name(player)));
            }
        }
        look(player);
    }

    // The window

    static void look(ServerPlayer player) {
        show(player, false);
    }

    static void show(ServerPlayer player, boolean opens) {
        Messages.send(player, listFor(player, opens));
    }

    /** What this player reads. It doesn't say where anybody is or what they are doing. */
    public static ObolMessages.Everybody listFor(ServerPlayer player, boolean opens) {
        MinecraftServer server = player.server;
        UUID self = player.getUUID();
        List<Other> all = new ArrayList<>();
        Set<UUID> mates = new HashSet<>();
        for (Companions.Mate mate : Companions.of(server).of(self)) {
            mates.add(mate.id());
            ServerPlayer there = player(server, mate.id());
            all.add(
                    new Other(
                            mate.id(),
                            there == null ? mate.name() : there.getGameProfile().getName(),
                            there == null ? State.AWAY : State.COMPANION));
        }
        Question open = OPEN.get(self);
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            UUID id = other.getUUID();
            if (other == player || mates.contains(id)) {
                continue;
            }
            State state =
                    open != null && open.to.equals(id)
                            ? State.ASKED
                            : !isAskable(other)
                                    ? State.CLOSED
                                    : wait(server, self, id) > 0 ? State.LATER : State.ASK;
            all.add(new Other(id, other.getGameProfile().getName(), state));
        }
        return new ObolMessages.Everybody(
                opens, isAskable(player), (int) Journeys.rest(player), all);
    }
}
