package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.Nullable;

record EventDefinition(
        ResourceLocation id,
        String source,
        String name,
        @Nullable ResourceLocation trigger,
        @Nullable Director.Entry director,
        Requirements conditions,
        @Nullable ResourceLocation sky,
        boolean skyEverywhere,
        boolean preventSleep,
        boolean sunrise,
        int radius,
        int graceSeconds,
        List<Phase> phases,
        int limit,
        boolean requireClear,
        ResourceLocation signal,
        @Nullable ResourceLocation reward,
        boolean quiet) {

    boolean big() {
        return director != null && director.kind() == Director.Kind.BIG;
    }

    /** Blocks. From any place in a dimension to any other. */
    static final int EVERYWHERE = 100_000_000;

    record Phase(
            String name,
            int ticks,
            int untilTime,
            boolean clear,
            boolean hasSwarm,
            boolean fights,
            @Nullable Condition until,
            List<SceneDefinition.Timed> steps,
            List<Supplier<EventActions.Action>> actions) {}

    static EventDefinition read(MinecraftServer server, ResourceLocation id, JsonObject json) {
        var f =
                new Fields(
                        json,
                        "name",
                        "trigger",
                        "director",
                        "conditions",
                        "sky",
                        "sky_everywhere",
                        "prevent_sleep",
                        "radius",
                        "grace_seconds",
                        "phases",
                        "end",
                        "reward",
                        "quiet");
        // Scheduling edits do not change a run already in progress.
        var content = json.deepCopy();
        content.remove("director");
        String source = content.toString();
        if (source.length() > 20000) throw new IllegalArgumentException("Event too large");
        var requirements =
                Requirements.read(
                        server,
                        json.has("conditions")
                                ? json.getAsJsonObject("conditions")
                                : new JsonObject());
        var phases = new ArrayList<Phase>();
        if (!json.has("phases") || !json.get("phases").isJsonArray())
            throw new IllegalArgumentException("Expected phases array");
        for (var phase : json.getAsJsonArray("phases"))
            phases.add(readPhase(phase.getAsJsonObject()));
        if (phases.isEmpty()) throw new IllegalArgumentException("Missing phases");
        var end =
                new Fields(
                        json.has("end") ? json.getAsJsonObject("end") : new JsonObject(),
                        "ticks",
                        "sunrise",
                        "signal",
                        "success");
        boolean requireClear =
                end.json().has("success")
                        ? switch (end.text("success")) {
                            case "clear" -> true;
                            case "survive" -> false;
                            default ->
                                    throw new IllegalArgumentException("Expected clear or survive");
                        }
                        : phases.stream().anyMatch(Phase::hasSwarm);
        if (f.flag("sky_everywhere") && !json.has("sky"))
            throw new IllegalArgumentException("sky_everywhere needs a sky");
        var reward = f.optional("reward");
        if (reward != null && !LootBags.exists(reward))
            throw new IllegalArgumentException("Unknown reward " + reward);
        return new EventDefinition(
                id,
                source,
                json.has("name") ? f.text("name") : id.toString(),
                f.optional("trigger"),
                json.has("director") ? director(json.getAsJsonObject("director")) : null,
                requirements,
                f.optional("sky"),
                f.flag("sky_everywhere"),
                f.flag("prevent_sleep"),
                end.flag("sunrise"),
                f.number("radius", 8, 1024, 48),
                f.number("grace_seconds", 0, 3600, 10),
                List.copyOf(phases),
                end.number("ticks", 1, 10000000, 10000000),
                requireClear,
                end.json().has("signal") ? end.id("signal") : SlopEvents.id("event_ended"),
                reward,
                f.flag("quiet"));
    }

    /** How far its sky and what else belongs to it reach. The fight stays within the radius. */
    int reach() {
        return skyEverywhere ? EVERYWHERE : radius;
    }

    /** Its creatures vanish on peaceful difficulty, so it can't run there. */
    boolean unfit(ServerLevel level) {
        return level.getDifficulty() == Difficulty.PEACEFUL
                && phases.stream().anyMatch(Phase::fights);
    }

    private static Director.Entry director(JsonObject json) {
        var fields = new Fields(json, "kind", "weight", "pause_seconds", "wait_seconds");
        var kind =
                switch (fields.text("kind")) {
                    case "big" -> Director.Kind.BIG;
                    case "small" -> Director.Kind.SMALL;
                    default -> throw new IllegalArgumentException("Expected big or small");
                };
        int wait = fields.number("wait_seconds", 0, 86400, 0);
        if (wait % Director.RETRY != 0)
            throw new IllegalArgumentException("Expected wait_seconds in whole five seconds");
        return new Director.Entry(
                kind,
                fields.number("weight", 1, 1000000, 1),
                fields.number("pause_seconds", 0, 1200000, 0),
                wait);
    }

    private static Phase readPhase(JsonObject json) {
        var f =
                new Fields(
                        json, "name", "ticks", "until_time", "until", "scene", "title", "actions");
        var steps = new ArrayList<SceneDefinition.Timed>();
        var scene = f.optional("scene");
        if (scene != null) {
            var def = Scenes.definitions().get(scene);
            if (def == null) throw new IllegalArgumentException("Unknown scene " + scene);
            Scenes.checkPresentation(def.steps());
            steps.addAll(def.steps());
        }
        if (json.has("title"))
            steps.add(
                    new SceneDefinition.Timed(
                            0,
                            false,
                            new TitleStep(
                                    Component.literal(f.text("title")),
                                    Optional.empty(),
                                    3,
                                    0.5,
                                    Optional.empty())));
        boolean swarm = false;
        boolean fights = false;
        var actions = new ArrayList<Supplier<EventActions.Action>>();
        if (json.has("actions"))
            for (var entry : json.getAsJsonArray("actions")) {
                var options = entry.getAsJsonObject().deepCopy();
                var type = new Fields(options).id("id");
                options.remove("id");
                swarm |= type.equals(SlopEvents.id("swarm"));
                fights |=
                        swarm
                                || type.equals(SlopEvents.id("wave"))
                                || type.equals(SlopEvents.id("second_campfire"));
                actions.add(EventActions.read(type, options));
            }
        boolean clear =
                json.has("until")
                        && json.get("until").isJsonPrimitive()
                        && f.text("until").equals("clear");
        Condition until =
                !clear && json.has("until")
                        ? Condition.CODEC.parse(JsonOps.INSTANCE, json.get("until")).getOrThrow()
                        : null;
        return new Phase(
                f.text("name"),
                f.number("ticks", 1, 10000000, 0),
                json.has("until_time") ? f.number("until_time", 0, 23999, -1) : -1,
                clear,
                swarm,
                fights,
                until,
                List.copyOf(steps),
                List.copyOf(actions));
    }
}
