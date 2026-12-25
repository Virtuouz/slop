package io.github.virtuouz.slop.core.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.condition.Condition.Outcome;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/**
 * The conditions and how they are read. Reading is strict, as a misspelt field that was ignored
 * would quietly open a gate early.
 */
public final class Conditions {
    public static final Codec<Condition> CODEC =
            Codec.PASSTHROUGH.comapFlatMap(
                    data -> {
                        try {
                            return DataResult.success(
                                    read(data.convert(JsonOps.INSTANCE).getValue()));
                        } catch (IllegalArgumentException
                                | IllegalStateException
                                | UnsupportedOperationException e) {
                            return DataResult.error(e::getMessage);
                        }
                    },
                    condition -> new Dynamic<>(JsonOps.INSTANCE, ((Node) condition).write()));

    /** Our own mods, whose facts carry their mod ID as namespace. */
    private static final String OURS = "slop_";

    private Conditions() {}

    /**
     * Whether it holds or still could, with the facts that {@code never} names not to come any
     * more. Those of them that are asked for are added to {@code inTheWay}.
     */
    static boolean canBeMet(
            Condition condition,
            MinecraftServer server,
            Predicate<ResourceLocation> never,
            Set<ResourceLocation> inTheWay) {
        return ((Node) condition).canBeMet(server, never, inTheWay);
    }

    private abstract static class Node implements Condition {
        // The mods its author named; without them it can't be met.
        private final Set<String> needs;

        Node(Set<String> needs) {
            this.needs = needs;
        }

        @Override
        public final Outcome test(MinecraftServer server, @Nullable UUID player) {
            Outcome outcome = ask(server, player);
            // What has happened stays true, also once its mod is gone.
            if (outcome != Outcome.MET && !needs.stream().allMatch(Conditions::installed)) {
                return Outcome.LEFT_OUT;
            }
            return outcome;
        }

        abstract Outcome ask(MinecraftServer server, @Nullable UUID player);

        // "not" is taken to be possible, as is what nobody says never happens.
        boolean canBeMet(
                MinecraftServer server,
                Predicate<ResourceLocation> never,
                Set<ResourceLocation> inTheWay) {
            return true;
        }

        abstract void writeInto(JsonObject json);

        final JsonObject write() {
            JsonObject json = new JsonObject();
            writeInto(json);
            if (!needs.isEmpty()) {
                JsonArray mods = new JsonArray();
                needs.forEach(mods::add);
                json.add("needs", mods);
            }
            return json;
        }
    }

    private static final class HasFact extends Node {
        private final ResourceLocation fact;
        private final long atLeast;
        private final boolean ofPlayer;

        HasFact(Set<String> needs, ResourceLocation fact, long atLeast, boolean ofPlayer) {
            super(needs);
            this.fact = fact;
            this.atLeast = atLeast;
            this.ofPlayer = ofPlayer;
        }

        @Override
        Outcome ask(MinecraftServer server, @Nullable UUID player) {
            long count = 0;
            if (!ofPlayer) {
                count = Facts.world(server).get(fact).count();
            } else if (player != null) {
                count = Facts.player(server, player).get(fact).count();
            }
            if (count >= atLeast) {
                return Outcome.MET;
            }
            String mod = fact.getNamespace();
            return mod.startsWith(OURS) && !installed(mod) ? Outcome.LEFT_OUT : Outcome.UNMET;
        }

        @Override
        boolean canBeMet(
                MinecraftServer server,
                Predicate<ResourceLocation> never,
                Set<ResourceLocation> inTheWay) {
            if (test(server, null) == Outcome.MET || !never.test(fact)) {
                return true;
            }
            inTheWay.add(fact);
            return false;
        }

        @Override
        void writeInto(JsonObject json) {
            json.addProperty("fact", fact.toString());
            if (atLeast != 1) {
                json.addProperty("at_least", atLeast);
            }
            if (ofPlayer) {
                json.addProperty("whose", "player");
            }
        }
    }

    /** At least so many of them, or all there are if mods that are gone leave fewer. */
    private static final class Several extends Node {
        // "all", "any" or "of", which says how many is enough.
        private final String kind;
        private final int enough;
        private final List<Node> of;

        Several(Set<String> needs, String kind, int enough, List<Node> of) {
            super(needs);
            this.kind = kind;
            this.enough = enough;
            this.of = of;
        }

        @Override
        Outcome ask(MinecraftServer server, @Nullable UUID player) {
            int met = 0;
            int there = 0;
            for (Node node : of) {
                Outcome outcome = node.test(server, player);
                if (outcome != Outcome.LEFT_OUT) {
                    there++;
                    if (outcome == Outcome.MET) {
                        met++;
                    }
                }
            }
            if (there == 0) {
                return Outcome.LEFT_OUT;
            }
            return met >= Math.min(enough, there) ? Outcome.MET : Outcome.UNMET;
        }

