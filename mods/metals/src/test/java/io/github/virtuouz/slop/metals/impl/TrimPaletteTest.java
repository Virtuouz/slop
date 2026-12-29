package io.github.virtuouz.slop.metals.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TrimPaletteTest {
    @Test
    void trimsKeepTheirMetalColors() throws IOException {
        Color cobalt = middle("cobalt");
        Color wraithsteel = middle("wraithsteel");
        Color bloodiron = middle("bloodiron");
        Color wrathsteel = middle("wrathsteel");
        assertTrue(cobalt.getBlue() > cobalt.getGreen() && cobalt.getGreen() > cobalt.getRed());
        assertTrue(
                wraithsteel.getBlue() > wraithsteel.getGreen()
                        && wraithsteel.getGreen() > wraithsteel.getRed());
        assertTrue(wraithsteel.getRed() > cobalt.getRed());
        assertTrue(
                bloodiron.getRed() > bloodiron.getBlue()
                        && bloodiron.getRed() > bloodiron.getGreen());
        assertTrue(
                wrathsteel.getRed() > wrathsteel.getBlue()
                        && wrathsteel.getRed() > wrathsteel.getGreen());
        assertTrue(wrathsteel.getGreen() < bloodiron.getGreen());
    }

    private static Color middle(String metal) throws IOException {
        String path = "/assets/slop_metals/textures/trims/color_palettes/" + metal + ".png";
        try (var stream = TrimPaletteTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            var palette = ImageIO.read(stream);
            assertEquals(8, palette.getWidth());
            assertEquals(1, palette.getHeight());
            int previous = Integer.MAX_VALUE;
            for (int i = 0; i < 8; i++) {
                Color shade = new Color(palette.getRGB(i, 0), true);
                assertEquals(255, shade.getAlpha());
                int sum = shade.getRed() + shade.getGreen() + shade.getBlue();
                assertTrue(sum < previous, metal + " shade " + i);
                previous = sum;
            }
            return new Color(palette.getRGB(3, 0));
        }
    }
}
