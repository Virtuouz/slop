package io.github.virtuouz.slop.events;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** One book per server. Files are resolved after all core data has loaded. */
final class EventBook extends SavedData {
    private static final Perf.Part COST = Perf.part("slop_events", "running events");
    private static final Gson GSON = new Gson();
    private static final Map<ResourceLocation, String> REPORTED = new HashMap<>();

    static void forgetReports() {
        REPORTED.clear();
    }

    private final MinecraftServer server;
    final Map<ResourceLocation, EventDefinition> definitions = new TreeMap<>();
    final Map<ResourceLocation, EventRun> running = new LinkedHashMap<>();
    final Map<ResourceLocation, String> problems = new TreeMap<>();
    private final Map<ResourceLocation, List<ResourceLocation>> triggers = new HashMap<>();
    final Map<ResourceLocation, String> lastFailures = new HashMap<>();
    final EventDirector director;
    final Home.Cache homes = new Home.Cache();
    final Approach.Budget paths = new Approach.Budget();
    int tickNumber;
    private boolean stopping;

    EventBook(MinecraftServer server, CompoundTag saved) {
        this.server = server;
        director = new EventDirector(server, this, saved);
        reload();
        var list = saved.getList("runs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var tag = list.getCompound(i);
            var id = ResourceLocation.tryParse(tag.getString("event"));
            if (id == null) continue;
            try {
                var event = definitions.get(id);
                if (!matches(event, tag.getString("source"))) continue;
                var dimension =
                        ResourceKey.create(
                                Registries.DIMENSION,
                                ResourceLocation.parse(tag.getString("dimension")));
                var level = server.getLevel(dimension);
                if (level == null)
                    throw new IllegalArgumentException("Missing dimension " + dimension.location());
                running.put(id, EventRun.load(this, event, level, tag));
            } catch (RuntimeException error) {
                SlopEvents.LOG.error("Cannot resume {}", id, error);
            }
        }
        if (!list.isEmpty()) setDirty();
    }

    static EventBook of(MinecraftServer server) {
        return server.overworld()
                .getDataStorage()
                .computeIfAbsent(
                        new SavedData.Factory<>(
                                () -> new EventBook(server, new CompoundTag()),
                                (tag, registries) -> new EventBook(server, tag),
                                null),
                        "slop_events");
    }

    private boolean matches(@Nullable EventDefinition event, String source) {
        return event != null
                && event.source().equals(source)
                && !SlopEvents.CONFIG.get().disabled().contains(event.id());
    }

    void reload() {
        director.reload();
        definitions.clear();
        lastFailures.clear();
        triggers.clear();
        problems.clear();
        var names = FileToIdConverter.json("slop_event");
        names.listMatchingResources(server.getResourceManager())
                .forEach((file, resource) -> {
                    var id = names.fileToId(file);
                    try (var reader = new JsonReader(resource.openAsReader())) {
                        var json = GSON.getAdapter(JsonObject.class).read(reader);
                        if (reader.peek() != JsonToken.END_DOCUMENT)
                            throw new IllegalArgumentException("Trailing text");
                        add(EventDefinition.read(server, id, json));
                    } catch (IOException | RuntimeException error) {
                        var message = error.toString();
                        problems.put(id, message);
                        if (!message.equals(REPORTED.put(id, message)))
                            SlopEvents.LOG.error("Event {} disabled: {}", file, message);
                    }
                });
        for (var run : List.copyOf(running.values())) {
            if (!matches(definitions.get(run.event.id()), run.event.source())) stop(run, false);
            else run.refreshSky();
        }
    }

    void add(EventDefinition event) {
        definitions.put(event.id(), event);
        if (event.trigger() != null && !SlopEvents.CONFIG.get().disabled().contains(event.id()))
            triggers.computeIfAbsent(event.trigger(), ignored -> new ArrayList<>()).add(event.id());
    }

    @Nullable
    String reason(ResourceLocation id, @Nullable ServerPlayer anchor) {
        var blocked = blocked(id, anchor);
        var last = lastFailures.get(id);
        if (last == null) return blocked;
        return blocked == null ? last + " You can retry here." : blocked + " / " + last;
    }

    @Nullable
    String blocked(ResourceLocation id, @Nullable ServerPlayer anchor) {
        if (stopping) return "Server is stopping";
        if (problems.containsKey(id)) return problems.get(id);
        var event = definitions.get(id);
        if (event == null) return "Unknown event " + id;
        if (SlopEvents.CONFIG.get().disabled().contains(id)) return "Disabled in slop_events.json";
        if (running.containsKey(id)) return "Already running";
        if (anchor == null) return "Needs an online player";
        if (event.unfit(anchor.serverLevel())) return "Peaceful difficulty";
        if (event.quiet())
            for (var run : running.values())
                if (run.level == anchor.serverLevel()
                        && crowds(run.event, run.origin, event, anchor.blockPosition()))
                    return "During " + run.event.name();
        return event.conditions().reason(anchor, event.radius());
    }

    /**
     * Whether a big event leaves no room for an encounter. One that changes the sky leaves none
     * anywhere in its dimension.
     */
    private static boolean crowds(
            EventDefinition big, BlockPos center, EventDefinition small, BlockPos pos) {
        return !big.quiet()
                && (big.sky() != null
                        || big.big() && center.closerThan(pos, big.radius() + small.radius()));
    }

