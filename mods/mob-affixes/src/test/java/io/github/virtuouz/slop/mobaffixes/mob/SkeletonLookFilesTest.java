package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class SkeletonLookFilesTest {
    private static final String ASSETS = "/assets/slop_mob_affixes/";
    private static final List<String> LOOKS =
            List.of("skeleton_leather", "skeleton_gold", "skeleton_iron", "skeleton_diamond");

    // GeckoLib cuts out of the texture every pixel that the glow picture doesn't leave wholly
    // empty, and draws it as see-through as it is there. So anything in between makes a hole in
    // the model.
    @Test
    void eachGlowPixelIsEmptyOrSolid() throws IOException {
        for (String look : LOOKS) {
            String file = ASSETS + "textures/entity/look/skeleton/" + look + "_glowmask.png";
            try (InputStream in = getClass().getResourceAsStream(file)) {
                BufferedImage image = ImageIO.read(in);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int argb = image.getRGB(x, y);
                        assertTrue(argb == 0 || argb >>> 24 == 255, file + " at " + x + " " + y);
                    }
                }
            }
        }
    }

    // The game removes a dead mob after 20 ticks, and the change to the animation takes two.
    @Test
    void eachDeathIsOverBeforeTheBodyIsGone() throws IOException {
        for (String look : LOOKS) {
            double seconds =
                    json("animations/look/skeleton/" + look + ".animation.json")
                            .getAsJsonObject("animations")
                            .getAsJsonObject("death")
                            .get("animation_length")
                            .getAsDouble();
            assertTrue(seconds <= 0.9, look + " takes " + seconds);
        }
    }

    // The server sets one mark for each stack of Flesh Price, up to four.
    @Test
    void diamondLosesSomethingForEachStack() throws IOException {
        JsonObject parts = json("looks/skeleton/skeleton_diamond.json").getAsJsonObject("parts");
        for (int stack = 1; stack <= 4; stack++) {
            assertTrue(parts.has("flesh_price_" + stack), "stack " + stack);
        }
    }

    // The throw takes the bow's place (#87), and the server says when the shard leaves.
    @Test
    void diamondThrowsInsteadOfDrawing() throws IOException {
        JsonObject animations =
                json("animations/look/skeleton/skeleton_diamond.animation.json")
                        .getAsJsonObject("animations");
        assertTrue(animations.has("bone_throw"));
        assertTrue(!animations.has("draw_bow"));
        JsonObject look = json("looks/skeleton/skeleton_diamond.json");
        assertTrue(look.getAsJsonObject("strikes").has("bone_throw"));
        assertTrue(look.getAsJsonObject("parts").has("playing_bone_throw"));
    }

    private JsonObject json(String file) throws IOException {
        try (Reader reader =
                new InputStreamReader(
                        getClass().getResourceAsStream(ASSETS + file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
