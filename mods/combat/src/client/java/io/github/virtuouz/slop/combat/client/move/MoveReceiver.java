package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.ClientBlocks;
import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.pose.FallPose;
import io.github.virtuouz.slop.combat.client.pose.MoveCues;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import io.github.virtuouz.slop.combat.impl.move.travel.RunClock;
import io.github.virtuouz.slop.combat.impl.net.HoldMessage;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Hears from the server what everybody nearby does. */
final class MoveReceiver {
    // A numeric entity ID can be reused after unloading or changing worlds.
    private static final Map<LivingEntity, RunClock> CLOCKS = new WeakHashMap<>();

    private MoveReceiver() {}

    static void register() {
        // All arrive on the game's main thread.
        ClientPlayNetworking.registerGlobalReceiver(
                SnapshotMessage.TYPE, (message, context) -> snapshot(context.client(), message));
        ClientPlayNetworking.registerGlobalReceiver(
                CommandReply.TYPE,
                (message, context) -> {
                    if (Live.on() && context.client().player != null)
                        ClientTrace.source(context.client().player, message.header())
                                .reply(message);
                    Prediction own = OwnMove.prediction();
                    if (own != null) {
                        own.told(message);
                    }
                });
        // Changes and late joins also send a v1 run. Walk alone sends a bare position fix.
        ClientPlayNetworking.registerGlobalReceiver(
                RunMessage.TYPE,
                (message, context) -> {
                    if (OwnMove.is(message.entity())) OwnMove.prediction().place(message);
                });
        ClientPlayNetworking.registerGlobalReceiver(
                EndMessage.TYPE, (message, context) -> end(context.client(), message));
        ClientPlayNetworking.registerGlobalReceiver(
                ContactMessage.TYPE, (message, context) -> met(context.client(), message));
        ClientPlayNetworking.registerGlobalReceiver(
                GroundMessage.TYPE, (message, context) -> ground(context.client(), message));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CLOCKS.clear();
            ClientTrace.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            FallPose.tick();
            Prediction own = OwnMove.prediction();
            if (own != null
                    && own.needsSnapshot()
                    && ClientPlayNetworking.canSend(SnapshotMessage.Request.TYPE))
                ClientPlayNetworking.send(new SnapshotMessage.Request());
        });
    }

    /** A confirmed reply plays while the physical guard key is still down. */
    private static boolean reply(Run run) {
        var rules = run.plan().profile().rules();
        if (rules.isEmpty()) return false;
        var responses = rules.get().binding().responses();
        return responses.entrySet().stream()
                .anyMatch(e ->
                        (e.getKey() == Response.WEAPON || e.getKey() == Response.SHIELD)
                                && e.getValue().graph().equals(run.plan().id())
                                && e.getValue().node().equals(run.node()));
    }

    private static void snapshot(Minecraft client, SnapshotMessage state) {
        int id = state.entity();
        if (client.level == null
                || !(client.level.getEntity(id) instanceof LivingEntity body)
                || !body.getUUID().equals(state.header().visit().actor().uuid())) return;
        RunClock clock = CLOCKS.computeIfAbsent(body, ignored -> new RunClock());
        SnapshotMessage previous = clock.latest();
        if (!clock.accept(state)) return;
        if (Live.on() && client.player != null)
            ClientTrace.snapshot(client.player, body, previous, state);
        if (!(body instanceof Player player)) {
            if (state.active().isEmpty() || !ClientRuns.watch(body, state.active().get().run()))
                ClientRuns.end(id);
            return;
        }
        long now = ClientRuns.now();
        Run run =
                clock.display(key -> MoveData.plan(body.level().registryAccess(), key), now)
                        .orElse(null);
        if (body == client.player) {
            if (!OwnMove.is(id)) return;
            Prediction own = OwnMove.prediction();
            if (own.beforeCancel(state)) return;
            own.told(state);
            // Keep the confirmed drawing on the same lift sample as the local feet.
            Run predicted = own.run();
            if (own.showCharge()) run = predicted;
            if (run != null
                    && (run.lifts() || run.airPhase() != null || OwnMove.drawnDodge(run))
                    && predicted != null
                    && predicted.action() == run.action()
                    && predicted.node().equals(run.node())
                    && predicted.plan().id().equals(run.plan().id())) run = predicted;
            if (run != null && reply(run)) {
                OwnMove.answeredBlock();
                PlayerPoses.guard(client.player, PlayerPoses.Guarding.DOWN, false);
            } else if (ClientBlocks.isUp() || client.player.isBlocking()) {
                if (ClientBlocks.isUp()
                        && state.guard() == SnapshotMessage.Guard.WEAPON
                        && previous != null
                        && previous.active().isPresent()) {
                    status(client.player, previous, state);
                }
                if (own.run() != null) own.guard();
                ClientRuns.end(id);
                return;
            }
            if (ClientRolls.moves(body)) {
                ClientRuns.end(id);
                return;
            }
        } else {
            status(player, previous, state);
            if (run != null && run.dodge() != null) PlayerPoses.stopRoll(player);
        }
        if (run == null) {
            ClientRuns.end(id);
            return;
        }
        Seen seen = ClientRuns.of(id);
        if (seen != null
                && (previous == null
                        || !previous.header()
                                .visit()
                                .actor()
                                .equals(state.header().visit().actor()))) ClientRuns.end(id);
        // Travel has its own prediction clock. Air phases follow the local feet.
        var at = body == client.player ? OwnMove.prediction().stand() : state.at();
        ClientRuns.set(id, run, at);
        seen = ClientRuns.of(id);
        if (!seen.stand().equals(at)) seen.moved(at, now);
        MoveCues.show(player, seen, state.header());
    }

    static SnapshotMessage latest(LivingEntity body) {
        RunClock clock = CLOCKS.get(body);
        return clock == null ? null : clock.latest();
    }

    private static void status(Player player, SnapshotMessage before, SnapshotMessage state) {
        if (before == null || before.guard() != state.guard()) {
            if (state.guard() != SnapshotMessage.Guard.DOWN) {
                PlayerPoses.cancel(player);
                PlayerPoses.stopRoll(player);
            }
            boolean up = state.guard() == SnapshotMessage.Guard.WEAPON;
            boolean both =
                    up
                            && DualWielding.of(player).isEmpty()
                            && Movesets.of(
                                            player.level().registryAccess(),
                                            player.getMainHandItem())
                                    .map(found -> found.moveset().twoHanded())
                                    .orElse(false);
            PlayerPoses.guard(
                    player, up ? PlayerPoses.Guarding.UP : PlayerPoses.Guarding.DOWN, both);
        }
        if (state.rolling()
                && state.rollEnd() > state.tick()
                && (before == null || before.rollEnd() != state.rollEnd())) {
            PlayerPoses.roll(
                    player,
                    state.rollDirection().x,
                    state.rollDirection().z,
                    state.rollEnd() - state.tick());
        } else if (!state.rolling() && (before == null || before.rolling())) {
            PlayerPoses.stopRoll(player);
        }
        if (before != null && before.holding() == state.holding()) return;
        if (!state.holding()) {
            PlayerPoses.release(player);
            MovePoses.release(player);
        } else if (Weapon.of(player).isPresent()) {
            MovePoses.hold(player, Steering.NONE);
        } else {
            var pair = DualWielding.of(player);
            pair.map(DualWielding.Pair::weapon)
                    .or(() ->
                            Movesets.of(player.level().registryAccess(), player.getMainHandItem()))
                    .ifPresent(found -> {
                        var set = found.moveset();
                        double speed =
                                pair.map(DualWielding.Pair::speed)
                                        .orElseGet(() ->
                                                player.getAttributeValue(Attributes.ATTACK_SPEED));
                        if (set.heavy().isEmpty() || speed <= 0) return;
                        PlayerPoses.hold(
                                player,
                                HoldMessage.AFTER,
                                PlayerPoses.swing(
                                        player, set, pair, 0, false, StepWay.NONE, 20 / speed),
                                PlayerPoses.swing(
                                        player, set, pair, 0, true, StepWay.NONE, 20 / speed),
                                CombatConfig.get().holdTicks(),
                                set.twoHanded());
                    });
        }
    }

    private static void end(Minecraft client, EndMessage message) {
        if (message.visit().isPresent()) {
            if (client.level == null) return;
            RunClock clock = CLOCKS.get(client.level.getEntity(message.entity()));
            if (clock == null || !clock.end(message.visit().get())) return;
            if (client.level.getEntity(message.entity()) instanceof Player player)
                message.release().ifPresent(release -> FallPose.start(player, release));
            if (message.end() == End.DONE) MoveCues.finish(message.entity());
            if (Live.on() && client.player != null) ClientTrace.end(client.player, message);
        }
        if (OwnMove.is(message.entity())) {
            OwnMove.told(message);
        }
        if (message.visit().isPresent()) {
            ClientRuns.end(message.entity());
        }
    }

    private static void ground(Minecraft client, GroundMessage message) {
        if (client.level == null) return;
        RunClock clock = CLOCKS.get(client.level.getEntity(message.contact().attacker()));
        if (clock == null || !clock.first(message)) return;
        if (Live.on() && client.player != null) ClientTrace.ground(client.player, message);
        ClientRuns.ground(message);
    }

    private static void met(Minecraft client, ContactMessage message) {
        if (client.level == null) return;
        io.github.virtuouz.slop.combat.client.pose.WaitingPose.contact(
                client.level.getEntity(message.contact().attacker()));
        io.github.virtuouz.slop.combat.client.pose.WaitingPose.contact(
                client.level.getEntity(message.contact().victim()));
        if (Live.on() && client.player != null && message.visit().isPresent())
            ClientTrace.met(client, message);
        io.github.virtuouz.slop.combat.client.effect.Chains.struck(client.level, message.contact());
        int id = message.contact().attacker();
        RunClock clock = CLOCKS.get(client.level.getEntity(id));
        if (message.visit().isPresent() && (clock == null || !clock.first(message))) return;
        if (OwnMove.is(id)) OwnMove.met(message);
        ClientRuns.met(message);
    }
}
