package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Command;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Result;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage.Anchor;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage.Guard;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tells players' games what the engine decided. Only on the server's thread. */
public final class Sync {
    /** Where everybody in a move stood last, and which way their blows go. */
    private static final Map<UUID, Footing> STOOD = new HashMap<>();

    /** A creature may be this far from where its file alone takes it before players hear of it. */
    private static final double ASTRAY = 0.05;

    /** Expected feet from the authored movement since the last update. */
    private static final Map<UUID, Vec3> TOLD = new HashMap<>();

    private record Newcomer(ServerPlayer viewer, Entity seen) {}

    private static final List<Newcomer> NEWCOMERS = new ArrayList<>();

    private static final ResourceLocation AFTER =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "after_moves");

    // A new incarnation may reuse both the UUID and the numeric entity ID.
    private static final Map<LivingEntity, Life> LIVES = new WeakHashMap<>();
    private static long nextLife;

    /** Reserve the wire identity before invoking any hit callbacks. */
    public static Visit visit(ServerPlayer player, Run run) {
        return life(player).enter(run);
    }

    // Server thread only. A callback can resolve another strike before this one returns.
    private static final class Judgment {
        final Contact contact;
        boolean result;

        Judgment(Contact contact) {
            this.contact = contact;
        }
    }

    private static Judgment current;

    /** A trial result uses the same visit as the wire contact, even on a killing hit. */
    public static void credit(
            ServerPlayer player,
            Run run,
            Contact contact,
            Entity owner,
            Entity part,
            TraceEvent.Kind kind,
            long occurrence,
            String reason,
            Supplier<TraceEvent.Detail> detail) {
        if (!Live.on()) return;
        if (current != null && current.contact == contact) {
            if (kind == Kind.CONTACT) return;
            if (kind == Kind.RESULT) current.result = true;
        }
        double phase = run.tick(contact.time());
        source(player, run)
                .event(
                        kind,
                        contact.blow(),
                        new Live.Victim(owner, part),
                        reason,
                        detail.get(),
                        -1,
                        phase,
                        run.part().from() + phase,
                        occurrence);
    }

    private record Node(int action, double start, String name) {
        Node(Run run) {
            this(run.action(), run.start(), run.node());
        }
    }

    /** Local samples have no assigned visit yet. Never advance the server clock. */
    static void trace(
            Player player, Run run, int input, boolean server, String reason, double tick) {
        if (!Live.on()) return;
        Live live =
                server
                        ? source(player, run)
                        : new Live(
                                TraceEvent.View.OWNER,
                                player.getUUID(),
                                new MoveHeader(
                                        new Visit(
                                                new Actor(player.getUUID(), 0), 0, run.action(), 0),
                                        0,
                                        "",
                                        0,
                                        0),
                                tick);
        double phase = run.tick(tick);
        live.event(
                switch (reason) {
                    case "hang" -> Kind.HOLD;
                    case "guard" -> Kind.GUARD;
                    case "roll" -> Kind.ROLL;
                    default -> Kind.ENTRY;
                },
                "",
                null,
                reason,
                Live.state(run, server ? life(player).entry : ""),
                input,
                phase,
                run.part().from() + phase,
                server ? 1 : 0);
    }

    static final class Life {
        final WeakReference<LivingEntity> body;
        final ResourceKey<Level> level;
        final Actor actor;
        final Inbox.Box box = new Inbox.Box();
        long generation = 1;
        long equipment = 1;
        int action;
        long visit;
        // Late creature judgments can arrive after another node has started.
        final LinkedHashMap<Node, Visit> visits = new LinkedHashMap<>();
        double offset = Double.NaN;
        float yaw;
        float pitch;
        String revision = "v1";
        String entry = "";
        String reason = "";
        List<Anchor> anchors = List.of();
        boolean holding;
        Vec3 direction = Vec3.ZERO;
        long requested = -1;
        Gear gear;
        Status last;

        Life(LivingEntity entity) {
            body = new WeakReference<>(entity);
            level = entity.level().dimension();
            actor = new Actor(entity.getUUID(), ++nextLife);
            yaw = entity.getYRot();
            pitch = entity.getXRot();
        }

        MoveHeader header() {
            return new MoveHeader(
                    new Visit(actor, generation, action, visit),
                    equipment,
                    revision,
                    box.acknowledged(),
                    box.graphAck());
        }

        Visit enter(Run run) {
            Node key = new Node(run);
            Visit known = visits.get(key);
            if (known != null) return known;
            visit = action == run.action() ? visit + 1 : 1;
            action = run.action();
            reason = "";
            Visit entered = header().visit();
            visits.put(key, entered);
            if (visits.size() > 64) visits.pollFirstEntry();
            return entered;
        }

        boolean trial() {
            return !revision.equals("v1");
        }
    }

    static Life life(LivingEntity body) {
        Life life = LIVES.get(body);
        if (life == null || life.body.get() != body || life.level != body.level().dimension()) {
            if (life != null && body instanceof ServerPlayer player) life.box.cancel(player, life);
            LIVES.remove(body);
            life = new Life(body);
            LIVES.put(body, life);
        }
        return life;
    }

    /**
     * Ignore ordinary wear and count. Check both hands, including a shield and pair eligibility.
     */
    private record Gear(int slot, ItemStack main, ItemStack off, boolean paired) {
        private static boolean same(ItemStack saved, ItemStack now) {
            if (saved.getItem() != now.getItem()) return false;
            // Adjust only the private copy. No allocation on ordinary ticks.
            if (saved.getDamageValue() != now.getDamageValue() && now.has(DataComponents.DAMAGE)) {
                saved.setDamageValue(now.getDamageValue());
            }
            return ItemStack.isSameItemSameComponents(saved, now);
        }

        static Gear read(ServerPlayer player, Gear previous) {
            int slot = player.getInventory().selected;
            ItemStack main = player.getMainHandItem();
            ItemStack off = player.getOffhandItem();
            boolean pair = !off.isEmpty() && DualWielding.of(player).isPresent();
            if (previous != null
                    && previous.slot == slot
                    && previous.paired == pair
                    && same(previous.main, main)
                    && same(previous.off, off)) return previous;
            return new Gear(slot, main.copy(), off.copy(), pair);
        }
    }

    public static MoveHeader identity(ServerPlayer player) {
        return observe(player).header();
    }

    static Life observe(ServerPlayer player) {
        Life life = life(player);
        Gear old = life.gear;
        life.gear = Gear.read(player, old);
        if (old != null && old != life.gear) {
            life.equipment++;
            if (life.trial()) invalidate(player, "swap");
            var receipt = life.box.receive(player, life, Command.SWAP, 0, 0, 0, 0);
            life.box.finish(player, life, receipt, Result.ACCEPTED);
        }
        if (life.trial() && (life.yaw != player.getYRot() || life.pitch != player.getXRot())) {
            life.yaw = player.getYRot();
            life.pitch = player.getXRot();
            var aim = life.box.receive(player, life, Command.AIM, 0, 0, 0, 0);
            life.box.finish(player, life, aim, Result.ACCEPTED);
        }
        return life;
    }

    /** Called by the policy that accepted an interruption, never by an unverified request. */
    public static void invalidate(ServerPlayer player, String reason) {
        Life life = life(player);
        life.generation++;
        if (reason.equals("guard")) life.holding = false;
        life.reason = reason;
        life.box.cancel(player, life);
    }

    /**
     * The server's selected bundle and support points. Unversioned graphs keep their own offset.
     */
    public static void pin(
            LivingEntity body, String revision, String entry, double offset, List<Anchor> anchors) {
        Life life = life(body);
        if (!life.revision.equals(revision) && body instanceof ServerPlayer player) {
            invalidate(player, "revision");
        }
        life.revision = revision;
        life.offset = life.trial() ? offset : Double.NaN;
        life.entry = life.trial() ? entry : "";
        life.anchors = List.copyOf(anchors);
    }

    public static void rollEvent(ServerPlayer player, int number, String reason) {
        Engine.of(player)
                .filter(r -> r.dodge() != null)
                .ifPresent(
                        r -> trace(player, r, number, true, reason, player.server.getTickCount()));
    }

    /** Record only a direction that passed the roll checks. Rolls still decides when it starts. */
    public static void rollDirection(ServerPlayer player, float x, float z) {
        life(player).direction = new Vec3(x, 0, z).normalize();
    }

    private record Status(
            long equipment,
            long generation,
            String revision,
            String entry,
            double offset,
            boolean holding,
            boolean rolling,
            double rollEnd,
            SnapshotMessage.Protection protection,
            Guard guard,
            List<Anchor> anchors) {
        static Status of(LivingEntity body, Life life) {
            if (body instanceof ServerPlayer player) {
                boolean rolling = Rolls.isRolling(player);
                Guard guard =
                        Blocks.isUp(player)
                                ? Guard.WEAPON
                                : player.isBlocking() ? Guard.SHIELD : Guard.DOWN;
                return new Status(
                        life.equipment,
                        life.generation,
                        life.revision,
                        life.entry,
                        life.offset,
                        life.holding,
                        rolling,
                        rolling ? Rolls.endsAt(player) : 0,
                        Rolls.protection(player),
                        guard,
                        life.anchors);
            }
            return new Status(
                    life.equipment,
                    life.generation,
                    life.revision,
                    life.entry,
                    life.offset,
                    false,
                    false,
                    0,
                    SnapshotMessage.Protection.NONE,
                    Guard.DOWN,
                    life.anchors);
        }
    }

    static SnapshotMessage snapshot(LivingEntity body, Run run, Footing footing) {
        Life life = life(body);
        Status status = Status.of(body, life);
        boolean active = run != null && footing != null;
        var movement =
                active && Rules.trial(run) && body instanceof ServerPlayer player
                        ? PlayerMoves.movement(player)
                        : null;
        long tick = active ? footing.tick() : body.level().getServer().getTickCount();
        return new SnapshotMessage(
                body.getId(),
                life.header(),
                tick,
                active ? footing.to() : Travel.stand(body),
                active ? footing.ground() : body.onGround(),
                status.holding,
                status.rolling,
                status.rollEnd,
                status.rolling ? life.direction : Vec3.ZERO,
                status.protection,
                status.guard,
                life.reason,
                life.anchors,
                active
                        ? Optional.of(
                                new SnapshotMessage.Active(
                                        about(body, run, footing, false),
                                        run.start(),
                                        run.tick(tick),
                                        life.entry,
                                        Double.isNaN(life.offset) ? run.part().from() : life.offset,
                                        run.timing(),
                                        movement == null ? 0 : movement.count((Player) body, run),
                                        movement != null && movement.hung()))
                        : Optional.empty());
    }

    private static SnapshotMessage current(LivingEntity body) {
        return snapshot(body, Engine.of(body).orElse(null), STOOD.get(body.getUUID()));
    }

    private static void status(ServerPlayer player) {
        Life life = observe(player);
        Status status = Status.of(player, life);
        if (!status.equals(life.last)) {
            life.last = status;
            tell(player, current(player));
        }
    }

    private Sync() {}

    public static void register() {
        // They arrive on the server's thread.
        ServerPlayNetworking.registerGlobalReceiver(
                InputMessage.TYPE, (message, context) -> Inbox.read(context.player(), message));
        ServerPlayNetworking.registerGlobalReceiver(
                SnapshotMessage.Request.TYPE,
                (message, context) -> {
                    ServerPlayer player = context.player();
                    Life life = observe(player);
                    long tick = player.server.getTickCount();
                    if (life.requested != tick) {
                        life.requested = tick;
                        send(player, current(player));
                    }
                });
        EntityTrackingEvents.START_TRACKING.register((seen, viewer) -> comes(viewer, seen));
        EntityTrackingEvents.STOP_TRACKING.register((seen, viewer) ->
                NEWCOMERS.removeIf(pair -> pair.seen == seen && pair.viewer == viewer));
        ServerTickEvents.START_SERVER_TICK.register(server -> Walk.before());
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER);
        ServerTickEvents.END_SERVER_TICK.register(
                AFTER,
                server -> {
                    server.getPlayerList().getPlayers().forEach(Sync::status);
                    late();
                    Walk.tick(server.getTickCount());
                    server.getPlayerList()
                            .getPlayers()
                            .forEach(player -> Past.remember(player, server.getTickCount()));
                    Past.tick(server.getTickCount());
                });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            LIVES.remove(handler.player);
            Walk.forget(handler.player);
            Past.forget(handler.player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STOOD.clear();
            TOLD.clear();
            NEWCOMERS.clear();
            LIVES.clear();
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
        life(body).enter(run);
        STOOD.put(body.getUUID(), footing);
        TOLD.put(body.getUUID(), footing.to().feet());
        if (body instanceof ServerPlayer player) {
            Walk.of(player).runs(run);
            Inbox.acted(player, run.action());
        }
        tell(body, about(body, run, footing, joined));
        tell(body, snapshot(body, run, footing));
    }

    // Send the first step and alternate thereafter. World tick parity used to shift
    // the first prediction correction by one full step on otherwise identical swings.
    static boolean turnSample(long tick, double start) {
        return (tick - (long) Math.floor(start)) % 2 == 1;
    }

    /**
     * The engine moved a body in a move for a tick. Players' games move a creature by its file, so
     * they only hear of what the file doesn't say: a wall, a fall or a push, and while it turns
     * after somebody, whom they see a little late.
     */
    static void stood(LivingEntity body, Run run, Footing footing) {
        Footing previous = STOOD.replace(body.getUUID(), footing);
        if (previous == null) {
            return;
        }
        Vec3 is = footing.to().feet();
        Vec3 told =
                TOLD.getOrDefault(body.getUUID(), footing.from().feet())
                        .add(Travel.wanted(run, footing.from(), footing.tick()));
        double at = run.tick(footing.tick());
        boolean turns =
                turnSample(footing.tick(), run.start())
                        && !run.step().isEmpty()
                        && run.part().turn().stream()
                                .anyMatch(turn -> at >= turn.first() && at <= turn.end() + 2);
        boolean drift = told.distanceTo(is) > ASTRAY;
        boolean faced =
                previous.to().yaw() != footing.to().yaw()
                        || previous.to().pitch() != footing.to().pitch();
        if (turns || drift || faced || previous.ground() != footing.ground())
            tell(body, snapshot(body, run, footing));
        if (turns || drift) {
            told = is;
            if (!(body instanceof Player)) tell(body, about(body, run, footing, false));
        }
        TOLD.put(body.getUUID(), told);
    }

    /**
     * A beat can precede the snapshot that numbers its visit. Never advance the wire clock here.
     */
    public static Live source(LivingEntity body, Run run) {
        Life life = life(body);
        Visit visit = life.visits.get(new Node(run));
        if (visit == null)
            visit =
                    new Visit(
                            life.actor,
                            life.generation,
                            run.action(),
                            life.action == run.action() ? life.visit + 1 : 1);
        return Live.server(
                body,
                new MoveHeader(
                        visit,
                        life.equipment,
                        life.revision,
                        life.box.acknowledged(),
                        life.box.graphAck()));
    }

    public static void entered(LivingEntity body, Run run) {
        source(body, run).enter(run, life(body).entry);
    }

    /** Both immediate and late judgments measure the same strike, once. */
    public static boolean strike(
            Fighter fighter, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        if (!Live.on()) {
            boolean hurt = victim != null && fighter.strike(run, blow, contact, victim);
            met(fighter, run, contact, hurt);
            return hurt;
        }
        Live live = source(fighter.body(), run);
        Live.Victim hit = Live.Victim.of(run, victim);
        LivingEntity target = hit.owner() instanceof LivingEntity living ? living : null;
        double health = target == null ? -1 : target.getHealth();
        double absorption = target == null ? -1 : target.getAbsorptionAmount();
        live.sweep(Kind.CONTACT, run, blow, hit, contact, contact.time());
        Judgment previous = current;
        Judgment judgment = new Judgment(contact);
        current = judgment;
        boolean hurt;
        try {
            hurt = victim != null && fighter.strike(run, blow, contact, victim);
        } finally {
            current = previous;
        }
        if (!judgment.result)
            live.result(Kind.RESULT, run, blow, hit, contact.time(), hurt, health, absorption);
        live.result(Kind.CUE, run, blow, hit, contact.time(), hurt, -1, -1);
        met(fighter, run, contact, hurt);
        return hurt;
    }

    public static void ground(LivingEntity body, Run run, GroundContact hit) {
        var live = source(body, run);
        if (Live.on()) live.ground(hit);
        tell(body, new GroundMessage(live.header().visit(), hit));
    }

    public static void met(Fighter fighter, Run run, Contact contact, boolean hurt) {
        LivingEntity body = fighter.body();
        // On the wire the time counts from the start of the node.
        Contact told =
                new Contact(
                        contact.attacker(),
                        contact.action(),
                        contact.blow(),
                        contact.side(),
                        contact.time() - run.start(),
                        contact.victim(),
                        contact.place());
        tell(body, new ContactMessage(told, hurt, Optional.of(life(body).enter(run))));
    }

    public static void over(Fighter fighter, Run run, End end) {
        LivingEntity body = fighter.body();
        STOOD.remove(body.getUUID());
        TOLD.remove(body.getUUID());
        int answered = 0;
        Tumble.Release release = null;
        if (body instanceof ServerPlayer player) {
            release = Walk.of(player).rests(end != End.DONE);
            answered = Inbox.answered(player);
        }
        Life life = life(body);
        Visit ended = life.enter(run);
        life.reason = end.name().toLowerCase(Locale.ROOT);
        life.anchors = List.of();
        tell(
                body,
                new EndMessage(
                        body.getId(),
                        answered,
                        run.action(),
                        end,
                        Optional.of(ended),
                        Optional.ofNullable(release)));
        tell(body, snapshot(body, null, null));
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

    public static void send(ServerPlayer to, CustomPacketPayload message) {
        // Without a connection there is only a body, such as in tests and of other mods.
        if (to.connection != null && ServerPlayNetworking.canSend(to, message.type())) {
            ServerPlayNetworking.send(to, message);
        }
    }

    /** Somebody comes into view. Their game hears of the body itself only later in this tick. */
    static void comes(ServerPlayer viewer, Entity seen) {
        if (seen instanceof ServerPlayer || STOOD.containsKey(seen.getUUID())) {
            NEWCOMERS.add(new Newcomer(viewer, seen));
        }
    }

    /** At the very end of a tick, after the engine. */
    static void late() {
        for (Newcomer newcomer : List.copyOf(NEWCOMERS)) {
            if (newcomer.seen instanceof LivingEntity body
                    && !newcomer.viewer.isRemoved()
                    && !body.isRemoved()
                    && body.level() == newcomer.viewer.level()) {
                send(newcomer.viewer, current(body));
                Footing footing = STOOD.get(body.getUUID());
                Engine.of(body)
                        .filter(run -> footing != null)
                        .ifPresent(run -> send(newcomer.viewer, about(body, run, footing, false)));
            }
        }
        NEWCOMERS.clear();
    }
}
