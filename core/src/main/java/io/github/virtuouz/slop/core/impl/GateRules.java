package io.github.virtuouz.slop.core.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/** The gates of all data packs, and whether each is open. */
public final class GateRules extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static final String FOLDER = "slop_gate";
    private static final Component CLOSED =
            Component.translatableWithFallback(
                    "gate.slop_core.closed", "Something here is not ready to wake.");

    private static final List<Predicate<ResourceLocation>> NEVER = new CopyOnWriteArrayList<>();

    private static volatile Map<ResourceLocation, Gate> gates = Map.of();
    private static volatile Set<ResourceLocation> broken = Set.of();

    private record Gate(Condition opensWhen, Component hint) {
        private static final Codec<Gate> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Condition.CODEC
                                                .fieldOf("opens_when")
                                                .forGetter(Gate::opensWhen),
                                        ComponentSerialization.CODEC
                                                .fieldOf("hint")
                                                .forGetter(Gate::hint))
                                .apply(i, Gate::new));
    }

    public GateRules() {
        super(new Gson(), FOLDER);
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "gates");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, Gate> read = new TreeMap<>();
        files.forEach((id, json) ->
                Gate.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .ifSuccess(gate -> read.put(id, gate))
                        .ifError(error ->
                                SlopCore.LOGGER.error(
                                        "Gate {} can't be loaded and stays open: {}",
                                        id,
                                        error.message())));
        // Also those that aren't even JSON, which never get here.
        FileToIdConverter names = FileToIdConverter.json(FOLDER);
        Set<ResourceLocation> failed = new TreeSet<>();
        names.listMatchingResources(manager)
                .keySet()
                .forEach(file -> failed.add(names.fileToId(file)));
        failed.removeAll(read.keySet());
        gates = read;
        broken = failed;
    }

    public static Gates.Answer check(
            MinecraftServer server, ResourceLocation id, @Nullable UUID player) {
        if (!SlopCore.CONFIG.get().gates()) {
            return Gates.Answer.OPEN;
        }
        Boolean set = GateStore.of(server).get(id);
        Gate gate = gates.get(id);
        boolean open =
                set != null
                        ? set
                        : gate == null
                                || gate.opensWhen().test(server, player) != Condition.Outcome.UNMET;
        if (open) {
            return Gates.Answer.OPEN;
        }
        return new Gates.Answer(false, Optional.of(gate == null ? CLOSED : gate.hint()));
    }

    /** For what a mod's config has switched off. */
    public static void neverHappens(Predicate<ResourceLocation> facts) {
        NEVER.add(facts);
    }

    /**
     * The closed gates that can't open any more, each with the facts in its way. Gates an operator
     * holds are left out.
     */
    public static Map<ResourceLocation, Set<ResourceLocation>> unreachable(MinecraftServer server) {
        Predicate<ResourceLocation> never =
                fact -> NEVER.stream().anyMatch(each -> each.test(fact));
        Map<ResourceLocation, Set<ResourceLocation>> stuck = new TreeMap<>();
        gates.forEach((id, gate) -> {
            if (GateStore.of(server).get(id) != null || check(server, id, null).open()) {
                return;
            }
            Set<ResourceLocation> inTheWay = new TreeSet<>();
            if (!Conditions.canBeMet(gate.opensWhen(), server, never, inTheWay)) {
                stuck.put(id, inTheWay);
            }
        });
        return stuck;
    }

    /** One warning for all of them, as a closed gate that stays so shows nothing else. */
    public static void warnUnreachable(MinecraftServer server) {
        Map<ResourceLocation, Set<ResourceLocation>> stuck = unreachable(server);
        if (stuck.isEmpty()) {
            return;
        }
        Set<ResourceLocation> inTheWay = new TreeSet<>();
        stuck.values().forEach(inTheWay::addAll);
        SlopCore.LOGGER.warn(
                "These gates can never open, as the config leaves too few of what they wait for:"
                        + " {}. Switched off: {}. Open them with /slop gates open <gate>, or set"
                        + " \"gates\" to false in config/slop_core.json.",
                stuck.keySet(),
                inTheWay);
    }

    /** The gates that were read. */
    public static Set<ResourceLocation> loaded() {
        return Set.copyOf(gates.keySet());
    }

    /** The gate files that couldn't be read. */
    public static Set<ResourceLocation> broken() {
        return Set.copyOf(broken);
    }
}
