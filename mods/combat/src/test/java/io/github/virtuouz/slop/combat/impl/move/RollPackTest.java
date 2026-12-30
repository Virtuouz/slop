package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Read the optional film pack with the server codecs, including the borrowed exits. */
@EnabledIfSystemProperty(named = "slop.roll.pack", matches = ".+")
class RollPackTest {
    private static <T> T read(Codec<T> codec, String kind, ResourceLocation id) {
        var mod = Path.of(System.getProperty("slop.combat.folder"));
        var key = Path.of("data", id.getNamespace(), "slop_combat", kind, id.getPath() + ".json");
        for (var root :
                List.of(
                        Path.of(System.getProperty("slop.roll.pack")),
                        mod.resolve("build/trialSword"),
                        mod.resolve("src/main/resources"),
                        mod.resolve("src/gametest/resources"))) {
            var file = root.resolve(key);
            if (Files.exists(file)) {
                try {
                    return codec.parse(
                                    JsonOps.INSTANCE,
                                    JsonParser.parseString(Files.readString(file)))
                            .getOrThrow();
                } catch (Exception ex) {
                    throw new AssertionError(file + " " + ex, ex);
                }
            }
        }
        throw new AssertionError(key);
    }

    @Test
    void tenDrawings() {
        int count = 0;
        for (String name : List.of("dagger", "daggers", "sword")) {
            var id = ResourceLocation.parse("slop_combat:trial_" + name);
            var graph = read(Graph.STAGED, "graph", id);
            var profile = read(Profile.CODEC, "profile", id);
            var plan = Plan.of(id, graph, c -> read(BladePath.CODEC, "path", c)).getOrThrow();
            var bundle =
                    Plan.bind(
                                    id,
                                    read(Plan.Manifest.CODEC, "manifest", id),
                                    k ->
                                            DataResult.success(
                                                    new Plan(k, graph, plan.paths(), profile)),
                                    k ->
                                            DataResult.success(
                                                    read(Plan.SupportIndex.CODEC, "support", k)))
                            .getOrThrow();
            var rules = profile.rules().orElseThrow();
            graph.nodes()
                    .forEach((key, part) -> {
                        for (var blow : part.blows()) {
                            var stroke = rules.nodes().get(key).blows().get(blow.id());
                            var binding = rules.binding();
                            var calibration =
                                    read(
                                            Calibration.CODEC,
                                            "calibration",
                                            stroke.hand() == Graph.Side.MAIN
                                                    ? binding.main()
                                                    : binding.off().orElseThrow());
                            assertEquals(
                                    plan.edge(blow), calibration.sections().get(stroke.surface()));
                            assertTrue(calibration.sections().containsKey(stroke.solid()));
                        }
                    });
            for (var node : bundle.root().profile().rules().orElseThrow().nodes().values()) {
                if (node.dodge().isEmpty()) continue;
                var roll = node.dodge().get();
                assertTrue(roll.drawn());
                assertTrue(node.exits().getFirst().yieldAt() < roll.ticks());
                assertEquals(
                        name.equals("sword")
                                || node.motion().support().getPath().endsWith("dagger_back"),
                        roll.optional().isEmpty());
                assertEquals(name.equals("daggers"), roll.flying(2));
                count++;
            }
        }
        assertEquals(10, count);
    }
}
