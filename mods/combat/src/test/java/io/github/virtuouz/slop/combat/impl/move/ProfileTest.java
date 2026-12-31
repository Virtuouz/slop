package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ProfileTest {
    private static final String FILE = "profile/sword_heavy.json";
    private static final Path DATA =
            Path.of(System.getProperty("slop.combat.folder"), "src/main/resources/data");

    private static BladePath path(ResourceLocation id) {
        try {
            return Trace.parse(
                    BladePath.CODEC,
                    "/data/" + id.getNamespace() + "/slop_combat/path/" + id.getPath() + ".json");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static <D, T> T roundTrip(DynamicOps<D> ops, Codec<T> codec, T value) {
        return codec.parse(ops, codec.encodeStart(ops, value).getOrThrow()).getOrThrow();
    }

    @Test
    void stockPlansStayLegacyAndRepliesUseBudgets() throws IOException {
        int count = 0;
        try (var files = Files.walk(DATA)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                Path relative = DATA.relativize(file);
                if (relative.getNameCount() < 4
                        || !relative.getName(1).toString().equals("slop_combat")) continue;
                String folder = relative.getName(2).toString();
                if (!folder.equals("graph") && !folder.equals("profile")) continue;
                String name = relative.subpath(3, relative.getNameCount()).toString();
                String namespace = relative.getName(0).toString();
                ResourceLocation id =
                        ResourceLocation.fromNamespaceAndPath(
                                namespace, name.substring(0, name.length() - 5));
                Path root = DATA.resolve(namespace).resolve("slop_combat");
                JsonObject source = new JsonObject();
                JsonElement graph =
                        JsonParser.parseString(
                                Files.readString(root.resolve("graph").resolve(name)));
                source.add("graph", graph);
                Path companion = root.resolve("profile").resolve(name);
                if (Files.exists(companion))
                    source.add("profile", JsonParser.parseString(Files.readString(companion)));

                Plan expected =
                        Plan.of(
                                        id,
                                        Graph.CODEC.parse(JsonOps.INSTANCE, graph).getOrThrow(),
                                        ProfileTest::path)
                                .getOrThrow();
                Profile.Source read =
                        Profile.Source.CODEC.parse(JsonOps.INSTANCE, source).getOrThrow();
                if (id.equals(
                        ResourceLocation.parse("slop_combat:roll/dagger/slop_combat/dagger"))) {
                    assertEquals(2, read.profile().version());
                    var binding = read.profile().rules().orElseThrow().binding();
                    assertEquals("tuck", binding.responses().get(Profile.Response.ROLL).node());
                    assertEquals(
                            "reversal",
                            binding.responses().get(Profile.Response.PERFECT_DODGE).node());
                } else if (name.equals("guard_reply.json") || name.equals("shield_reply.json")) {
                    assertEquals(2, read.profile().version());
                    var rules = read.profile().rules().orElseThrow();
                    var responses = rules.binding().responses();
                    assertEquals("shove", responses.get(Profile.Response.SHIELD).node());
                    if (name.equals("guard_reply.json"))
                        assertEquals("counter", responses.get(Profile.Response.WEAPON).node());
                    for (var target : responses.values()) {
                        var node = rules.nodes().get(target.node());
                        var part = read.graph().nodes().get(target.node());
                        assertEquals(0, node.budget().stagger());
                        assertTrue(node.exits().isEmpty() && node.milestone().isEmpty());
                        assertEquals(1, part.blows().size());
                        var blow = part.blows().getFirst();
                        assertEquals(
                                target.node().equals("shove") ? "face" : "edge",
                                node.blows().get(blow.id()).surface());
                        boolean counter = target.node().equals("counter");
                        for (double speed : new double[] {.8, 1.6}) {
                            var timing = Timing.of(part, read.graph().clock(), speed, 0);
                            assertEquals(counter ? 3 : 1, timing.real(blow.at().first()));
                            assertEquals(counter ? 4 : 2, timing.real(blow.at().end()));
                            assertEquals(counter ? 7 : 5, timing.real(part.ticks()));
                        }
                    }
                } else assertEquals(Profile.LEGACY, read.profile(), name);
                assertEquals(read, roundTrip(NbtOps.INSTANCE, Profile.Source.CODEC, read));
                Profile.Source copy = roundTrip(JsonOps.INSTANCE, Profile.Source.CODEC, read);
                assertEquals(read, copy);
                assertEquals(
                        expected, Plan.of(id, copy.graph(), ProfileTest::path).getOrThrow(), name);
                count++;
            }
        }
        assertTrue(count >= 3);
    }

    @Test
    void explicitVersionOneUsesTheSameDefaults() {
        assertEquals(
                Profile.LEGACY,
                Profile.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"version\":1}"))
                        .getOrThrow());
    }

    @Test
    void completeProfile() throws IOException {
        Profile profile = Trace.parse(Profile.codec(FILE), "/" + FILE);
        assertEquals(2, profile.version());
        assertTrue(profile.rules().orElseThrow().openers().isEmpty());
        assertTrue(
                !Profile.CODEC
                        .encodeStart(JsonOps.INSTANCE, profile)
                        .getOrThrow()
                        .toString()
                        .contains("openers"));
        var shoulder = profile.rules().orElseThrow().nodes().get("shoulder");
        assertEquals("loaded", shoulder.exits().getFirst().target().orElseThrow().entry());
        assertEquals(18.75, shoulder.exits().getFirst().yieldAt());
        assertEquals(profile, roundTrip(JsonOps.INSTANCE, Profile.CODEC, profile));
        assertEquals(profile, roundTrip(NbtOps.INSTANCE, Profile.CODEC, profile));
        JsonObject source = new JsonObject();
        source.add("graph", Trace.json("/data/slop_combat/slop_combat/graph/sword_heavy.json"));
        source.add("profile", Trace.json("/" + FILE));
        assertEquals(
                profile,
                Profile.Source.CODEC.parse(JsonOps.INSTANCE, source).getOrThrow().profile());
    }

    @Test
    void openersAreOrderedAndEndWithADefault() throws IOException {
        JsonObject file = Trace.json("/" + FILE).getAsJsonObject();
        var rules = file.getAsJsonObject("rules");
        var rows =
                JsonParser.parseString(
                                """
                                [{"when":["hop","forward"],"target":{"graph":"trial:cut","node":"high","entry":"start"}},
                                {"when":["crouch","idle"]},{}]
                                """)
                        .getAsJsonArray();
        rules.add("openers", rows);
        Profile profile = Profile.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
        assertEquals(3, profile.rules().orElseThrow().openers().size());
        assertEquals(profile, roundTrip(NbtOps.INSTANCE, Profile.CODEC, profile));
        rows.remove(2);
        assertTrue(
                Profile.CODEC
                        .parse(JsonOps.INSTANCE, file)
                        .error()
                        .orElseThrow()
                        .message()
                        .contains("unconditional"));
        rows.add(new JsonObject());
        rows.add(new JsonObject());
        assertTrue(
                Profile.CODEC
                        .parse(JsonOps.INSTANCE, file)
                        .error()
                        .orElseThrow()
                        .message()
                        .contains("unreachable"));
    }

    @Test
    void missingRulesCannotBecomeLegacy() {
        String why =
                Profile.codec(FILE)
                        .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"version\":2}"))
                        .error()
                        .orElseThrow()
                        .message();
        assertTrue(why.contains(FILE) && why.contains("rules"), why);
    }

    @Test
    void graphLimitsTheExit() throws IOException {
        JsonObject source = new JsonObject();
        source.add("graph", Trace.json("/data/slop_combat/slop_combat/graph/sword_heavy.json"));
        source.add(
                "profile",
                JsonParser.parseString(Trace.json("/" + FILE).toString().replace("18.75", "19")));
        String why =
                Profile.Source.codec(FILE)
                        .parse(JsonOps.INSTANCE, source)
                        .error()
                        .orElseThrow()
                        .message();
        assertTrue(why.contains(FILE) && why.contains("shoulder") && why.contains("yield_at"), why);
    }

    private static void refused(String from, String to, String field) throws IOException {
        String good = Trace.json("/" + FILE).toString();
        assertTrue(good.contains(from), from);
        JsonElement invalid = JsonParser.parseString(good.replace(from, to));
        String why =
                Profile.codec(FILE)
                        .parse(JsonOps.INSTANCE, invalid)
                        .error()
                        .orElseThrow()
                        .message();
        assertTrue(why.contains(FILE) && why.contains(field), why);
    }

    @Test
    void mistakesNameTheFileAndField() throws IOException {
        refused("\"version\":2", "\"version\":2.5", "version");
        refused("\"rules\"", "\"typo\"", "typo");
        refused("\"rig\":\"trial:player\",", "", "rig");
        refused("\"required\":[\"slop_combat:sword_heavy\"]", "\"required\":[]", "required");
        refused("\"support\":\"trial:shoulder\",", "", "support");
        refused("\"carry\":0.4", "\"carry\":-1", "carry");
        refused("\"air_turn\":12", "\"air_turn\":-1", "air_turn");
        refused("\"open\":5", "\"open\":19", "open");
        refused("\"late\":10", "\"late\":-1", "late");
        refused("\"close\":1.2", "\"close\":0", "close");
        refused("\"supported\"", "\"unknown\"", "when");
        refused("\"surface\":\"edge\",", "", "surface");
        refused("\"damage\":1,", "\"damage\":1.1,", "damage");
        refused("\"wear\":1", "\"wear\":-1", "wear");
        refused("\"proc\":1.7", "\"proc\":1e999", "proc");
    }

    @Test
    void movementLimitsNameTheField() throws IOException {
        for (var key :
                java.util.List.of(
                        "air_limit", "plunge_height", "hang", "sneak_scale", "keep_sprint")) {
            var p = Trace.json("/" + FILE).getAsJsonObject();
            var rules = p.getAsJsonObject("rules");
            var motion =
                    rules.getAsJsonObject("nodes")
                            .getAsJsonObject("shoulder")
                            .getAsJsonObject("motion");
            (key.equals("air_limit") || key.equals("plunge_height") ? rules : motion)
                    .addProperty(key, -1);
            var error = Profile.CODEC.parse(JsonOps.INSTANCE, p).error().orElseThrow().message();
            assertTrue(error.contains(key), error);
        }
    }

    @Test
    void bigGraphsWithOrWithoutACompanion() throws IOException {
        var graph =
                Trace.json("/data/slop_combat/slop_combat/graph/sword_heavy.json")
                        .getAsJsonObject();
        var profile = Trace.json("/" + FILE).getAsJsonObject();
        var nodes = graph.getAsJsonObject("nodes");
        var rules = profile.getAsJsonObject("rules").getAsJsonObject("nodes");
        String previous = "shoulder";
        for (int i = 0; i < 64; i++) {
            var name = "variant" + i;
            var node = nodes.getAsJsonObject(previous);
            nodes.add(name, node.deepCopy());
            node.add(
                    "links",
                    JsonParser.parseString("[{\"on\":\"light\",\"to\":\"" + name + "\"}]"));
            nodes.getAsJsonObject(name)
                    .getAsJsonArray("blows")
                    .get(0)
                    .getAsJsonObject()
                    .addProperty("id", name);
            var variant = rules.getAsJsonObject("shoulder").deepCopy();
            var blows = variant.getAsJsonObject("blows");
            blows.add(name, blows.remove("shoulder"));
            rules.add(name, variant);
            previous = name;
        }
        var files = new JsonObject();
        files.add("graph", graph);
        assertEquals(65, Graph.CODEC.parse(JsonOps.INSTANCE, graph).getOrThrow().nodes().size());
        assertEquals(
                65,
                Profile.Source.CODEC
                        .parse(JsonOps.INSTANCE, files)
                        .getOrThrow()
                        .graph()
                        .nodes()
                        .size());
        files.add("profile", profile);
        var source = Profile.Source.CODEC.parse(JsonOps.INSTANCE, files).getOrThrow();
        assertEquals(65, source.graph().nodes().size());
        assertEquals(source, roundTrip(NbtOps.INSTANCE, Profile.Source.CODEC, source));
    }

    @Test
    void scalarStanceStaysAString() throws IOException {
        var binding =
                Trace.json("/" + FILE)
                        .getAsJsonObject()
                        .getAsJsonObject("rules")
                        .getAsJsonObject("binding");
        var read = Profile.Binding.CODEC.parse(JsonOps.INSTANCE, binding).getOrThrow();
        assertEquals(
                "trial:sword",
                Profile.Binding.CODEC
                        .encodeStart(JsonOps.INSTANCE, read)
                        .getOrThrow()
                        .getAsJsonObject()
                        .get("stance")
                        .getAsString());
    }

    @Test
    void contextTableSurvivesRegistrySync() throws IOException {
        var json = Trace.json("/" + FILE).getAsJsonObject();
        var binding = json.getAsJsonObject("rules").getAsJsonObject("binding");
        var stance =
                JsonParser.parseString(
                                """
                                    {"animation":"trial:carry","rows":[{"when":["supported","moved"],"pose":"walk"},{"pose":"load"}]}
                                """)
                        .getAsJsonObject();
        binding.add("stance", stance);
        var value = Profile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(value, roundTrip(NbtOps.INSTANCE, Profile.CODEC, value));
        assertEquals(value, roundTrip(JsonOps.INSTANCE, Profile.CODEC, value));
        for (String bad :
                java.util.List.of(
                        "[]",
                        "[{}]",
                        "[{\"pose\":\"x\",\"target\":\"a\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"moved\"]}]",
                        "[{\"pose\":\"x\"},{\"pose\":\"y\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"air\"]},{\"pose\":\"y\",\"when\":[\"hop\"]},{\"pose\":\"z\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"idle\",\"left\"]},{\"pose\":\"z\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"air_ready\"]},{\"pose\":\"z\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"held\"]},{\"pose\":\"z\"}]",
                        "[{\"pose\":\"x\",\"when\":[\"fake\"]},{\"pose\":\"z\"}]")) {
            stance.add("rows", JsonParser.parseString(bad));
            assertTrue(Profile.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), bad);
        }
    }
}
