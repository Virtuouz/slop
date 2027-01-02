package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Companion to a graph. Absence keeps the original graph rules, even for modded graphs. */
public record Profile(int version, Optional<Companion> rules) {
    public static final Profile LEGACY = new Profile(1, Optional.empty());
    private static final Codec<ResourceLocation> ID =
            ResourceLocation.CODEC.validate(id ->
                    id.getPath().isEmpty()
                            ? DataResult.error(() -> "empty resource path")
                            : DataResult.success(id));
    private static final Codec<Double> TIME = Codecs.field("tick", 0, Graph.LONGEST);
    private static final Codec<Double> DISTANCE = Codecs.field("blocks", 0, Graph.FARTHEST);
    private static final Codec<Double> FACTOR = Codecs.field("factor", 0, 10);

    private static final Codec<Integer> VERSION =
            Codec.DOUBLE
                    .validate(value ->
                            value == 1 || value == 2
                                    ? DataResult.success(value)
                                    : DataResult.error(() -> "version must be 1 or 2"))
                    .xmap(Double::intValue, Integer::doubleValue);

    public static final Codec<Profile> CODEC =
            Codec.lazyInitialized(() ->
                    Codecs.record(
                            b ->
                                    b.group(
                                                    DataCodecs.named("version", VERSION)
                                                            .optionalFieldOf("version", 1)
                                                            .forGetter(Profile::version),
                                                    DataCodecs.named("rules", Companion.CODEC)
                                                            .optionalFieldOf("rules")
                                                            .forGetter(Profile::rules))
                                            .apply(b, Profile::new),
                            p -> {
                                if (p.version == 2 && p.rules.isEmpty())
                                    return "rules required for version 2";
                                if (p.version == 1 && p.rules.isPresent())
                                    return "rules require version 2";
                                return null;
                            }));

    public static Codec<Profile> codec(String file) {
        return DataCodecs.named(file, CODEC);
    }

