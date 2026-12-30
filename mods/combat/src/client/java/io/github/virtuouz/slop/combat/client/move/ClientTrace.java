package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Input;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Marker;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Protection;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.View;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.RunClock;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Listen before contact de-duplication. Late hits need the original visit's graph. */
public final class ClientTrace {
    private record Seen(MoveHeader header, Run run, String entry) {}

    private static final LinkedHashMap<Visit, Seen> SEEN = new LinkedHashMap<>();

    private ClientTrace() {}

    static void clear() {
        SEEN.clear();
    }

    static Live source(LocalPlayer player, MoveHeader header) {
        var id = player.getUUID();
        return new Live(
                id.equals(header.visit().actor().uuid()) ? View.OWNER : View.REMOTE,
                id,
                header,
                ClientRuns.now());
    }

    static void key(LocalPlayer player, InputMessage message) {
        input(
                player,
                Kind.SEND,
                Live.name(message.kind()),
                message.number(),
                message.held(),
                message.slot(),
                "");
    }

    public static void input(
            LocalPlayer player,
            Kind kind,
            String command,
            int number,
            int steering,
            int slot,
            String reason) {
        source(player, header(player))
                .input(
                        kind,
                        -1,
                        new Input(
                                command,
                                steering,
                                slot,
                                -1,
                                -1,
                                -1,
                                -1,
                                false,
                                false,
                                number,
                                reason.isEmpty() ? "" : "refused",
                                Live.context(player)),
                        reason);
    }

    public static void dodge(LocalPlayer player, Kind kind, EvadeGrant grant) {
        source(player, header(player)).row(kind, "perfect_dodge", grant.detail());
    }

    // A local interruption can precede the server's terminal answer.
    public static void guard(LocalPlayer player, boolean rolling) {
        var live = source(player, header(player));
        var seen = ClientRuns.of(player.getId());
        if (seen != null) live.row(Kind.CANCEL, "predicted_guard", Live.state(seen.run(), ""));
        if (rolling) live.row(Kind.CANCEL, "predicted_roll", new Marker());
    }

    private static MoveHeader header(LocalPlayer player) {
        var state = MoveReceiver.latest(player);
        return state == null
                ? new MoveHeader(new Visit(new Actor(player.getUUID(), 0), 0, 0, 0), 0, "", 0, 0)
                : state.header();
    }

    static void snapshot(
            LocalPlayer player,
            LivingEntity body,
            SnapshotMessage previous,
            SnapshotMessage state) {
        var live = source(player, state.header());
        if (state.guard() != SnapshotMessage.Guard.DOWN
                && (previous == null || previous.guard() != state.guard())) {
            live.row(Kind.GUARD, Live.name(state.guard()), new Marker());
        }
        if (state.rolling()
                && (previous == null
                        || !previous.rolling()
                        || previous.rollEnd() != state.rollEnd()))
            live.row(
                    Kind.ROLL,
                    "",
                    new Protection(
                            state.protection().start(),
                            state.protection().last(),
                            state.rollEnd()));
        var active = state.active().orElse(null);
        if (active == null || SEEN.containsKey(state.header().visit())) return;
        var run =
                RunClock.restore(
                                active,
                                key -> MoveData.plan(body.level().registryAccess(), key),
                                active.start())
                        .orElse(null);
        if (run == null) {
            live.row(Kind.GAP, "missing_graph", new Marker());
            return;
        }
        if (previous != null && previous.active().isPresent()) {
            var before = SEEN.get(previous.header().visit());
            if (before != null)
                source(player, before.header())
                        .node(Kind.YIELD, before.run(), before.entry(), run.node(), run.start());
        }
        SEEN.put(state.header().visit(), new Seen(state.header(), run, active.entry()));
        if (SEEN.size() > 256) SEEN.pollFirstEntry();
        live.enter(run, active.entry());
    }

    static void end(LocalPlayer player, EndMessage message) {
        var seen = SEEN.get(message.visit().orElseThrow());
        if (seen != null)
            source(player, seen.header())
                    .node(
                            Kind.END,
                            seen.run(),
                            seen.entry(),
                            Live.name(message.end()),
                            message.end() == End.DONE ? seen.run().end() : Double.NaN);
    }

    static void ground(LocalPlayer player, GroundMessage message) {
        var seen = SEEN.get(message.visit());
        var header = seen == null ? new MoveHeader(message.visit(), 0, "", 0, 0) : seen.header();
        source(player, header).ground(message.contact());
    }

    static void met(Minecraft client, ContactMessage message) {
        Visit visit = message.visit().orElseThrow();
        var seen = SEEN.get(visit);
        if (seen == null) {
            source(client.player, new MoveHeader(visit, 0, "", 0, 0))
                    .row(Kind.GAP, "missing_visit", new Marker());
            return;
        }
        var contact = message.contact();
        var victim = client.level.getEntity(contact.victim());
        var live = source(client.player, seen.header());
        if (victim == null) live.row(Kind.GAP, "missing_victim", new Marker());
        Run run = seen.run();
        for (var blow : run.part().blows()) {
            if (!blow.id().equals(contact.blow())) continue;
            double at = run.start() + contact.time();
            var hit = Live.Victim.of(run, victim);
            live.sweep(Kind.CONTACT, run, blow, hit, contact, at);
            live.result(Kind.CUE, run, blow, hit, at, message.hurt(), -1, -1);
            return;
        }
        live.row(Kind.GAP, "missing_blow", new Marker());
    }
}
