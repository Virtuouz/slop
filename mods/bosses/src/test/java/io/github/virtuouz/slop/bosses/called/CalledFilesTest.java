package io.github.virtuouz.slop.bosses.called;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the files of called creatures and of the attacks that call them say. */
class CalledFilesTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }

    private static CreatureType creature(JsonElement json) {
        return CreatureType.codec(SlopBosses.id("one"))
                .parse(JsonOps.INSTANCE, json)
                .getOrThrow(IllegalArgumentException::new);
    }

    private static CallSettings call(String text) {
        return CallSettings.CODEC.parse(JsonOps.INSTANCE, json(text)).getOrThrow();
    }

    private static String mistake(JsonObject creature) {
        return CreatureType.codec(SlopBosses.id("one"))
                .parse(JsonOps.INSTANCE, creature)
                .error()
                .orElseThrow()
                .message();
    }

    private static JsonObject good() {
        return json(
                "{'health': 6, 'width': 0.7, 'height': 0.8, 'rim': '#ff6a1e',"
                        + " 'gives_up_seconds': 40, 'moves': 'slop_bosses:walk',"
                        + " 'does': {'type': 'slop_bosses:hit', 'damage': 3}}");
    }

    @Test
    void aCreatureIsReadAndItsMistakesAreNamed() {
        CreatureType one = creature(good());
        assertEquals(0xff6a1e, one.rim());
        assertEquals(new Moves.Walk(0.28), one.moves());
        assertEquals(3, ((Acts.Hit) one.does()).damage());

        JsonObject typo = good();
        typo.addProperty("helth", 3);
        assertTrue(mistake(typo).contains("helth"), mistake(typo));
        JsonObject act = good();
        act.getAsJsonObject("does").addProperty("dammage", 3);
        assertTrue(mistake(act).contains("dammage"), mistake(act));
        JsonObject move = good();
        move.addProperty("moves", "slop_bosses:swim");
        assertTrue(mistake(move).contains("slop_bosses:swim"), mistake(move));
        JsonObject color = good();
        color.addProperty("rim", "red");
        assertTrue(mistake(color).contains("red"), mistake(color));
    }

    @Test
    void everyShippedCreatureCanBeReadAndHasAName() throws Exception {
        JsonObject lang = resource("/assets/slop_bosses/lang/en_us.json");
        Path folder = Path.of(getClass().getResource("/data/slop_bosses/boss_creature").toURI());
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                creature(JsonParser.parseString(Files.readString(file)));
                String name = file.getFileName().toString().replace(".json", "");
                assertTrue(lang.has("creature.slop_bosses." + name), name + " has no name");
            }
        }
    }

    @Test
    void everyShippedCallNamesCreaturesThatExist() throws Exception {
        Path folder = Path.of(getClass().getResource("/data/slop_bosses/boss_fight").toURI());
        int calls = 0;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                JsonObject fight = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (var attack : fight.getAsJsonObject("attacks").entrySet()) {
                    JsonObject json = attack.getValue().getAsJsonObject();
                    if (!json.has("kind")
                            || !json.get("kind").getAsString().equals("slop_bosses:call")) {
                        continue;
                    }
                    calls++;
                    CallSettings settings =
                            CallSettings.CODEC
                                    .parse(JsonOps.INSTANCE, json.get("settings"))
                                    .getOrThrow();
                    assertNull(settings.problem(), file + " " + attack.getKey());
                    for (ResourceLocation id : settings.creatures().keySet()) {
                        assertNotNull(
                                resource(
                                        "/data/"
                                                + id.getNamespace()
                                                + "/boss_creature/"
                                                + id.getPath()
                                                + ".json"));
                    }
                }
            }
        }
        assertTrue(calls >= 3, "Only " + calls + " calls were looked at");
    }

    private JsonObject resource(String path) throws IOException {
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull(in, path + " is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    @Test
    void wavesGrowWithPlayersAndWithEachOther() {
        CallSettings.Waves waves =
                call("{'waves': {'per_player': 50, 'per_wave': 25, 'at_once': 10,"
                                + " 'at_once_per_player': 5}}")
                        .waves();
        assertEquals(4, waves.size(4, 0, 1));
        assertEquals(6, waves.size(4, 0, 2));
        assertEquals(5, waves.size(4, 1, 1));
        assertEquals(12, waves.size(4, 2, 3));
        assertEquals(Calls.MOST, waves.size(4, 100, 8));
        assertEquals(10, waves.room(1));
        assertEquals(20, waves.room(3));
        assertEquals(Calls.MOST, waves.room(50));
    }

    @Test
    void eachFurtherPlayerAddsHalf() {
        CallSettings usual = call("{}");
        assertEquals(50, usual.portal().healthPerPlayer());
        assertEquals(50, usual.waves().perPlayer());
    }

    @Test
    void whatCouldNeverEndIsRefused() {
        String creatures = "'creatures': {'slop_bosses:one': 2}";
        assertNull(call("{" + creatures + "}").problem());
        assertNotNull(call("{}").problem());
        assertNotNull(call("{" + creatures + ", 'from': 'ground'}").problem());
        assertNull(call("{" + creatures + ", 'from': 'ground', 'waves': {'count': 1}}").problem());
        assertNotNull(call("{" + creatures + ", 'nearest': 9, 'farthest': 3}").problem());
    }
}
