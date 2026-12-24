package io.github.virtuouz.slop.tooltips.impl.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TooltipStyleTest {
    private static DataResult<TooltipStyle> read(String json) {
        return TooltipStyle.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void theSmallestStyleIsABoxOfTwoColors() {
        TooltipStyle style =
                read("{\"background\": [\"#101010\", \"#80101010\"],"
                                + " \"border\": [\"#ffffff\", \"#000000\"]}")
                        .getOrThrow();
        assertEquals(List.of(0xFF101010, 0x80101010), style.background());
        assertEquals(0, style.sideReach());
        assertEquals(0, style.minWidth());
    }

    @Test
    void wrongColorsAndMissingFieldsAreErrors() {
        String border = "\"border\": [\"#ffffff\", \"#000000\"]";
        for (String background : new String[] {"[\"red\", \"#000000\"]", "[\"#000000\"]"}) {
            assertTrue(read("{\"background\": " + background + ", " + border + "}").isError());
        }
        assertTrue(read("{" + border + "}").isError());
    }

    @Test
    void theModsOwnStylesLoadWithTheirPictures() throws IOException, URISyntaxException {
        Path minimal =
                Path.of(
                        getClass()
                                .getResource("/assets/slop_tooltips/tooltip_styles/minimal.json")
                                .toURI());
        try (Stream<Path> files = Files.list(minimal.getParent())) {
            List<Path> styles = files.toList();
            assertEquals(5, styles.size());
            for (Path file : styles) {
                TooltipStyle style = read(Files.readString(file)).getOrThrow();
                style.arts()
                        .flatMap(art ->
                                Stream.concat(Stream.of(art.texture()), art.accent().stream()))
                        .forEach(texture ->
                                assertTrue(
                                        getClass()
                                                        .getResource(
                                                                "/assets/"
                                                                        + texture.getNamespace()
                                                                        + "/"
                                                                        + texture.getPath())
                                                != null,
                                        texture.toString()));
                // Only the highest tier and named weapons move, and the mod has neither.
                assertTrue(style.arts().allMatch(art -> art.frames() == 1));
            }
        }
    }
}
