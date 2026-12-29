package io.github.virtuouz.slop.graves.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class ClipTest {
    private static final Path MOD = Path.of(System.getProperty("slop.graves.folder"));
    private static final Path ART = MOD.resolve("art/game");
    private static final Path GAME = MOD.resolve("src/main/resources/assets/slop_graves");

    @Test
    void eachLastsAsLongAsInTheArt() throws IOException {
        var clips =
                JsonParser.parseString(
                                Files.readString(
                                        ART.resolve("animations/entity/sorrow.animation.json")))
                        .getAsJsonObject()
                        .getAsJsonObject("animations");
        for (Clip clip : Clip.values()) {
            var one = clips.getAsJsonObject(clip.id());
            assertNotNull(one, clip.id());
            if (!clip.loops()) {
                assertEquals(one.get("animation_length").getAsDouble(), clip.seconds(), clip.id());
            }
        }
    }

    @Test
    void theGameHasTheLatestArt() throws IOException {
        for (String file :
                new String[] {
                    "geo/entity/sorrow.geo.json",
                    "animations/entity/sorrow.animation.json",
                    "textures/entity/sorrow.png",
                    "textures/entity/sorrow_glowmask.png"
                }) {
            assertArrayEquals(
                    Files.readAllBytes(ART.resolve(file)),
                    Files.readAllBytes(GAME.resolve(file)),
                    file);
        }
    }
}