        @Override
        boolean canBeMet(
                MinecraftServer server,
                Predicate<ResourceLocation> never,
                Set<ResourceLocation> inTheWay) {
            int possible = 0;
            int there = 0;
            for (Node node : of) {
                if (node.test(server, null) != Outcome.LEFT_OUT) {
                    there++;
                    if (node.canBeMet(server, never, inTheWay)) {
                        possible++;
                    }
                }
            }
            return possible >= Math.min(enough, there);
        }

        @Override
        void writeInto(JsonObject json) {
            JsonArray list = new JsonArray();
            of.forEach(node -> list.add(node.write()));
            if (kind.equals("of")) {
                json.addProperty("at_least", enough);
            }
            json.add(kind, list);
        }
    }

    private static final class Not extends Node {
        private final Node node;

        Not(Set<String> needs, Node node) {
            super(needs);
            this.node = node;
        }

        @Override
        Outcome ask(MinecraftServer server, @Nullable UUID player) {
            return switch (node.test(server, player)) {
                case MET -> Outcome.UNMET;
                case UNMET -> Outcome.MET;
                case LEFT_OUT -> Outcome.LEFT_OUT;
            };
        }

        @Override
        void writeInto(JsonObject json) {
            json.add("not", node.write());
        }
    }

    private static boolean installed(String mod) {
        return FabricLoader.getInstance().isModLoaded(mod);
    }

    private static Node read(JsonElement element) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("A condition is an object, not " + element);
        }
        JsonObject json = element.getAsJsonObject();
        Set<String> needs = new LinkedHashSet<>();
        JsonElement named = json.get("needs");
        if (named instanceof JsonArray mods) {
            mods.forEach(mod -> needs.add(string(mod)));
        } else if (named != null) {
            needs.add(string(named));
        }
        if (json.has("fact")) {
            only(json, "fact", "at_least", "whose");
            ResourceLocation fact = ResourceLocation.tryParse(string(json.get("fact")));
            if (fact == null) {
                throw new IllegalArgumentException("Not a fact ID: " + json.get("fact"));
            }
            String whose = json.has("whose") ? string(json.get("whose")) : "world";
            if (!whose.equals("world") && !whose.equals("player")) {
                throw new IllegalArgumentException("whose is world or player, not " + whose);
            }
            long atLeast = json.has("at_least") ? number(json.get("at_least")) : 1;
            return new HasFact(needs, fact, atLeast, whose.equals("player"));
        }
        if (json.has("of")) {
            only(json, "of", "at_least");
            if (!json.has("at_least")) {
                throw new IllegalArgumentException("\"of\" needs \"at_least\"");
            }
            List<Node> of = list(json.get("of"));
            long enough = number(json.get("at_least"));
            if (enough > of.size()) {
                throw new IllegalArgumentException(
                        "at_least " + enough + " of " + of.size() + " could never be met");
            }
            return new Several(needs, "of", (int) enough, of);
        }
        if (json.has("all")) {
            only(json, "all");
            List<Node> all = list(json.get("all"));
            return new Several(needs, "all", all.size(), all);
        }
        if (json.has("any")) {
            only(json, "any");
            return new Several(needs, "any", 1, list(json.get("any")));
        }
        if (json.has("not")) {
            only(json, "not");
            return new Not(needs, read(json.get("not")));
        }
        throw new IllegalArgumentException("Needs one of fact, of, all, any, not: " + json);
    }

    private static void only(JsonObject json, String... fields) {
        Set<String> unknown = new LinkedHashSet<>(json.keySet());
        unknown.removeAll(List.of(fields));
        unknown.remove("needs");
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown fields " + unknown + " in " + json);
        }
    }

    private static List<Node> list(JsonElement element) {
        if (!(element instanceof JsonArray array) || array.isEmpty()) {
            throw new IllegalArgumentException("Needs a list with something in it: " + element);
        }
        List<Node> nodes = new ArrayList<>();
        array.forEach(each -> nodes.add(read(each)));
        return List.copyOf(nodes);
    }

    private static String string(JsonElement element) {
        if (element instanceof JsonPrimitive primitive && primitive.isString()) {
            return primitive.getAsString();
        }
        throw new IllegalArgumentException("Not a text: " + element);
    }

    private static long number(JsonElement element) {
        if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double number = primitive.getAsDouble();
            if (number >= 1 && number == Math.floor(number)) {
                return primitive.getAsLong();
            }
        }
        throw new IllegalArgumentException("Not a whole number of 1 or more: " + element);
    }
}