    boolean start(ResourceLocation id, ServerPlayer anchor) {
        if (blocked(id, anchor) != null) return false;
        lastFailures.remove(id);
        // A big event sweeps encounters aside instead of waiting for them.
        var event = definitions.get(id);
        for (var run : List.copyOf(running.values()))
            if (run.event.quiet()
                    && run.level == anchor.serverLevel()
                    && crowds(event, anchor.blockPosition(), run.event, run.origin))
                stop(run, false);
        running.put(
                id,
                new EventRun(
                        this,
                        definitions.get(id),
                        UUID.randomUUID(),
                        anchor.serverLevel(),
                        anchor.blockPosition(),
                        anchor.getUUID()));
        setDirty();
        tell(WorldEvents.STARTED, running.get(id));
        return true;
    }

    private static void tell(Event<WorldEvents.Change> change, EventRun run) {
        change.invoker().changed(run.level, run.event.id(), run.origin, run.event.reach());
    }

    boolean running(ServerLevel level, ResourceLocation id, @Nullable BlockPos pos) {
        var run = running.get(id);
        return run != null
                && run.level == level
                && (pos == null
                        || run.origin.closerToCenterThan(pos.getCenter(), run.event.reach()));
    }

    void signal(Signal signal) {
        var ids = triggers.get(signal.id());
        if (ids == null || stopping) return;
        for (var id : ids) {
            for (var player : server.getPlayerList().getPlayers()) {
                if (!signal.players().isEmpty() && !signal.players().contains(player.getUUID()))
                    continue;
                if (start(id, player)) break;
            }
        }
    }

    void fought(UUID run, ServerPlayer player) {
        if (player.isSpectator()) return;
        for (var current : running.values())
            if (current.run.equals(run) && current.level == player.serverLevel()) {
                current.fought(player.getUUID());
                setDirty();
            }
    }

    void wakeSleepers() {
        for (var run : running.values()) {
            if (!run.event.preventSleep()) continue;
            for (var player : run.level.players()) {
                if (!player.isSleeping()) continue;
                player.stopSleepInBed(true, true);
                player.displayClientMessage(
                        Component.literal(
                                "Sleep is disabled during this event: " + run.event.name()),
                        true);
            }
        }
    }

    void tick() {
        // The host's disconnect can halt the integrated server during its last tick.
        // Keep the run for the shutdown save instead of cancelling on an empty player list.
        if (stopping || !server.isRunning() || !server.tickRateManager().runsNormally()) return;
        director.tick();
        if (running.isEmpty()) return;
        COST.enter();
        try {
            tickNumber++;
            paths.tick();
            for (var run : List.copyOf(running.values())) {
                try {
                    var result = run.tick();
                    if (result != EventRun.Result.RUNNING) finish(run, result);
                } catch (RuntimeException error) {
                    var id = run.event.id();
                    problems.put(id, error.toString());
                    if (!error.toString().equals(REPORTED.put(id, error.toString())))
                        SlopEvents.LOG.error("Event {} disabled", id, error);
                    stop(run, false);
                }
            }
            setDirty();
        } finally {
            COST.exit();
        }
    }

    void skip(EventRun run) {
        var result = run.advance();
        if (result != EventRun.Result.RUNNING) finish(run, result);
        setDirty();
    }

    private void finish(EventRun run, EventRun.Result result) {
        if (result == EventRun.Result.SUNRISE) {
            for (var player : run.watching)
                player.sendSystemMessage(
                        Component.literal("The sun rises. The attackers withdraw."));
            stop(run, false);
            return;
        }
        if (result == EventRun.Result.PEACE) {
            for (var player : run.watching)
                player.sendSystemMessage(
                        Component.literal(run.event.name() + " ends on peaceful difficulty."));
            stop(run, false);
            return;
        }
        var failure = run.waves.failure();
        if (result != EventRun.Result.EMPTY && failure != null) {
            var id = run.event.id();
            String reason = "Last run cancelled. " + failure;
            lastFailures.put(id, reason);
            for (var player : run.watching)
                player.sendSystemMessage(Component.literal(reason + " No rewards earned."));
            SlopEvents.LOG.warn("Event {} at {}: {}", id, run.origin, reason);
        }
        boolean success =
                (result == EventRun.Result.COMPLETE || result == EventRun.Result.TOLD)
                        && failure == null
                        && !run.unearned();
        if (success && run.event.requireClear() && !run.waves.clear()) {
            success = false;
            for (var player : run.watching)
                player.sendSystemMessage(
                        Component.literal("The attackers retreat. No rewards earned."));
        }
        stop(run, success);
    }

    void stop(EventRun run, boolean success) {
        if (!running.remove(run.event.id(), run)) return;
        setDirty();
        if (success && !run.event.quiet())
            for (var player : run.watching)
                player.sendSystemMessage(Component.literal(run.event.name() + " survived."));
        run.release();
        tell(WorldEvents.ENDED, run);
        if (success) {
            var participants = run.participants();
            if (run.event.reward() != null)
                for (var player : participants)
                    LootBags.victory(server, player, run.event.reward(), run.event.id());
            Signals.send(
                    server,
                    new Signal(
                            run.event.signal(),
                            Map.of("event", run.event.id().toString(), "outcome", "survived"),
                            participants));
        }
    }

    void shutdown() {
        stopping = true;
        running.values().forEach(EventRun::release);
        if (!running.isEmpty()) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        running.values().forEach(run -> list.add(run.save()));
        tag.put("runs", list);
        tag.put("director", DirectorSave.write(director.clock));
        return tag;
    }
}
