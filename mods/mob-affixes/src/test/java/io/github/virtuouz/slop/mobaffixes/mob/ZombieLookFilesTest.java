package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

class ZombieLookFilesTest {
    private static final String ASSETS = "/assets/slop_mob_affixes/";
    private static final List<String> LOOKS =
            List.of("zombie_leather", "zombie_gold", "zombie_iron", "zombie_diamond");

    // GeckoLib cuts out of the texture every pixel that the glow picture doesn't leave wholly
    // empty, and draws it as see-through as it is there. So anything in between makes a hole in
    // the model.
    @Test
    void eachGlowPixelIsEmptyOrSolid() throws IOException {
        for (String look : LOOKS) {
            String file = ASSETS + "textures/entity/look/zombie/" + look + "_glowmask.png";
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
            double seconds = length(look, "death");
            assertTrue(seconds <= DeathTicksTest.longest(look), look + " takes " + seconds);
        }
    }

    // RISING_TICKS in ZombieAbilities is 44, so that the body is up when the mob stands.
    @Test
    void gettingUpTakesAsLongAsItsWarning() throws IOException {
        assertEquals(44 / 20.0, length("zombie_diamond", "rise"));
        assertEquals(
                44 / 20.0,
                json("looks/zombie/zombie_diamond.json")
                        .getAsJsonObject("strikes")
                        .get("rise")
                        .getAsDouble());
    }

    @Test
    void ordinaryHitsCatchTheForwardSwing() throws IOException {
        // At contact the striking arm has crossed to the inside and the torso leans in.
        contact("zombie_leather", 8, "arm_right");
        contact("zombie_gold", 10, "arm_right");
        contact("zombie_iron", 12, "arm_left");
        contact("zombie_diamond", 11, "arm_right");
        for (String look : List.of("zombie_netherite", "zombie_nether_star")) {
            assertTrue(!animations(look).has("attack"), look + " inherits Diamond's attack");
        }
    }

    private void contact(String look, int tick, String arm) throws IOException {
        JsonObject bones = animations(look).getAsJsonObject("attack").getAsJsonObject("bones");
        assertTrue(rotation(bones, "torso", tick, 0) > 0, look);
        double turn = Math.abs(rotation(bones, arm, tick, 1));
        assertTrue(turn > Math.abs(rotation(bones, arm, tick - 1, 1)), look);
        assertTrue(turn >= Math.abs(rotation(bones, arm, tick + 1, 1)), look);
    }

    private static double rotation(JsonObject bones, String bone, int tick, int axis) {
        return bones.getAsJsonObject(bone)
                .getAsJsonObject("rotation")
                .getAsJsonObject(Double.toString(tick / 20.0))
                .getAsJsonArray("vector")
                .get(axis)
                .getAsDouble();
    }

    private JsonObject animations(String look) throws IOException {
        return json("animations/look/zombie/" + look + ".animation.json")
                .getAsJsonObject("animations");
    }

    @Test
    void gravelordClipsFitTheirServerClocks() throws IOException {
        for (String look : List.of("zombie_netherite", "zombie_nether_star")) {
            JsonObject strikes = json("looks/zombie/" + look + ".json").getAsJsonObject("strikes");
            for (String cleave : List.of("cleave", "unburdened_cleave")) {
                assertEquals(22 / 20.0, strikes.get(cleave).getAsDouble());
                assertEquals(44 / 20.0, length(look, cleave));
                JsonObject bones =
                        animations(look).getAsJsonObject(cleave).getAsJsonObject("bones");
                assertTrue(rotation(bones, "torso", 22, 0) > 0, look + cleave);
                assertTrue(
                        rotation(bones, "arm_right", 22, 0) < rotation(bones, "arm_right", 21, 0),
                        look + cleave);
            }
            assertEquals(25 / 20.0, strikes.get("stone_falls").getAsDouble());
            assertEquals(38 / 20.0, length(look, "stone_falls"));
            assertEquals(68 / 20.0, length(look, "death"));
            assertTrue(length(look, "hurt") >= 1);
        }
    }

    private double length(String look, String animation) throws IOException {
        return animations(look).getAsJsonObject(animation).get("animation_length").getAsDouble();
    }

    private JsonObject json(String file) throws IOException {
        try (Reader reader =
                new InputStreamReader(
                        getClass().getResourceAsStream(ASSETS + file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
