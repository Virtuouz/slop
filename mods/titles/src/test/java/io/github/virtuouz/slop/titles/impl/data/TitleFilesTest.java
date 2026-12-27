package io.github.virtuouz.slop.titles.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.titles.impl.Kinds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TitleFilesTest {
    private static final Path RESOURCES = Path.of(System.getProperty("slop.titles.assets"));
    private final List<String> problems = new ArrayList<>();

    /** Texts of the game need its registries. */
    @BeforeAll
    static void startTheGame() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private void broken(ResourceLocation id, String why) {
        problems.add(id + ": " + why);
    }

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    private static Map<ResourceLocation, JsonElement> files(String side, String kind)
            throws IOException {
        Path folder = RESOURCES.resolve(side + "/slop_titles/titles/" + kind);
        Map<ResourceLocation, JsonElement> files = new TreeMap<>();
        if (!Files.exists(folder)) {
            return files;
        }
        try (Stream<Path> found = Files.walk(folder)) {
            for (Path file : found.filter(Files::isRegularFile).toList()) {
                String name = folder.relativize(file).toString().replace('\\', '/');
                files.put(
                        Kinds.id(name.replace(".json", "")),
                        JsonParser.parseString(Files.readString(file)));
            }
        }
        return files;
    }

    private <T> Map<ResourceLocation, T> read(String side, String kind, Codec<T> codec)
            throws IOException {
        return TitleFiles.parse(
                TitleFiles.withParents(files(side, kind), this::broken), codec, this::broken);
    }

    /** What comes with the mod is whole: every picture, font, style and card it names exists. */
    @Test
    void ourOwnFilesAreFine() throws IOException {
        Map<ResourceLocation, TitleFont> fonts = read("assets", "font", TitleFont.CODEC);
        Map<ResourceLocation, TitleStyle> styles = read("assets", "style", TitleStyle.CODEC);
        Map<ResourceLocation, BarFile> bars = read("assets", "bar", BarFile.CODEC);
        Map<ResourceLocation, Card> cards = read("assets", "card", Card.CODEC);
        assertEquals(List.of(), problems);
        assertFalse(styles.isEmpty() || fonts.isEmpty() || bars.isEmpty());
        styles.values()
                .forEach(style -> {
                    style.fonts()
                            .forEach(font -> assertTrue(fonts.containsKey(font), font::toString));
                    style.textures().forEach(TitleFilesTest::exists);
                });
        fonts.values().forEach(font -> exists(font.texture()));
        bars.values()
                .forEach(bar ->
                        assertTrue(styles.get(bar.style()).bar().isPresent(), bar::toString));
        for (String side : List.of("assets", "data")) {
            for (Trigger trigger : read(side, "trigger", Trigger.CODEC).values()) {
                Stream.concat(trigger.first().stream(), Stream.of(trigger.card()))
                        .forEach(either ->
                                either.ifLeft(card ->
                                                assertTrue(cards.containsKey(card), card::toString))
                                        .ifRight(card ->
                                                assertTrue(
                                                        styles.containsKey(card.style())
                                                                && styles.get(card.style())
                                                                        .card()
                                                                        .isPresent(),
                                                        card::toString)));
            }
        }
        assertEquals(List.of(), problems);
    }

    private static void exists(ResourceLocation texture) {
        Path file = RESOURCES.resolve("assets/" + texture.getNamespace() + "/" + texture.getPath());
        assertTrue(Files.exists(file), file::toString);
    }

    @Test
    void aBrokenFileIsNamedAndLeftOut() {
        Map<ResourceLocation, JsonElement> files =
                new TreeMap<>(
                        Map.of(
                                id("t:good"),
                                JsonParser.parseString("{\"style\": \"t:a\"}"),
                                id("t:bad"),
                                JsonParser.parseString(
                                        "{\"style\": \"t:a\", \"importance\": 900}")));
        Map<ResourceLocation, Card> cards = TitleFiles.parse(files, Card.CODEC, this::broken);
        assertEquals(Set.of(id("t:good")), cards.keySet());
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().startsWith("t:bad: "));
    }

    @Test
    void aStyleTakesFromItsParent() {
        Map<ResourceLocation, JsonElement> files =
                Map.of(
                        id("t:a"),
                        JsonParser.parseString("{\"x\": {\"p\": 1, \"q\": [1, 2]}}"),
                        id("t:b"),
                        JsonParser.parseString("{\"parent\": \"t:a\", \"x\": {\"q\": [3]}}"),
                        id("t:c"),
                        JsonParser.parseString("{\"parent\": \"t:none\"}"),
                        id("t:d"),
                        JsonParser.parseString("{\"parent\": \"t:d\"}"));
        Map<ResourceLocation, JsonElement> whole = TitleFiles.withParents(files, this::broken);
        assertEquals(
                JsonParser.parseString("{\"x\": {\"p\": 1, \"q\": [3]}}"), whole.get(id("t:b")));
        assertEquals(
                List.of("t:c: Missing parent t:none", "t:d: Is its own parent"),
                problems.stream().sorted().toList());
    }

    /** Or a still picture would move like its parent's, and show parts that it doesn't have. */
    @Test
    void aPictureIsTakenWholeOrNotAtAll() {
        Map<ResourceLocation, JsonElement> files =
                Map.of(
                        id("t:a"),
                        JsonParser.parseString("{\"back\": {\"texture\": \"t:x\", \"frames\": 5}}"),
                        id("t:b"),
                        JsonParser.parseString(
                                "{\"parent\": \"t:a\", \"back\": {\"texture\": \"t:y\"}}"));
        assertEquals(
                JsonParser.parseString("{\"back\": {\"texture\": \"t:y\"}}"),
                TitleFiles.withParents(files, this::broken).get(id("t:b")));
    }

    @Test
    void anUnknownKindOrCardIsWrong() {
        Trigger trigger =
                Trigger.CODEC
                        .parse(
                                com.mojang.serialization.JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        "{\"on\": \"t:kind\", \"of\": [\"*\"], \"card\": \"t:card\"}"))
                        .getOrThrow();
        assertEquals(
                "Unknown kind of trigger t:kind",
                TitleFiles.wrong(trigger, kind -> false, card -> true));
        assertEquals("Missing card t:card", TitleFiles.wrong(trigger, kind -> true, card -> false));
        assertEquals(null, TitleFiles.wrong(trigger, kind -> true, card -> true));
    }
}
