package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** The server supplies players and facts only when a date arrives or an operator asks. */
final class EventDirector {
    private static final Perf.Part COST = Perf.part("slop_events", "director");
    private final MinecraftServer server;
    private final EventBook book;
    final Director clock;
    private boolean enabled;

    EventDirector(MinecraftServer server, EventBook book, CompoundTag saved) {
        this.server = server;
        this.book = book;
        clock = load(saved);
        enabled = SlopEvents.CONFIG.get().director().enabled();
    }

    private Director load(CompoundTag saved) {
        if (!saved.isEmpty()) {
            try {
                return DirectorSave.read(saved.getCompound("director"));
            } catch (RuntimeException error) {
                SlopEvents.LOG.warn(
                        "Old or damaged director record in slop_events.dat. Starting a fresh schedule.");
                book.setDirty();
            }
        }
        return new Director(server.overworld().getSeed());
    }

    void reload() {
        boolean previous = enabled;
        enabled = SlopEvents.CONFIG.get().director().enabled();
        // Somebody could have joined, died or respawned while the clock was off.
        if (enabled && !previous) server.getPlayerList().getPlayers().forEach(this::protect);
    }

    void protect(ServerPlayer player) {
        var config = SlopEvents.CONFIG.get().director();
        if (!config.enabled()) return;
        clock.protectedUntil.merge(
                player.getUUID(), clock.now + config.protection() + 1, Math::max);
        book.setDirty();
    }

    void tick() {
        var config = SlopEvents.CONFIG.get().director();
        if (!config.enabled() || !clock.second(server.getPlayerCount() > 0)) return;
        COST.enter();
        try {
            book.setDirty();
            if (!clock.advance()) return;
            int pressure = pressure(config);
            clock.schedule(
                    config.pace().waiting(longest(Director.Kind.BIG), longest(Director.Kind.SMALL)),
                    pressure,
                    kind -> attempt(kind, config, pressure));
        } finally {
            COST.exit();
        }
    }

    private int longest(Director.Kind kind) {
        int wait = 0;
        for (var event : book.definitions.values()) {
            var entry = event.director();
            if (entry != null
                    && entry.kind() == kind
                    && !SlopEvents.CONFIG.get().disabled().contains(event.id()))
                wait = Math.max(wait, entry.waitSeconds());
        }
        return wait;
    }

    private String attempt(Director.Kind kind, DirectorSettings config, int pressure) {
        var look = new Look(config);
        var pick = clock.choose(kind, look.groups, group -> look.candidates(kind, group));
        if (pick == null) {
            if (kind == Director.Kind.SMALL && !clock.ticket.isEmpty()) {
                for (var group : look.groups) {
                    if (Collections.disjoint(clock.ticket, group)) continue;
                    long rest = clock.rest(group);
                    return rest > 0 ? "Group resting for " + rest + "s" : look.hold;
                }
                return "Waiting for selected group";
            }
            return look.hold;
        }
        var id = ResourceLocation.parse(pick.id());
        if (!book.start(id, look.player(pick.anchor()))) return "Start failed for " + id;
        book.running.get(id).pressure = pressure;
        clock.started(pick, look.groups, config.pace());
        return null;
    }

    private int pressure(DirectorSettings config) {
        return config.pressure(Facts.world(server).get(config.pressureFact()).count());
    }

    List<String> report() {
        var config = SlopEvents.CONFIG.get().director();
        var look = new Look(config);
        var lines = new ArrayList<String>();
        lines.add(
                "Director "
                        + (config.enabled() ? "on" : "off")
                        + " / played "
                        + clock.now
                        + "s / pressure +"
                        + pressure(config)
                        + "% / running "
                        + book.running.size()
                        + "/"
                        + config.maxRunning()
                        + " / groups "
                        + look.groups.size());
        for (var kind : Director.Kind.values()) {
            var date = clock.dates.get(kind);
            var pending = clock.waiting.get(kind);
            String when = date == null ? "unscheduled" : "in " + (date - clock.now) + "s";
            if (pending != null)
                when =
                        "waiting, "
                                + (pending.until() - clock.now)
                                + "s left / retry "
                                + when
                                + " / last check: "
                                + pending.reason();
            lines.add(kind + " / " + when + " / last " + clock.last.getOrDefault(kind, "none"));
        }
        book.problems.forEach((id, why) -> lines.add(id + " / " + why));
        for (var event : book.definitions.values()) {
            if (book.problems.containsKey(event.id())) continue;
            var entry = event.director();
            String why = look.unavailable(event);
            if (why == null) {
                why = look.hold;
                for (var group : look.groups) {
                    var anchor = look.anchor(event, group);
                    if (anchor != null) {
                        why = "eligible near " + anchor.getScoreboardName();
                        break;
                    }
                    why = look.hold;
                }
            }
            String label = entry == null ? "" : entry.kind() + " weight " + entry.weight() + " / ";
            lines.add(event.id() + " / " + label + why);
        }
        return lines;
    }

