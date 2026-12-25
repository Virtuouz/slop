package io.github.virtuouz.slop.core.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/** Which signal is remembered as which fact, read from all data packs. */
public final class FactRules extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    // {key}, {key.namespace} or {key.path}.
    private static final Pattern PLACEHOLDER =
            Pattern.compile("\\{([a-z0-9_]+)(?:\\.(namespace|path))?}");
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private static volatile Map<ResourceLocation, Rule> rules = Map.of();

    private enum Keeper implements StringRepresentable {
        BOTH("both"),
        WORLD("world"),
        PLAYERS("players");

        private final String name;

        Keeper(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private record Rule(
            ResourceLocation signal, Map<String, String> where, List<String> facts, Keeper to) {
        private static final Codec<String> TEMPLATE =
                Codec.STRING.validate(template -> {
                    String example = PLACEHOLDER.matcher(template).replaceAll("x");
                    return example.contains(":") && ResourceLocation.tryParse(example) != null
                            ? DataResult.success(template)
                            : DataResult.error(() -> "Not a fact ID: " + template);
                });

        private static final Codec<Rule> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("signal")
                                                .forGetter(Rule::signal),
                                        Codec.unboundedMap(Codec.STRING, Codec.STRING)
                                                .optionalFieldOf("where", Map.of())
                                                .forGetter(Rule::where),
                                        TEMPLATE.listOf().fieldOf("facts").forGetter(Rule::facts),
                                        StringRepresentable.fromEnum(Keeper::values)
                                                .optionalFieldOf("to", Keeper.BOTH)
                                                .forGetter(Rule::to))
                                .apply(i, Rule::new));

        private boolean matches(Signal sent) {
            return signal.equals(sent.id())
                    && sent.values().entrySet().containsAll(where.entrySet());
        }
    }

    public FactRules() {
        super(new Gson(), "slop_fact");
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "facts");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, Rule> read = new TreeMap<>();
        files.forEach((id, json) ->
                Rule.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .ifSuccess(rule -> read.put(id, rule))
                        .ifError(error ->
                                SlopCore.LOGGER.error(
                                        "Fact file {} can't be loaded: {}", id, error.message())));
        rules = read;
        LOGGED.clear();
    }

    /** The files that were read. */
    public static Set<ResourceLocation> loaded() {
        return Set.copyOf(rules.keySet());
    }

    /** Each fact once, however many files name it. */
    public static void record(MinecraftServer server, Signal signal) {
        Set<ResourceLocation> world = new LinkedHashSet<>();
        Set<ResourceLocation> players = new LinkedHashSet<>();
        collect(signal, world, players);
        world.forEach(Facts.world(server)::record);
        for (UUID player : signal.players()) {
            players.forEach(Facts.player(server, player)::record);
        }
    }

    /**
     * For something that happened before anybody kept count: records, in the world only, the facts
     * of this signal that it doesn't have yet. Listeners aren't told.
     */
    static void catchUp(MinecraftServer server, Signal signal) {
        Set<ResourceLocation> world = new LinkedHashSet<>();
        collect(signal, world, new LinkedHashSet<>());
        Facts facts = Facts.world(server);
        world.stream().filter(id -> !facts.happened(id)).forEach(facts::record);
    }

    private static void collect(
            Signal signal, Set<ResourceLocation> world, Set<ResourceLocation> players) {
        rules.forEach((file, rule) -> {
            if (!rule.matches(signal)) {
                return;
            }
            for (String template : rule.facts()) {
                ResourceLocation id = fill(template, signal.values());
                if (id == null) {
                    if (LOGGED.add(file + " " + template)) {
                        SlopCore.LOGGER.error(
                                "Fact file {}: \"{}\" can't be filled from the signal {} {}",
                                file,
                                template,
                                signal.id(),
                                signal.values());
                    }
                    continue;
                }
                if (rule.to() != Keeper.PLAYERS) {
                    world.add(id);
                }
                if (rule.to() != Keeper.WORLD) {
                    players.add(id);
                }
            }
        });
    }

    private static @Nullable ResourceLocation fill(String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder filled = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            if (value == null) {
                return null;
            }
            String part = matcher.group(2);
            if (part != null) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id == null) {
                    return null;
                }
                value = part.equals("path") ? id.getPath() : id.getNamespace();
            }
            matcher.appendReplacement(filled, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(filled);
        return ResourceLocation.tryParse(filled.toString());
    }
}
