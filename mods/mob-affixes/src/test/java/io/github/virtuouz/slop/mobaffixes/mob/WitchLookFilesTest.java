package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertTrue;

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

class WitchLookFilesTest {
    private static final String ASSETS = "/assets/slop_mob_affixes/";
    private static final List<String> LOOKS =
            List.of(
                    "witch_leather",
                    "witch_gold",
                    "witch_iron",
                    "witch_diamond",
                    "witch_netherite",
                    "witch_nether_star");

    // GeckoLib cuts out of the texture every pixel that the glow picture doesn't leave wholly
    // empty, and draws it as see-through as it is there. So anything in between makes a hole in
    // the model.
    @Test
    void eachGlowPixelIsEmptyOrSolid() throws IOException {
        for (String look : LOOKS) {
            String file = ASSETS + "textures/entity/look/witch/" + look + "_glowmask.png";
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

    // DeathTicks says when a dead mob is removed. The change to the animation takes two ticks.
    @Test
    void eachDeathIsOverBeforeTheBodyIsGone() throws IOException {
        for (String look : LOOKS) {
            String file = ASSETS + "animations/look/witch/" + look + ".animation.json";
            try (Reader reader =
                    new InputStreamReader(
                            getClass().getResourceAsStream(file), StandardCharsets.UTF_8)) {
                double seconds =
                        JsonParser.parseReader(reader)
                                .getAsJsonObject()
                                .getAsJsonObject("animations")
                                .getAsJsonObject("death")
                                .get("animation_length")
                                .getAsDouble();
                assertTrue(seconds <= DeathTicksTest.longest(look), file + " takes " + seconds);
            }
        }
    }
}