    private final class Look {
        final DirectorSettings config;
        final List<List<UUID>> groups;
        final Map<UUID, Map<Integer, Boolean>> bosses = new HashMap<>();
        String hold;
        boolean checkedAnchor;

        Look(DirectorSettings config) {
            this.config = config;
            var players = new ArrayList<Director.Member>();
            for (var p : server.getPlayerList().getPlayers())
                if (p.isAlive() && p.gameMode.isSurvival())
                    players.add(
                            new Director.Member(
                                    p.getUUID(),
                                    p.serverLevel().dimension().location().toString(),
                                    p.getX(),
                                    p.getY(),
                                    p.getZ()));
            groups = Director.groups(players, config.groupRadius());
            hold =
                    groups.isEmpty()
                            ? "Needs a living survival or adventure player"
                            : "No matching event or all groups resting";
        }

        ServerPlayer player(UUID id) {
            return server.getPlayerList().getPlayer(id);
        }

        List<Director.Choice> candidates(Director.Kind kind, List<UUID> group) {
            var choices = new ArrayList<Director.Choice>();
            for (var event : book.definitions.values()) {
                var entry = event.director();
                if (entry == null || entry.kind() != kind) continue;
                var why = unavailable(event);
                if (why != null) {
                    if (!checkedAnchor) hold = why;
                    continue;
                }
                checkedAnchor = true;
                var anchor = anchor(event, group);
                if (anchor != null)
                    choices.add(
                            new Director.Choice(event.id().toString(), entry, anchor.getUUID()));
            }
            return choices;
        }

        @Nullable
        String unavailable(EventDefinition event) {
            var id = event.id();
            if (SlopEvents.CONFIG.get().disabled().contains(id))
                return "Disabled in slop_events.json";
            if (event.director() == null) return "No director entry";
            if (book.running.containsKey(id)) return "Already running";
            var until = clock.pauses.get(id.toString());
            if (until != null) return "Paused for " + (until - clock.now) + "s";
            if (book.running.size() >= config.maxRunning()) return "Running limit reached";
            return null;
        }

        @Nullable
        ServerPlayer anchor(EventDefinition event, List<UUID> group) {
            if (event.director().kind() == Director.Kind.SMALL && clock.rest(group) > 0) {
                hold = "Group resting for " + clock.rest(group) + "s";
                return null;
            }
            boolean selected =
                    event.director().kind() == Director.Kind.SMALL && !clock.ticket.isEmpty();
            if (selected && Collections.disjoint(group, clock.ticket)) {
                hold = "Waiting for selected group";
                return null;
            }
            for (var id : group) {
                if (selected && !clock.ticket.contains(id)) continue;
                var player = player(id);
                var why = blocked(event, player);
                if (why == null) return player;
                hold = why;
            }
            return null;
        }

        @Nullable
        String blocked(EventDefinition event, ServerPlayer p) {
            if (Held.is(p)) return "Player held or downed";
            var level = p.serverLevel();
            var center = p.blockPosition();
            for (var other : level.players()) {
                if (!center.closerToCenterThan(
                        other.position(), Math.max(event.radius(), config.groupRadius()))) continue;
                var until = clock.protectedUntil.get(other.getUUID());
                if (!other.isAlive()) return "Death nearby";
                if (until != null) return "Player protected for " + (until - clock.now) + "s";
            }
            for (var run : book.running.values()) {
                if (event.big() && run.event.quiet()) continue;
                if (run.level == level
                        && center.closerThan(run.origin, event.radius() + run.event.radius()))
                    return "Overlaps " + run.event.id();
            }
            var why = book.blocked(event.id(), p);
            if (why != null) return why;
            int radius = Math.max(config.bossRadius(), event.radius());
            if (bosses.computeIfAbsent(p.getUUID(), ignored -> new HashMap<>())
                    .computeIfAbsent(radius, range -> bossNearby(p, range))) return "Boss nearby";
            return null;
        }
    }

    static boolean bossNearby(ServerPlayer p, int radius) {
        return !p.serverLevel()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        p.getBoundingBox().inflate(radius),
                        mob ->
                                mob.isAlive()
                                        && (Effects.isBoss(mob)
                                                || mob.getType() == EntityType.WITHER
                                                || mob.getType() == EntityType.ENDER_DRAGON))
                .isEmpty();
    }
}
