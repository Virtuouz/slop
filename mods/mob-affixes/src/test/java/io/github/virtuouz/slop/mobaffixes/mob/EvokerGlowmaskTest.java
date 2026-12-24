package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class EvokerGlowmaskTest {
    // GeckoLib cuts out of the skin every pixel that the glow picture doesn't leave wholly empty,
    // and
    // draws it as see-through as it is there. So anything in between makes a hole in the model.
    @Test
    void eachPixelIsEmptyOrSolid() throws IOException {
        for (String tier : List.of("leather", "gold", "iron", "diamond")) {
            String file =
                    "/assets/slop_mob_affixes/textures/entity/look/evoker/evoker_"
                            + tier
                            + "_glowmask.png";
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
}
