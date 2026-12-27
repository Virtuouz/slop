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

class CreeperLookFilesTest {
    private static final String ASSETS = "/assets/slop_mob_affixes/";
    private static final List<String> LOOKS =
            List.of(
                    "creeper_leather",
                    "creeper_gold",
                    "creeper_iron",
                    "creeper_diamond",
                    "creeper_netherite",
                    "creeper_nether_star");

    // GeckoLib cuts out of the texture every pixel that the glow picture doesn't leave wholly
    // empty, and draws it as see-through as it is there. So anything in between makes a hole in
    // the model.
    @Test
    void eachGlowPixelIsEmptyOrSolid() throws IOException {
        for (String look : LOOKS) {
            String file = ASSETS + "textures/entity/look/creeper/" + look + "_glowmask.png";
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

    // LivingEntityMixin changes removal for the two bosses. The blend takes two ticks.
    @Test
    void eachDeathIsOverBeforeTheBodyIsGone() throws IOException {
        for (String look : LOOKS) {
            String file = "animations/look/creeper/" + look + ".animation.json";
            double seconds =
                    json(file)
                            .getAsJsonObject("animations")
                            .getAsJsonObject("death")
                            .get("animation_length")
                            .getAsDouble();
            int ticks =
                    switch (look) {
                        case "creeper_netherite" -> 70;
                        case "creeper_nether_star" -> 82;
                        default -> 20;
                    };
            if (ticks > 20) {
                assertTrue(seconds >= 3, file + " ends too soon");
            }
            assertTrue(seconds * 20 + 2 <= ticks, file + " takes " + seconds);
        }
    }

    private JsonObject json(String file) throws IOException {
        try (Reader reader =
                new InputStreamReader(
                        getClass().getResourceAsStream(ASSETS + file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
