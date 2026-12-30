package io.github.virtuouz.slop.weapons.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class SizesTest {
    @Test
    void smallSwordCountsTheCornerFromTheActualGrip() {
        var picture = new Picture(32, new int[1024], new int[1024], new boolean[1024]);
        var look = new WeaponLook.Result(picture, picture, 6.36, 25.64);
        assertTrue(Sizes.measure(look).isEmpty());
        picture.colors()[3 * 32 + 28] = -1;
        picture.colors()[9 * 32 + 29] = -1;
        var shape = Sizes.measure(look).orElseThrow();
        assertEquals(6.36 / 32 - .5, shape.gripX(), 1e-7);
        assertEquals(.5 - 25.64 / 32, shape.gripY(), 1e-7);
        assertEquals((29 - 6.36 + 25.64 - 3) / (32 * Math.sqrt(2)), shape.length(), 1e-7);
        var longer = new WeaponLook.Result(picture, picture, 5.66, 26.34);
        assertTrue(Sizes.measure(longer).orElseThrow().length() > shape.length());
    }

    private static BufferedImage metal(String file) throws IOException {
        try (var input =
                SizesTest.class.getResourceAsStream(
                        "/assets/slop_weapons/weapon_looks/sword/metal/" + file + ".png")) {
            return ImageIO.read(input);
        }
    }

    @Test
    void shortestStraightSwordContainsStrikeAndTolerance() throws IOException {
        var blade = metal("straight_blade");
        var depths = metal("straight_blade_depth");
        var picture =
                new Picture(
                        32,
                        blade.getRGB(0, 0, 32, 32, null, 0, 32),
                        new int[1024],
                        new boolean[1024]);
        var shape =
                Sizes.measure(new WeaponLook.Result(picture, picture, 6.36, 25.64)).orElseThrow();
        double pixel = .84 / (32 * shape.length());
        // Grip-space blade axis and its perpendicular on the painted diagonal.
        double tolerance = .01 + 1.0 / 64;
        for (int i = 0; i <= 1000; i++) {
            double z = (.3 + .515 * i / 1000) * .84 / .9;
            for (int j = 0; j < 64; j++) {
                double angle = j * Math.PI / 32;
                double along = z + tolerance * Math.sin(angle);
                double across = tolerance * Math.cos(angle);
                int x = (int) (6.36 + (along + across) / (Math.sqrt(2) * pixel));
                int y = (int) (25.64 - (along - across) / (Math.sqrt(2) * pixel));
                assertTrue(blade.getRGB(x, y) >>> 24 >= 128);
                int depth = (depths.getRGB(x, y) & 255) / 32;
                assertTrue(depth * pixel / 2 >= tolerance);
            }
        }
    }
}
