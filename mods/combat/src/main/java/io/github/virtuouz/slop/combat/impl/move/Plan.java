package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A move ready to run: its file with the blade path of each node found and checked. The server and
 * the player's game make the same one from the same files.
 *
 * @param paths the blade path of each node, by the node's name
 */
public record Plan(
        ResourceLocation id, Graph graph, Map<String, BladePath> paths, Profile profile) {
    public Plan(ResourceLocation id, Graph graph, Map<String, BladePath> paths) {
        this(id, graph, paths, Profile.LEGACY);
    }

    /** Or what is wrong, for the author of the file. */
    public static DataResult<Plan> of(
            ResourceLocation id,
            Graph graph,
            Function<ResourceLocation, @Nullable BladePath> find) {
        Map<String, BladePath> paths = new HashMap<>();
        for (var entry : graph.nodes().entrySet()) {
            Graph.Node node = entry.getValue();
            String where = "nodes: " + entry.getKey() + ": ";
            BladePath path = find.apply(node.clip());
            if (path == null) {
                return DataResult.error(() -> where + "clip: there is no path " + node.clip());
            }
            double end =
                    Math.max(
                            node.from() + node.ticks(),
                            node.rest().map(Graph.Span::end).orElse(0.0));
            if (end > path.ticks() + 1.0E-3) {
                return DataResult.error(() ->
                        where
                                + "clip: "
                                + node.clip()
                                + " ends at tick "
                                + path.ticks()
                                + ", the node needs "
                                + end);
            }
            for (Graph.Blow blow : node.blows()) {
                if (!path.tracks().containsKey(blow.track())) {
                    return DataResult.error(() ->
                            where
                                    + "blows: "
                                    + blow.id()
                                    + ": "
                                    + node.clip()
                                    + " has no track "
                                    + blow.track());
                }
            }
            if (node.thrown().isPresent()
                    && !path.tracks().containsKey(node.thrown().get().track())) {
                return DataResult.error(() ->
                        where
                                + "throw: "
                                + node.clip()
                                + " has no track "
                                + node.thrown().get().track());
            }
            if (node.thrown().isPresent()
                    && node.thrown().get().lock().isEmpty()
                    && !path.tracks().containsKey(node.thrown().get().hand().track())) {
                return DataResult.error(() ->
                        where
                                + "throw: "
                                + node.clip()
                                + " has no track "
                                + node.thrown().get().hand().track()
                                + ", for when a wall is in the way");
            }
            paths.put(entry.getKey(), path);
        }
        return DataResult.success(new Plan(id, graph, Map.copyOf(paths)));
    }

    /** The gameplay part of a bake. Socket values are calibration IDs, keyed by hand. */
    public record Bake(
            ResourceLocation clip,
            String sha256,
            double ticks,
            Map<Graph.Side, ResourceLocation> sockets,
            List<String> bridges) {
        static final Codec<Bake> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                ResourceLocation.CODEC
                                                        .fieldOf("clip")
                                                        .forGetter(Bake::clip),
                                                HASH.fieldOf("sha256").forGetter(Bake::sha256),
                                                Codecs.tick("ticks").forGetter(Bake::ticks),
                                                Codec.unboundedMap(
                                                                Graph.Side.CODEC,
                                                                ResourceLocation.CODEC)
                                                        .fieldOf("sockets")
                                                        .forGetter(Bake::sockets),
                                                Codecs.NAME
                                                        .listOf()
                                                        .fieldOf("bridges")
                                                        .forGetter(Bake::bridges))
                                        .apply(b, Bake::new),
                        bake -> null);
    }

    private static final Codec<String> HASH =
            Codec.STRING.validate(value ->
                    value.matches("[0-9a-f]{64}")
                            ? DataResult.success(value)
                            : DataResult.error(() -> "expected lower-case SHA-256"));

    public record Manifest(
            String revision,
            ResourceLocation rig,
            ResourceLocation stance,
            String stanceSha256,
            Map<ResourceLocation, Bake> support) {
        public static final Codec<Manifest> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codec.STRING
                                                        .fieldOf("revision")
                                                        .forGetter(Manifest::revision),
                                                ResourceLocation.CODEC
                                                        .fieldOf("rig")
                                                        .forGetter(Manifest::rig),
                                                ResourceLocation.CODEC
                                                        .fieldOf("stance")
                                                        .forGetter(Manifest::stance),
                                                HASH.fieldOf("stance_sha256")
                                                        .forGetter(Manifest::stanceSha256),
                                                Codec.unboundedMap(
                                                                ResourceLocation.CODEC, Bake.CODEC)
                                                        .fieldOf("support")
                                                        .forGetter(Manifest::support))
                                        .apply(b, Manifest::new),
                        m -> m.revision.isBlank() ? "missing revision" : null);
    }

    // Read the gameplay fields of P1's sidecar. Full pose and plant validation belongs to the bake.
    public record SupportIndex(
            int version,
            Map<Graph.Side, String> sockets,
            Map<String, String> strike,
            Map<String, String> solid,
            Map<String, Double> entries) {
        private static final Codec<String> TRACK = Codecs.NAME.fieldOf("track").codec();
        private static final Codec<Map<String, String>> SECTIONS =
                Codec.unboundedMap(Codecs.NAME, TRACK);
        public static final Codec<SupportIndex> CODEC =
                RecordCodecBuilder.<SupportIndex>create(b ->
                                b.group(
                                                Codec.intRange(2, 2)
                                                        .fieldOf("version")
                                                        .forGetter(SupportIndex::version),
                                                Codec.unboundedMap(Graph.Side.CODEC, TRACK)
                                                        .fieldOf("sockets")
                                                        .forGetter(SupportIndex::sockets),
                                                SECTIONS.fieldOf("strike")
                                                        .forGetter(SupportIndex::strike),
                                                SECTIONS.fieldOf("solid")
                                                        .forGetter(SupportIndex::solid),
                                                Codec.unboundedMap(
                                                                Codecs.NAME,
                                                                Codecs.field(
                                                                        "entry", 0, Graph.LONGEST))
                                                        .fieldOf("entries")
                                                        .forGetter(SupportIndex::entries))
                                        .apply(b, SupportIndex::new))
                        .fieldOf("art")
                        .codec();
    }

    public record Bundle(
            Plan root,
            Map<ResourceLocation, Plan> plans,
            Manifest manifest,
            Map<ResourceLocation, SupportIndex> supports) {}

    private record Visit(ResourceLocation graph, String node) {}

    /** Only publish a closed set. Required lists may include each other and must include self. */
    public static DataResult<Bundle> bind(
            ResourceLocation root,
            Manifest manifest,
            Function<ResourceLocation, DataResult<Plan>> read,
            Function<ResourceLocation, DataResult<SupportIndex>> support) {
        try {
            Map<ResourceLocation, Plan> plans = new LinkedHashMap<>();
            var queue = new ArrayDeque<ResourceLocation>();
            queue.add(root);
            while (!queue.isEmpty()) {
                var id = queue.remove();
                if (plans.containsKey(id)) continue;
                Plan plan = read.apply(id).getOrThrow(IllegalArgumentException::new);
                plans.put(id, plan);
                var rules =
                        plan.profile
                                .rules()
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "profile/" + id + " requires version 2"));
                String problem = new Profile.Source(plan.graph, plan.profile).problem();
                require(problem == null, id + " " + problem);
                var binding = rules.binding();
                require(binding.required().contains(id), id + " binding.required missing self");
                require(
                        binding.manifest().equals(plans.get(root).rules().binding().manifest()),
                        id + " binding.manifest mismatch");
                require(binding.rig().equals(manifest.rig), id + " binding.rig mismatch");
                require(
                        binding.stance().animation().equals(manifest.stance)
                                && binding.stance()
                                        .equals(plans.get(root).rules().binding().stance()),
                        id + " binding.stance mismatch");
                var expected = plans.get(root).rules().binding();
                require(
                        binding.main().equals(expected.main())
                                && binding.off().equals(expected.off()),
                        id + " binding.main/off mismatch");
                queue.addAll(binding.required());
            }
            Map<ResourceLocation, SupportIndex> supports = new HashMap<>();
            for (var plan : plans.values()) {
                for (var node : plan.rules().nodes().values()) {
                    supports.computeIfAbsent(
                            node.motion().support(),
                            key -> support.apply(key).getOrThrow(IllegalArgumentException::new));
                }
            }
            Bundle bundle =
                    new Bundle(plans.get(root), Map.copyOf(plans), manifest, Map.copyOf(supports));
            Map<Visit, List<Visit>> auto = new HashMap<>();
            Set<String> milestones = new HashSet<>();
            for (Plan plan : plans.values()) {
                var rules = plan.rules();
                for (var opener : rules.openers()) {
                    opener.target()
                            .ifPresent(t -> {
                                require(
                                        plan.id.equals(t.graph()),
                                        plan.id + " openers must stay in this graph");
                                target(bundle, t, plan.id + " openers", false);
                            });
                }
                for (var response : rules.binding().responses().entrySet()) {
                    target(
                            bundle,
                            response.getValue(),
                            plan.id + " responses." + response.getKey(),
                            false);
                    if (response.getKey().roll() || response.getKey().perfect()) {
                        var t = response.getValue();
                        var destination = plans.get(t.graph());
                        var part = destination.node(t.node());
                        var rule = destination.rules().nodes().get(t.node());
                        var entry =
                                t.tick(
                                        supports.get(rule.motion().support()).entries(),
                                        part.from());
                        String where = plan.id + " responses." + response.getKey() + " ";
                        // A snapshot identifies the running graph and node, even for a cross-graph
                        // exit.
                        require(
                                t.equals(
                                        destination
                                                .rules()
                                                .binding()
                                                .responses()
                                                .get(response.getKey())),
                                where + "must also be declared on the destination");
                        require(entry == part.from(), where + "must start at node origin");
                        if (response.getKey().roll() && rule.dodge().isPresent()) {
                            require(
                                    !response.getKey().air() || rules.airLimit() > 0,
                                    where + "air roll needs air_limit");
                            require(
                                    part.flight().isEmpty()
                                            && part.pass().isEmpty()
                                            && rule.roll().isEmpty(),
                                    where + "use step for roll travel");
                            require(
                                    rule.exits().stream()
                                            .allMatch(x ->
                                                    x.yieldAt() <= part.ticks() && x.late() == 0),
                                    where + "exit outside paid clock");
                            continue;
                        }
                        require(
                                response.getKey() == Profile.Response.ROLL
                                        || !response.getKey().roll(),
                                where + "missing dodge");
                        require(
                                part.flight().isEmpty()
                                        && (response.getKey().perfect() || rule.exits().isEmpty()),
                                where + "no flight or ordinary roll exits");
                        if (response.getKey() == Profile.Response.ROLL) {
                            require(part.step().isEmpty(), where + "roll owns travel");
                        } else require(rule.milestone().isPresent(), where + "missing milestone");
                    }
                }
                for (var n : rules.nodes().entrySet()) {
                    String name = n.getKey();
                    String where = plan.id + " nodes." + name + " ";
                    var node = n.getValue();
                    if (node.dodge().isPresent()) {
                        var dodge = node.dodge().get();
                        var base = io.github.virtuouz.slop.combat.impl.CombatConfig.baseRoll();
                        var part = plan.node(name);
                        var steps = new ArrayList<>(part.steer().values());
                        if (steps.isEmpty() || !part.step().isEmpty()) steps.add(part.step());
                        for (var step : steps) {
                            double distance = Dodge.distance(step);
                            if (Dodge.outside(dodge.ticks(), base.ticks())
                                    || Dodge.outside(distance, base.distance()))
                                SlopCombat.LOGGER.warn(
                                        "{}roll differs by more than 25%: {} ticks / {} blocks,"
                                                + " base {} ticks / {} blocks",
                                        where,
                                        dodge.ticks(),
                                        distance,
                                        base.ticks(),
                                        base.distance());
                        }
                        require(
                                node.blows().keySet().containsAll(dodge.optional()),
                                where + "unknown optional stroke");
                        require(
                                rules.binding().responses().entrySet().stream()
                                        .anyMatch(r ->
                                                r.getKey().roll()
                                                        && r.getValue().graph().equals(plan.id)
                                                        && r.getValue().node().equals(name)),
                                where + "missing roll response");
                    }
                    node.milestone().ifPresent(milestones::add);
                    plan.checkBake(bundle, name, where);
                    double close = 0;
                    for (var window : node.roll()) {
                        require(
                                window.open() >= close,
                                where + "roll windows overlap or out of order");
                        close = window.close();
                    }
                    var next = new ArrayList<Visit>();
                    auto.put(new Visit(plan.id, name), next);
                    plan.node(name).flight().ifPresent(f -> next.add(new Visit(plan.id, f.to())));
                    Map<Profile.Request, List<Profile.Exit>> variants = new HashMap<>();
                    for (var exit : node.exits()) {
                        boolean automatic = exit.on() == Profile.Request.AUTO;
                        require(!automatic || exit.late() == 0, where + "auto late must be zero");
                        var prior = variants.computeIfAbsent(exit.on(), k -> new ArrayList<>());
                        for (var other : prior) {
                            // Press snapshots choose the first still reachable handoff.
                            if (exit.on() == Profile.Request.LIGHT
                                    && other.when().contains(Profile.Condition.PRESS)
                                    && exit.yieldAt() > other.yieldAt() + other.late()) continue;
                            require(
                                    exit.open() == other.open()
                                            && exit.yieldAt() == other.yieldAt()
                                            && exit.late() == other.late(),
                                    where + "exits timing " + exit.on());
                            require(
                                    (exit.on() == Profile.Request.ABILITY
                                                    && other.target().isPresent()
                                                    && !other.target()
                                                            .map(Profile.Target::graph)
                                                            .equals(
                                                                    exit.target()
                                                                            .map(
                                                                                    Profile.Target
                                                                                            ::graph)))
                                            || !exit.when().containsAll(other.when()),
                                    where + "unreachable exit " + exit.on());
                        }
                        prior.add(exit);
                        exit.target()
                                .ifPresent(t -> {
                                    target(bundle, t, where, exit.late() > 0);
                                    if (automatic) next.add(new Visit(t.graph(), t.node()));
                                });
                    }
                    variants.forEach((on, list) ->
                            require(
                                    list.getLast().when().isEmpty(),
                                    where + "missing unconditional exit " + on));
                }
            }
            var ordered = bundle.root.rules().binding().milestones();
            require(
                    ordered.size() == new HashSet<>(ordered).size()
                            && milestones.equals(new HashSet<>(ordered)),
                    root + " binding.milestones mismatch " + milestones);
            checkCycles(auto);
            return DataResult.success(bundle);
        } catch (IllegalArgumentException error) {
            return DataResult.error(
                    () -> "revision " + manifest.revision + ": " + error.getMessage());
        }
    }

    private static void require(boolean valid, String problem) {
        if (!valid) throw new IllegalArgumentException(problem);
    }

    private Profile.Companion rules() {
        return profile.rules().orElseThrow();
    }

    private void checkBake(Bundle bundle, String name, String where) {
        var node = node(name);
        var binding = rules().binding();
        var rule = rules().nodes().get(name);
        var support = rule.motion().support();
        var bake = bundle.manifest.support.get(support);
        var art = bundle.supports.get(support);
        require(bake != null, where + "missing support " + support);
        require(
                node.clip().equals(bake.clip),
                where + "support " + support + " expected clip " + node.clip());
        require(
                Math.abs(bake.ticks - paths.get(name).ticks()) <= 1e-3,
                where + "clip " + node.clip() + " ticks mismatch");
        require(track(name, "stand") != null, where + "path " + node.clip() + " missing stand");
        for (Graph.Side side : Graph.Side.values()) {
            var calibration = side == Graph.Side.MAIN ? Optional.of(binding.main()) : binding.off();
            if (calibration.isEmpty()) continue;
            require(
                    track(name, side.track()) != null,
                    where + "path " + node.clip() + " missing " + side.track());
            require(
                    side.track().equals(art.sockets.get(side)),
                    where + "support " + support + " missing or wrong " + side.track() + " socket");
            require(
                    calibration.get().equals(bake.sockets.get(side)),
                    where
                            + "support "
                            + support
                            + " missing or wrong "
                            + side.track()
                            + " socket "
                            + calibration.get());
        }
        for (var blow : node.blows()) {
            var stroke = rule.blows().get(blow.id());
            var hand = stroke.hand();
            double damage = rule.budget().damage() * stroke.share().damage();
            double stagger = rule.budget().stagger() * stroke.share().stagger();
            if (Math.abs(damage - blow.damage()) > 1e-6
                    || Math.abs(stagger - blow.stagger()) > 1e-6)
                SlopCombat.LOGGER.warn(
                        "{}blow {} uses profile damage {} and stagger {} instead of graph {} and"
                                + " {}",
                        where,
                        blow.id(),
                        damage,
                        stagger,
                        blow.damage(),
                        blow.stagger());
            require(
                    blow.track().equals(art.strike.get(stroke.surface())),
                    where + "support " + support + " strike." + stroke.surface());
            require(
                    blow.track().equals(art.solid.get(stroke.solid())),
                    where + "support " + support + " solid." + stroke.solid());
            require(
                    side(node, blow) == hand
                            && (hand == Graph.Side.MAIN || binding.off().isPresent()),
                    where + "blows." + blow.id() + " hand mismatch");
        }
    }

    private static void target(Bundle bundle, Profile.Target t, String where, boolean late) {
        Plan plan = bundle.plans.get(t.graph());
        require(plan != null && plan.node(t.node()) != null, where + "missing target " + t);
        var node = plan.node(t.node());
        var support = plan.rules().nodes().get(t.node()).motion().support();
        var bake = bundle.manifest.support.get(support);
        require(bake != null, where + "missing support for " + t);
        Double tick = t.tick(bundle.supports.get(support).entries, node.from());
        require(
                tick != null && tick >= node.from() && tick < node.from() + node.ticks(),
                where + "invalid entry " + t);
        double offset = tick - node.from();
        require(
                t.numeric() || (!late && offset == 0) || bake.bridges.contains(t.entry()),
                where + "missing bridge " + t);
        require(
                node.thrown().stream().noneMatch(toss -> toss.lock().orElse(toss.leave()) < offset)
                        && node.flight().stream().noneMatch(f -> f.launch() < offset),
                where + "entry skips throw or launch " + t);
    }

    private static void checkCycles(Map<Visit, List<Visit>> next) {
        Map<Visit, Integer> incoming = new HashMap<>();
        next.values().forEach(list -> list.forEach(v -> incoming.merge(v, 1, Integer::sum)));
        var queue = new ArrayDeque<Visit>();
        for (var v : next.keySet()) if (!incoming.containsKey(v)) queue.add(v);
        while (!queue.isEmpty()) {
            for (var v : next.get(queue.remove())) {
                if (incoming.merge(v, -1, Integer::sum) == 0) {
                    incoming.remove(v);
                    queue.add(v);
                }
            }
        }
        if (!incoming.isEmpty())
            throw new IllegalArgumentException(
                    "automatic cycle at " + incoming.keySet().iterator().next());
    }

    public Graph.Node node(String name) {
        return graph.nodes().get(name);
    }

    public Track track(String node, String track) {
        return paths.get(node).tracks().get(track);
    }

    public List<Vec3> edge(Graph.Blow blow) {
        return graph.edges().get(blow.edge());
    }

    /** Whether a track belongs to a weapon that flies on its own, away from the body. */
    public boolean flies(Graph.Node node, String track) {
        return node.thrown()
                .filter(thrown -> thrown.lock().isPresent() && thrown.track().equals(track))
                .isPresent();
    }

    /** Whose weapon a blow is done with. Anything that isn't a hand's counts as the main one's. */
    public Graph.Side side(Graph.Node node, Graph.Blow blow) {
        if (node.thrown().isPresent() && node.thrown().get().track().equals(blow.track())) {
            return node.thrown().get().hand();
        }
        return blow.track().equals(Graph.Side.OFF.track()) ? Graph.Side.OFF : Graph.Side.MAIN;
    }
}
