package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Carry;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ClipsTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    private static final Path DATA = MOD.resolve("src/main/resources/data/slop_combat/slop_combat");
    private static final ResourceLocation SWORD = ResourceLocation.parse("slop_combat:sword");
    private static final ResourceLocation MIDDLE = ResourceLocation.parse("trial:middle");
    private static final ResourceLocation RIG = ResourceLocation.parse("trial:player");
    private static final ResourceLocation MAIN = ResourceLocation.parse("trial:steel");
    private final Map<ResourceLocation, Plan.SupportIndex> support = new HashMap<>();
    private final Map<ResourceLocation, Plan.Bake> bakes = new HashMap<>();
    private final Map<ResourceLocation, Clip> clips = new HashMap<>();
    private final Map<ResourceLocation, String> hashes = new HashMap<>();
    private final Map<String, Profile.Node> nodes = new HashMap<>();
    private final Map<String, BladePath> paths = new HashMap<>();
    private final Graph graph;
    private Profile.Binding binding;
    private final String hash;

    ClipsTest() throws IOException {
        var json =
                JsonParser.parseString(Files.readString(DATA.resolve("graph/sword.json")))
                        .getAsJsonObject();
        json.getAsJsonObject("nodes")
                .getAsJsonObject("middle")
                .addProperty("clip", MIDDLE.toString());
        graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var path =
                BladePath.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(DATA.resolve("path/sword.json"))))
                        .getOrThrow();
        var tracks = new HashMap<>(path.tracks());
        tracks.put("stand", tracks.get("main"));
        var bytes =
                Files.readAllBytes(
                        MOD.resolve(
                                "src/main/resources/assets/slop_combat/slop_combat/clip/sword.clip"));
        hash = Clips.digest(bytes);
        var sample =
                Profile.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(
                                                MOD.resolve(
                                                        "src/test/resources/profile/sword_heavy.json"))))
                        .getOrThrow()
                        .rules()
                        .orElseThrow();
        binding =
                new Profile.Binding(
                        SWORD,
                        RIG,
                        MAIN,
                        Optional.empty(),
                        sample.binding().manifest(),
                        List.of(SWORD),
                        Map.of(),
                        List.of());
        var template = sample.nodes().get("shoulder");
        graph.nodes()
                .forEach((name, node) -> {
                    var id = node.clip();
                    paths.put(name, new BladePath(tracks));
                    clips.put(id, Clip.read(bytes));
                    hashes.put(id, hash);
                    bakes.put(
                            id,
                            new Plan.Bake(
                                    id,
                                    hash,
                                    path.ticks(),
                                    Map.of(Graph.Side.MAIN, MAIN),
                                    List.of()));
                    support.put(
                            id,
                            new Plan.SupportIndex(
                                    2,
                                    Map.of(Graph.Side.MAIN, "main"),
                                    Map.of("edge", "main"),
                                    Map.of("blade", "main"),
                                    Map.of("start", node.from())));
                    nodes.put(
                            name,
                            new Profile.Node(
                                    new Profile.Motion(id, 0, 0, 0, 0),
                                    List.of(),
                                    List.of(),
                                    template.budget(),
                                    Map.of(name, template.blows().get("shoulder")),
                                    Optional.empty()));
                });
    }

    private DataResult<Plan.Bundle> bind() {
        var profile = new Profile(2, Optional.of(new Profile.Companion(binding, nodes)));
        var plan = new Plan(SWORD, graph, paths, profile);
        var manifest =
                new Plan.Manifest("test-811", RIG, binding.stance().animation(), hash, bakes);
        return Plan.bind(
                SWORD,
                manifest,
                id -> DataResult.success(plan),
                id -> DataResult.success(support.get(id)));
    }

    @Test
    void onlyMiddleClipRemoved() {
        var bundle = bind().getOrThrow();
        assertTrue(new Clips.Art(clips, hashes, Map.of(SWORD, hash)).problem(bundle).isEmpty());
        clips.remove(MIDDLE);
        var error = new Clips.Art(clips, hashes, Map.of(SWORD, hash)).problem(bundle).orElseThrow();
        assertTrue(error.contains("nodes.middle") && error.contains("trial:middle"), error);
    }

    @Test
    void wrongBytesUnderTheRightName() {
        hashes.put(MIDDLE, "0".repeat(64));
        var error =
                new Clips.Art(clips, hashes, Map.of(SWORD, hash))
                        .problem(bind().getOrThrow())
                        .orElseThrow();
        assertTrue(error.contains("middle") && error.contains("SHA-256"), error);
    }

    @Test
    void onlyStandRemoved() {
        bind().getOrThrow();
        var tracks = new HashMap<>(paths.get("middle").tracks());
        tracks.remove("stand");
        paths.put("middle", new BladePath(tracks));
        String error = bind().error().orElseThrow().message();
        assertTrue(error.contains("middle") && error.contains("stand"), error);
    }

    @Test
    void onlySocketRemoved() {
        bind().getOrThrow();
        var art = support.get(MIDDLE);
        support.put(
                MIDDLE,
                new Plan.SupportIndex(2, Map.of(), art.strike(), art.solid(), art.entries()));
        String error = bind().error().orElseThrow().message();
        assertTrue(error.contains("middle") && error.contains("main socket"), error);
    }

    @Test
    void missingEntryOrBridgeAndShadowedExits() {
        var target = new Profile.Target(SWORD, "middle", "start");
        var exit = new Profile.Exit(Profile.Request.LIGHT, 0, 1, 0, List.of(), Optional.of(target));
        exits(List.of(exit));
        bind().getOrThrow();
        exits(List.of(exit, exit));
        rejected("unreachable");
        exits(
                List.of(
                        new Profile.Exit(
                                Profile.Request.LIGHT,
                                0,
                                1,
                                0,
                                List.of(Profile.Condition.HURT),
                                Optional.of(target))));
        rejected("unconditional");
        exits(
                List.of(
                        new Profile.Exit(
                                Profile.Request.LIGHT, 0, 1, 3, List.of(), Optional.of(target))));
        rejected("bridge");
        exits(
                List.of(
                        new Profile.Exit(
                                Profile.Request.LIGHT,
                                0,
                                1,
                                0,
                                List.of(),
                                Optional.of(new Profile.Target(SWORD, "middle", "absent")))));
        rejected("absent");
    }

    private void rejected(String field) {
        String message = bind().error().orElseThrow().message();
        assertTrue(message.contains("middle") && message.contains(field), message);
    }

    private void exits(List<Profile.Exit> exits) {
        var old = nodes.get("middle");
        nodes.put(
                "middle",
                new Profile.Node(
                        old.motion(),
                        exits,
                        old.roll(),
                        old.budget(),
                        old.blows(),
                        old.milestone()));
    }

    @Test
    void automaticCycle() {
        exits(
                List.of(
                        new Profile.Exit(
                                Profile.Request.AUTO,
                                0,
                                1,
                                0,
                                List.of(),
                                Optional.of(new Profile.Target(SWORD, "middle", "start")))));
        rejected("cycle");
    }

    @Test
    void releaseSurvivesRegistrySync() {
        var manifest = bind().getOrThrow().manifest();
        var codec = Plan.Manifest.CODEC;
        assertEquals(
                manifest,
                codec.parse(
                                NbtOps.INSTANCE,
                                codec.encodeStart(NbtOps.INSTANCE, manifest).getOrThrow())
                        .getOrThrow());
        var index = support.get(MIDDLE);
        var art = Plan.SupportIndex.CODEC;
        assertEquals(
                index,
                art.parse(NbtOps.INSTANCE, art.encodeStart(NbtOps.INSTANCE, index).getOrThrow())
                        .getOrThrow());
    }

    @Test
    void artUsesManifestNameEvenWhenStyleIsDifferent() {
        var bundle = bind().getOrThrow();
        var style = ResourceLocation.parse("trial:rapier");
        assertTrue(
                new Clips.Art(clips, hashes, Map.of(style, hash))
                        .problem(bundle)
                        .orElseThrow()
                        .contains("animation/" + SWORD));
        assertTrue(new Clips.Art(clips, hashes, Map.of(SWORD, hash)).problem(bundle).isEmpty());
    }

    @Test
    void boundDrawingCanDifferFromGraphAndMustCoverTheTable() {
        var carry = new Carry(MIDDLE, List.of(new Carry.Row(List.of(), "load")));
        binding =
                new Profile.Binding(
                        carry,
                        RIG,
                        MAIN,
                        Optional.empty(),
                        binding.manifest(),
                        List.of(SWORD),
                        Map.of(),
                        List.of());
        var bundle = bind().getOrThrow();
        var drawing =
                AnimationSet.read(
                        JsonParser.parseString(
                                        """
                                            {"light":[[{"at":1}]],"locomotion":{"poses":{"load":{"pose":{"hand":[7,13,1],"view_hand":[0.5,-0.4,0.8]}}}}}
                                        """)
                                .getAsJsonObject());
        var art = new Clips.Art(clips, hashes, Map.of(MIDDLE, hash), Map.of(MIDDLE, drawing));
        assertTrue(art.problem(bundle).isEmpty());
        var missing = new Clips.Art(clips, hashes, Map.of(MIDDLE, hash), Map.of(SWORD, drawing));
        assertTrue(missing.problem(bundle).orElseThrow().contains("missing stance pose"));
        var bad =
                new Clips.Art(
                        clips, hashes, Map.of(MIDDLE, "0".repeat(64)), Map.of(MIDDLE, drawing));
        assertTrue(bad.problem(bundle).orElseThrow().contains("SHA-256"));
    }
}