    /** Pair the two files without consulting the live registries. */
    public record Source(Graph graph, Profile profile) {
        public static final Codec<Source> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("graph", Graph.STAGED)
                                                        .fieldOf("graph")
                                                        .forGetter(Source::graph),
                                                Profile.CODEC
                                                        .optionalFieldOf("profile", LEGACY)
                                                        .forGetter(Source::profile))
                                        .apply(b, Source::new),
                        Source::problem);

        public static Codec<Source> codec(String file) {
            return DataCodecs.named(file, CODEC);
        }

        public String problem() {
            if (profile.rules.isEmpty()) return null;
            var nodes = profile.rules.get().nodes;
            if (!nodes.keySet().equals(graph.nodes().keySet()))
                return "rules.nodes must match graph nodes";
            for (var entry : nodes.entrySet()) {
                String where = "rules.nodes." + entry.getKey() + ".";
                Node node = entry.getValue();
                Graph.Node base = graph.nodes().get(entry.getKey());
                if (node.motion.hang > 0
                        && (base.flight().isPresent() || profile.rules.orElseThrow().airLimit == 0))
                    return where + "motion.hang needs air_limit and a non-flight node";
                if (!node.body.isEmpty() && node.body.getLast().at > base.ticks())
                    return where + "body after end";
                if (node.momentum.isPresent()) {
                    var curve = node.momentum.get().curve();
                    if (!curve.isEmpty() && curve.getLast().getFirst() != base.ticks())
                        return where + "momentum.curve must end at node duration";
                    if (!curve.isEmpty() && node.dodge.isPresent())
                        return where + "dodge uses the paid roll clock";
                }
                if (node.charge.isPresent()) {
                    if (!base.blows().isEmpty()
                            || !node.exits.isEmpty()
                            || node.dodge.isPresent()
                            || base.thrown().isPresent()
                            || base.flight().isPresent())
                        return where + "charge needs a harmless loop without ordinary exits";
                    for (var level : node.charge.get().levels()) {
                        var target = nodes.get(level.node());
                        if (target == null
                                || target.charge.isPresent()
                                || target.dodge.isPresent()
                                || graph.nodes().get(level.node()).flight().isPresent())
                            return where + "invalid charge release " + level.node();
                    }
                }
                boolean landing =
                        node.exits.stream()
                                .anyMatch(e ->
                                        e.on == Request.AUTO && e.when.contains(Condition.LANDED));
                if (landing && base.flight().isPresent())
                    return where + "use flight.to for a flight landing";
                for (Exit exit : node.exits) {
                    if (exit.when.contains(Condition.MOMENTUM) && node.momentum.isEmpty())
                        return where + "momentum condition needs momentum settings";
                    if (exit.yieldAt > base.ticks() && !(landing && exit.on == Request.AUTO))
                        return where + "exits.yield_at after end";
                }
                for (Window window : node.roll) {
                    if (window.close > base.ticks()) return where + "roll.close after end";
                }
                if (node.blows.size() != base.blows().size())
                    return where + "blows must match graph";
                for (Graph.Blow blow : base.blows()) {
                    if (!node.blows.containsKey(blow.id()))
                        return where + "blows missing " + blow.id();
                }
            }
            return null;
        }
    }

    public enum Request {
        LIGHT,
        HEAVY,
        ABILITY,
        AUTO;
        static final Codec<Request> CODEC = Codecs.named(values());
    }

    public enum Condition {
        HURT,
        BLOCKED,
        WALL,
        PERFECT,
        WHIFF,
        HOP,
        CROUCH,
        IDLE,
        RISING,
        FALLING,
        LANDED,
        LANDED_HOP,
        LANDED_SPRINT,
        PLUNGE,
        SLIDE,
        SPRINT,
        SUPPORTED,
        AIR,
        AIR_READY,
        WADING,
        SWIMMING,
        MOVED,
        STOPPED,
        HELD,
        FORWARD,
        BACK,
        LEFT,
        RIGHT,
        SHIELD,
        ROLL,
        PERFECT_DODGE,
        MOMENTUM,
        STANDING,
        KNEELING,
        PRONE,
        AIRBORNE,
        STRUCK_STANDING,
        STRUCK_KNEELING,
        STRUCK_PRONE,
        STRUCK_AIRBORNE,
        PRESS,
        APEX,
        WEAPON_STOP;
        static final Codec<Condition> CODEC = Codecs.named(values());
    }

    public enum Response {
        WEAPON,
        SHIELD,
        ROLL,
        ROLL_FORWARD,
        ROLL_BACK,
        ROLL_LEFT,
        ROLL_RIGHT,
        AIR_ROLL,
        AIR_ROLL_FORWARD,
        AIR_ROLL_BACK,
        AIR_ROLL_LEFT,
        AIR_ROLL_RIGHT,
        PERFECT_DODGE,
        PERFECT_DODGE_LEFT,
        PERFECT_DODGE_RIGHT;

        public boolean perfect() {
            return this == PERFECT_DODGE
                    || this == PERFECT_DODGE_LEFT
                    || this == PERFECT_DODGE_RIGHT;
        }

        public boolean roll() {
            return this != WEAPON && this != SHIELD && !perfect();
        }

        public boolean air() {
            return name().startsWith("AIR_");
        }

        static final Codec<Response> CODEC = Codecs.named(values());
    }

    public record Opener(
            List<Condition> when, Optional<Target> target, List<List<Double>> clearance) {
        public Opener(List<Condition> when, Optional<Target> target) {
            this(when, target, List.of());
        }

        public static final Codec<Opener> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("when", Condition.CODEC.listOf())
                                                        .optionalFieldOf("when", List.of())
                                                        .forGetter(Opener::when),
                                                DataCodecs.named("target", Target.CODEC)
                                                        .optionalFieldOf("target")
                                                        .forGetter(Opener::target),
                                                Codecs.numbers("[left, up, forward]", 3)
                                                        .listOf()
                                                        .optionalFieldOf("clearance", List.of())
                                                        .forGetter(Opener::clearance))
                                        .apply(b, Opener::new),
                        v -> null);
    }

    public record Exit(
            Request on,
            double open,
            double yieldAt,
            double late,
            List<Condition> when,
            Optional<Target> target) {

        public static final Codec<Exit> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("on", Request.CODEC)
                                                        .fieldOf("on")
                                                        .forGetter(Exit::on),
                                                DataCodecs.named("open", TIME)
                                                        .fieldOf("open")
                                                        .forGetter(Exit::open),
                                                DataCodecs.named("yield_at", TIME)
                                                        .fieldOf("yield_at")
                                                        .forGetter(Exit::yieldAt),
                                                DataCodecs.named(
                                                                "late",
                                                                Codecs.field(
                                                                        "late", 0, Graph.LONGEST))
                                                        .fieldOf("late")
                                                        .forGetter(Exit::late),
                                                DataCodecs.named("when", Condition.CODEC.listOf())
                                                        .optionalFieldOf("when", List.of())
                                                        .forGetter(Exit::when),
                                                DataCodecs.named("target", Target.CODEC)
                                                        .optionalFieldOf("target")
                                                        .forGetter(Exit::target))
                                        .apply(b, Exit::new),
                        v -> v.open > v.yieldAt ? "open must not exceed yield_at" : null);
    }

    public record Target(ResourceLocation graph, String node, String entry) {

        // Mark names start with a letter. Keep numeric entries distinct on the wire too.
        private static final Codec<String> ENTRY =
                Codec.either(Codecs.NAME, Codecs.field("entry", 0, Graph.LONGEST))
                        .xmap(
                                e -> e.map(name -> name, tick -> "#" + tick),
                                name ->
                                        name.startsWith("#")
                                                ? Either.right(Double.valueOf(name.substring(1)))
                                                : Either.left(name));

        public boolean numeric() {
            return entry.startsWith("#");
        }

        public Double tick(Map<String, Double> marks, double from) {
            if (numeric()) return from + Double.parseDouble(entry.substring(1));
            return marks.get(entry);
        }

        public static final Codec<Target> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("graph", ID)
                                                        .fieldOf("graph")
                                                        .forGetter(Target::graph),
                                                DataCodecs.named("node", Codecs.NAME)
                                                        .fieldOf("node")
                                                        .forGetter(Target::node),
                                                DataCodecs.named("entry", ENTRY)
                                                        .fieldOf("entry")
                                                        .forGetter(Target::entry))
                                        .apply(b, Target::new),
                        v -> null);
    }

    public record Motion(
            ResourceLocation support,
            double carry,
            double trim,
            double airTurn,
            double brake,
            double sneakScale,
            boolean keepSprint,
            int hang) {
        public Motion(
                ResourceLocation support, double carry, double trim, double airTurn, double brake) {
            this(support, carry, trim, airTurn, brake, 1, false, 0);
        }

        public static final Codec<Motion> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("support", ID)
                                                        .fieldOf("support")
                                                        .forGetter(Motion::support),
                                                DataCodecs.named("carry", DISTANCE)
                                                        .fieldOf("carry")
                                                        .forGetter(Motion::carry),
                                                DataCodecs.named("trim", DISTANCE)
                                                        .fieldOf("trim")
                                                        .forGetter(Motion::trim),
                                                DataCodecs.named(
                                                                "air_turn",
                                                                Codecs.field(
                                                                        "air_turn",
                                                                        0,
                                                                        Double.MAX_VALUE))
                                                        .fieldOf("air_turn")
                                                        .forGetter(Motion::airTurn),
                                                DataCodecs.named("brake", TIME)
                                                        .fieldOf("brake")
                                                        .forGetter(Motion::brake),
                                                Codecs.field("sneak_scale", 0, 1)
                                                        .optionalFieldOf("sneak_scale", 1.0)
                                                        .forGetter(Motion::sneakScale),
                                                Codec.BOOL
                                                        .optionalFieldOf("keep_sprint", false)
                                                        .forGetter(Motion::keepSprint),
                                                DataCodecs.named(
                                                                "hang",
                                                                Codec.intRange(0, Graph.LONGEST))
                                                        .optionalFieldOf("hang", 0)
                                                        .forGetter(Motion::hang))
                                        .apply(b, Motion::new),
                        v -> null);
    }

    public record Budget(
            double damage,
            double stagger,
            double push,
            double exhaustion,
            double proc,
            double resource,
            double wear) {

        public static final Codec<Budget> CODEC = codec(FACTOR, Codecs.field("stagger", 0, 1000));
        private static final Codec<Double> FRACTION = Codecs.field("fraction", 0, 1);
        private static final Codec<Budget> SHARE = codec(FRACTION, FRACTION);

        private static Codec<Budget> codec(Codec<Double> factor, Codec<Double> points) {
            return Codecs.record(
                    b ->
                            b.group(
                                            DataCodecs.named("damage", factor)
                                                    .fieldOf("damage")
                                                    .forGetter(Budget::damage),
                                            DataCodecs.named("stagger", points)
                                                    .fieldOf("stagger")
                                                    .forGetter(Budget::stagger),
                                            DataCodecs.named("push", factor)
                                                    .fieldOf("push")
                                                    .forGetter(Budget::push),
                                            DataCodecs.named("exhaustion", factor)
                                                    .fieldOf("exhaustion")
                                                    .forGetter(Budget::exhaustion),
                                            DataCodecs.named("proc", factor)
                                                    .fieldOf("proc")
                                                    .forGetter(Budget::proc),
                                            DataCodecs.named("resource", factor)
                                                    .fieldOf("resource")
                                                    .forGetter(Budget::resource),
                                            DataCodecs.named("wear", factor)
                                                    .fieldOf("wear")
                                                    .forGetter(Budget::wear))
                                    .apply(b, Budget::new),
                    v -> null);
        }
    }

    public record Stroke(
            Graph.Side hand,
            String surface,
            String solid,
            Optional<String> group,
            Budget share,
            List<Volume> volumes) {
        public Stroke(
                Graph.Side hand,
                String surface,
                String solid,
                Optional<String> group,
                Budget share) {
            this(hand, surface, solid, group, share, List.of());
        }

        public static final Codec<Stroke> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("hand", Graph.Side.CODEC)
                                                        .fieldOf("hand")
                                                        .forGetter(Stroke::hand),
                                                DataCodecs.named("surface", Codecs.NAME)
                                                        .fieldOf("surface")
                                                        .forGetter(Stroke::surface),
                                                DataCodecs.named("solid", Codecs.NAME)
                                                        .fieldOf("solid")
                                                        .forGetter(Stroke::solid),
                                                DataCodecs.named("group", Codecs.NAME)
                                                        .optionalFieldOf("group")
                                                        .forGetter(Stroke::group),
                                                DataCodecs.named("share", Budget.SHARE)
                                                        .fieldOf("share")
                                                        .forGetter(Stroke::share),
                                                Volume.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("volumes", List.of())
                                                        .forGetter(Stroke::volumes))
                                        .apply(b, Stroke::new),
                        v -> null);
    }

    public enum Posture {
        STANDING(Condition.STANDING, Condition.STRUCK_STANDING, 1),
        KNEELING(Condition.KNEELING, Condition.STRUCK_KNEELING, .65),
        PRONE(Condition.PRONE, Condition.STRUCK_PRONE, .35),
        AIRBORNE(Condition.AIRBORNE, Condition.STRUCK_AIRBORNE, 1);

        public final Condition condition;
        public final Condition struck;
        public final double height;

        Posture(Condition condition, Condition struck, double height) {
            this.condition = condition;
            this.struck = struck;
            this.height = height;
        }
    }

    public record BodyKey(double at, Posture state) {
        static final Codec<BodyKey> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                TIME.fieldOf("at").forGetter(BodyKey::at),
                                                Codecs.named(Posture.values())
                                                        .fieldOf("state")
                                                        .forGetter(BodyKey::state))
                                        .apply(b, BodyKey::new),
                        v -> null);
    }

    public record Node(
            Motion motion,
            List<Exit> exits,
            List<Window> roll,
            Budget budget,
            Map<String, Stroke> blows,
            Optional<String> milestone,
            Optional<Dodge> dodge,
            Optional<Double> buffer,
            Optional<Momentum.Settings> momentum,
            List<BodyKey> body,
            Optional<Charge> charge) {
        public Node(
                Motion motion,
                List<Exit> exits,
                List<Window> roll,
                Budget budget,
                Map<String, Stroke> blows,
                Optional<String> milestone,
                Optional<Dodge> dodge,
                Optional<Double> buffer,
                Optional<Momentum.Settings> momentum,
                List<BodyKey> body) {
            this(
                    motion,
                    exits,
                    roll,
                    budget,
                    blows,
                    milestone,
                    dodge,
                    buffer,
                    momentum,
                    body,
                    Optional.empty());
        }

        public Node(
                Motion motion,
                List<Exit> exits,
                List<Window> roll,
                Budget budget,
                Map<String, Stroke> blows,
                Optional<String> milestone,
                Optional<Dodge> dodge,
                Optional<Double> buffer,
                Optional<Momentum.Settings> momentum) {
            this(motion, exits, roll, budget, blows, milestone, dodge, buffer, momentum, List.of());
        }

        public Node(
                Motion motion,
                List<Exit> exits,
                List<Window> roll,
                Budget budget,
                Map<String, Stroke> blows,
                Optional<String> milestone,
                Optional<Dodge> dodge,
                Optional<Double> buffer) {
            this(motion, exits, roll, budget, blows, milestone, dodge, buffer, Optional.empty());
        }

        private String problem() {
            double previous = -1;
            for (var key : body) {
                if (key.at <= previous || previous < 0 && key.at != 0)
                    return "body keys must increase from zero";
                previous = key.at;
            }
            return null;
        }

        public Posture posture(double tick) {
            for (var key : body.reversed()) {
                if (tick >= key.at) return key.state;
            }
            return Posture.STANDING;
        }

        public Node(
                Motion motion,
                List<Exit> exits,
                List<Window> roll,
                Budget budget,
                Map<String, Stroke> blows,
                Optional<String> milestone,
                Optional<Dodge> dodge) {
            this(motion, exits, roll, budget, blows, milestone, dodge, Optional.empty());
        }

        public Node(
                Motion motion,
                List<Exit> exits,
                List<Window> roll,
                Budget budget,
                Map<String, Stroke> blows,
                Optional<String> milestone) {
            this(motion, exits, roll, budget, blows, milestone, Optional.empty());
        }

        public static final Codec<Node> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("motion", Motion.CODEC)
                                                        .fieldOf("motion")
                                                        .forGetter(Node::motion),
                                                DataCodecs.named("exits", Exit.CODEC.listOf())
                                                        .fieldOf("exits")
                                                        .forGetter(Node::exits),
                                                DataCodecs.named("roll", Window.CODEC.listOf())
                                                        .fieldOf("roll")
                                                        .forGetter(Node::roll),
                                                DataCodecs.named("budget", Budget.CODEC)
                                                        .fieldOf("budget")
                                                        .forGetter(Node::budget),
                                                DataCodecs.named(
                                                                "blows",
                                                                Codec.unboundedMap(
                                                                        Codecs.NAME, Stroke.CODEC))
                                                        .fieldOf("blows")
                                                        .forGetter(Node::blows),
                                                DataCodecs.named("milestone", Codecs.NAME)
                                                        .optionalFieldOf("milestone")
                                                        .forGetter(Node::milestone),
                                                Dodge.CODEC
                                                        .optionalFieldOf("dodge")
                                                        .forGetter(Node::dodge),
                                                Codecs.field("buffer", 0, Graph.LONGEST)
                                                        .optionalFieldOf("buffer")
                                                        .forGetter(Node::buffer),
                                                Momentum.Settings.CODEC
                                                        .optionalFieldOf("momentum")
                                                        .forGetter(Node::momentum),
                                                BodyKey.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("body", List.of())
                                                        .forGetter(Node::body),
                                                Charge.CODEC
                                                        .optionalFieldOf("charge")
                                                        .forGetter(Node::charge))
                                        .apply(b, Node::new),
                        Node::problem);
    }

    public record Window(double open, double close) {

        public static final Codec<Window> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("open", TIME)
                                                        .fieldOf("open")
                                                        .forGetter(Window::open),
                                                DataCodecs.named("close", TIME)
                                                        .fieldOf("close")
                                                        .forGetter(Window::close))
                                        .apply(b, Window::new),
                        v -> v.open >= v.close ? "roll: open must precede close" : null);
    }

    public record Binding(
            Carry stance,
            ResourceLocation rig,
            ResourceLocation main,
            Optional<ResourceLocation> off,
            ResourceLocation manifest,
            List<ResourceLocation> required,
            Map<Response, Target> responses,
            List<String> milestones) {

        public Binding(
                ResourceLocation stance,
                ResourceLocation rig,
                ResourceLocation main,
                Optional<ResourceLocation> off,
                ResourceLocation manifest,
                List<ResourceLocation> required,
                Map<Response, Target> responses,
                List<String> milestones) {
            this(
                    new Carry(stance, List.of()),
                    rig,
                    main,
                    off,
                    manifest,
                    required,
                    responses,
                    milestones);
        }

        public static final Codec<Binding> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("stance", Carry.codec(ID))
                                                        .fieldOf("stance")
                                                        .forGetter(Binding::stance),
                                                DataCodecs.named("rig", ID)
                                                        .fieldOf("rig")
                                                        .forGetter(Binding::rig),
                                                DataCodecs.named("main", ID)
                                                        .fieldOf("main")
                                                        .forGetter(Binding::main),
                                                DataCodecs.named("off", ID)
                                                        .optionalFieldOf("off")
                                                        .forGetter(Binding::off),
                                                DataCodecs.named("manifest", ID)
                                                        .fieldOf("manifest")
                                                        .forGetter(Binding::manifest),
                                                DataCodecs.named(
                                                                "required",
                                                                ID.listOf(1, Integer.MAX_VALUE))
                                                        .fieldOf("required")
                                                        .forGetter(Binding::required),
                                                DataCodecs.named(
                                                                "responses",
                                                                Codec.unboundedMap(
                                                                        Response.CODEC,
                                                                        Target.CODEC))
                                                        .fieldOf("responses")
                                                        .forGetter(Binding::responses),
                                                DataCodecs.named("milestones", Codecs.NAME.listOf())
                                                        .fieldOf("milestones")
                                                        .forGetter(Binding::milestones))
                                        .apply(b, Binding::new),
                        v -> null);
    }

    public record Companion(
            Binding binding,
            Map<String, Node> nodes,
            List<Opener> openers,
            double plungeHeight,
            int airLimit) {
        public Companion(Binding binding, Map<String, Node> nodes, List<Opener> openers) {
            this(binding, nodes, openers, 3, 0);
        }

        public Companion(Binding binding, Map<String, Node> nodes) {
            this(binding, nodes, List.of());
        }

        public static final Codec<Companion> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                DataCodecs.named("binding", Binding.CODEC)
                                                        .fieldOf("binding")
                                                        .forGetter(Companion::binding),
                                                DataCodecs.named(
                                                                "nodes",
                                                                Codec.unboundedMap(
                                                                        Codecs.NAME, Node.CODEC))
                                                        .fieldOf("nodes")
                                                        .forGetter(Companion::nodes),
                                                DataCodecs.named("openers", Opener.CODEC.listOf())
                                                        .optionalFieldOf("openers", List.of())
                                                        .forGetter(Companion::openers),
                                                Codecs.field("plunge_height", 0.1, Graph.FARTHEST)
                                                        .optionalFieldOf("plunge_height", 3.0)
                                                        .forGetter(Companion::plungeHeight),
                                                DataCodecs.named(
                                                                "air_limit",
                                                                Codec.intRange(
                                                                        0, Integer.MAX_VALUE))
                                                        .optionalFieldOf("air_limit", 0)
                                                        .forGetter(Companion::airLimit))
                                        .apply(b, Companion::new),
                        v -> {
                            if (v.nodes.isEmpty()) return "nodes: cannot be empty";
                            for (int i = 0; i < v.openers.size(); i++) {
                                var when = v.openers.get(i).when;
                                for (int j = 0; j < i; j++)
                                    if (when.containsAll(v.openers.get(j).when)
                                            && v.openers
                                                    .get(i)
                                                    .clearance
                                                    .containsAll(v.openers.get(j).clearance))
                                        return "unreachable opener " + i;
                            }
                            return !v.openers.isEmpty()
                                            && (!v.openers.getLast().when.isEmpty()
                                                    || !v.openers.getLast().clearance.isEmpty())
                                    ? "missing unconditional opener"
                                    : null;
                        });
    }
}
