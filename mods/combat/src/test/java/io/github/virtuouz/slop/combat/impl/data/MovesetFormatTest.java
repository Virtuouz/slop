package io.github.virtuouz.slop.combat.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.DualStyle;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class MovesetFormatTest {
    private static final String SWING =
            "{\"shape\":{\"type\":\"arc\",\"reach\":3,\"angle\":90},"
                    + "\"hit_at\":0.5,\"duration\":1,\"damage\":1}";

    private static List<Path> shipped(String folder) throws IOException, URISyntaxException {
        Path path =
                Path.of(
                        MovesetFormatTest.class
                                .getResource("/data/slop_combat/slop_combat/" + folder)
                                .toURI());
        try (Stream<Path> files = Files.list(path)) {
            return files.sorted().toList();
        }
    }

    private static <T> T read(Codec<T> codec, Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                    .getOrThrow(message -> new AssertionError(file + ": " + message));
        }
    }

    private static <T> Loaded<T> load(Codec<T> codec, String json) {
        return Loaded.codec(codec)
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .getOrThrow();
    }

    private static <D, T> T roundTrip(DynamicOps<D> ops, Codec<T> codec, T value) {
        return codec.parse(ops, codec.encodeStart(ops, value).getOrThrow()).getOrThrow();
    }

    @Test
    void everyShippedMovesetReadsAndIsBalanced() throws Exception {
        List<Path> files = shipped("moveset");
        assertTrue(
                files.stream()
                        .map(p -> p.getFileName().toString())
                        .toList()
                        .containsAll(
                                List.of("axe.json", "dagger.json", "hammer.json", "sword.json")));
        for (Path file : files) {
            Moveset moveset = read(Moveset.CODEC, file);
            assertTrue(moveset.balanced(), file + ": " + moveset.comboDamagePerTime());
            // What the server sends must arrive unchanged.
            assertEquals(moveset, roundTrip(NbtOps.INSTANCE, Moveset.CODEC, moveset));
            assertEquals(moveset, roundTrip(JsonOps.INSTANCE, Moveset.CODEC, moveset));
        }
    }

    @Test
    void everyShippedWeaponEntryReads() throws Exception {
        for (Path file : shipped("weapon")) {
            WeaponEntry entry = read(WeaponEntry.CODEC, file);
            assertEquals(entry, roundTrip(NbtOps.INSTANCE, WeaponEntry.CODEC, entry));
        }
    }

    @Test
    void balanceAllowsTwoPercent() {
        assertTrue(combo(0.98).balanced());
        assertTrue(combo(1.02).balanced());
        assertFalse(combo(0.97).balanced());
        assertFalse(combo(1.03).balanced());
    }

    private static Moveset combo(double damage) {
        String swing = SWING.replace("\"damage\":1", "\"damage\":" + damage);
        return load(Moveset.CODEC, "{\"light\":[" + swing + "]}").value().orElseThrow();
    }

    @Test
    void errorsNameTheField() {
        assertError(SWING.replace("0.5", "1.5"), "hit_at: must be 0.0 to 1.0, got 1.5");
        assertError(SWING.replace("\"duration\":1,", ""), "duration");
        assertError(SWING.replace("\"reach\":3", "\"reach\":-1"), "reach: must be");
        assertError(SWING.replace("\"arc\"", "\"star\""), "unknown shape \"star\"");
        assertError(SWING.replace("\"damage\":1", "\"damage\":1,\"stager\":5"), "stager");
        assertError(SWING.replace("\"angle\":90", "\"angle\":90,\"hight\":2"), "hight");
    }

    private static final Codec<DualStyle> DUAL = DualStyle.CODEC;

    private static void assertError(String swing, String expected) {
        Loaded<Moveset> loaded = load(Moveset.CODEC, "{\"light\":[" + swing + "]}");
        assertTrue(loaded.value().isEmpty(), swing);
        assertTrue(loaded.error().contains(expected), loaded.error());
    }

    @Test
    void movesAreOptionalAndGoThere() {
        String swings = "{\"light\":[" + SWING + "]";
        assertTrue(load(Moveset.CODEC, swings + "}").value().orElseThrow().moves().isEmpty());
        Loaded<Moveset> both =
                load(Moveset.CODEC, swings + ",\"moves\":{\"light\":\"a:b\",\"heavy\":\"a:c\"}}");
        Moves moves = both.value().orElseThrow().moves().orElseThrow();
        assertEquals("a:b", moves.light().toString());
        assertEquals("a:c", moves.heavy().orElseThrow().toString());
        Codec<Loaded<Moveset>> codec = Loaded.codec(Moveset.CODEC);
        assertEquals(both.value(), roundTrip(NbtOps.INSTANCE, codec, both).value());
        for (String wrong : new String[] {"{}", "{\"light\":\"a:b\",\"havy\":\"a:c\"}"}) {
            Loaded<Moveset> loaded = load(Moveset.CODEC, swings + ",\"moves\":" + wrong + "}");
            assertTrue(loaded.value().isEmpty(), wrong);
            assertTrue(loaded.error().contains("moves"), loaded.error());
        }
    }

    @Test
    void aPairMayHaveMovesToo() {
        String style = "{\"light\":[{\"hand\":\"off\",\"attack\":" + SWING + "}]";
        DualStyle plain =
                DUAL.parse(JsonOps.INSTANCE, JsonParser.parseString(style + "}")).getOrThrow();
        assertTrue(plain.moves().isEmpty());
        DualStyle moves =
                DUAL.parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(style + ",\"moves\":{\"light\":\"a:b\"}}"))
                        .getOrThrow();
        assertEquals("a:b", moves.moves().orElseThrow().light().toString());
    }

    @Test
    void aBrokenEntryIsSentAsOneThatStaysBroken() {
        Codec<Loaded<Moveset>> codec = Loaded.codec(Moveset.CODEC);
        Loaded<Moveset> broken = load(Moveset.CODEC, "{\"light\":[]}");
        assertTrue(roundTrip(NbtOps.INSTANCE, codec, broken).value().isEmpty());
    }

    @Test
    void weaponEntriesNeedItemsOrAttributes() {
        for (String json :
                new String[] {
                    "{\"moveset\":\"slop_combat:sword\"}",
                    "{\"moveset\":\"slop_combat:sword\",\"items\":\"#a:b\",\"attributes\":{}}",
                    "{\"moveset\":\"slop_combat:sword\",\"attributes\":{\"max_speed\":1}}",
                    "{\"moveset\":\"slop_combat:sword\",\"items\":\"Not an ID\"}"
                }) {
            assertTrue(load(WeaponEntry.CODEC, json).value().isEmpty(), json);
        }
        JsonElement list =
                JsonParser.parseString(
                        "{\"moveset\":\"slop_combat:none\",\"items\":[\"#a:b\",\"c:d\"],"
                                + "\"fabric:load_conditions\":[]}");
        assertEquals(
                2,
                WeaponEntry.CODEC
                        .parse(JsonOps.INSTANCE, list)
                        .getOrThrow()
                        .items()
                        .orElseThrow()
                        .size());
    }
}
