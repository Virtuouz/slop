package io.github.virtuouz.slop.occupations.client.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The bodies and loads that come with the mod, in every combination of armor. */
class BoxModelTest {
    private static final List<String> BODIES = List.of("long_coat", "sewn_face", "piglin");
    private static final List<String> ITEMS =
            List.of("door", "quiver", "lamp", "wings", "yoke", "apron", "standard");
    private static final int CASES = 64;
    // As in BoxModel.
    private static final int FACE = 24;
    private static final int RIDES = 9;

    private static JsonObject json(String file) {
        String path = "/assets/slop_occupations/" + file;
        try (InputStream in = BoxModelTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }

    private static BoxModel model(String kind, String name) {
        return BoxModel.read(json("occupied/" + kind + "/" + name + ".json"));
    }

    private static boolean possible(int worn) {
        return (worn & Fit.CLOSED) == 0 || (worn & Fit.HELMET) != 0;
    }

    private static Fit fit(int worn) {
        boolean closed = (worn & Fit.CLOSED) != 0;
        boolean chest = (worn & Fit.CHESTPLATE) != 0;
        return new Fit(worn, closed ? -7.8F : 0, chest ? 4 : Fit.SKIN, chest ? -5 : -Fit.SKIN);
    }

    /** The frontmost corner of a limb, in pixels. */
    private static float front(float[][] faces, Limb limb) {
        float front = Float.MAX_VALUE;
        for (int ride = 0; ride < RIDES; ride++) {
            float[] data = faces[limb.ordinal() * RIDES + ride];
            for (int face = 0; face < data.length; face += FACE) {
                for (int corner = 0; corner < 4; corner++) {
                    front = Math.min(front, data[face + corner * 5 + 2] * 16);
                }
            }
        }
        return front;
    }

    private static int count(float[][] faces, Limb limb) {
        int count = 0;
        for (int ride = 0; ride < RIDES; ride++) {
            count += faces[limb.ordinal() * RIDES + ride].length / FACE;
        }
        return count;
    }

    @Test
    void everyBodyIsWholeWhateverItWears() {
        for (String name : BODIES) {
            BoxModel model = model("body", name);
            for (int worn = 0; worn < CASES; worn++) {
                if (!possible(worn)) {
                    continue;
                }
                float[][] faces = model.faces(fit(worn));
                for (Limb limb : Limb.ALL.subList(0, Limb.RIGHT_TAIL.ordinal())) {
                    assertTrue(count(faces, limb) >= 5, name + " lacks " + limb + ": " + worn);
                }
            }
        }
    }

    @Test
    void aNoseOrSnoutReachesThroughAClosedHelmet() {
        for (String name : BODIES) {
            BoxModel model = model("body", name);
            float front = front(model.faces(fit(Fit.HELMET | Fit.CLOSED)), Limb.HEAD);
            assertTrue(front < -7.8F, name + " ends at " + front);
        }
    }

    @Test
    void whatIsCarriedLiesOnTheArmor() {
        for (String name : ITEMS) {
            BoxModel model = model("item", name);
            for (int worn = 0; worn < CASES; worn++) {
                if (possible(worn)) {
                    float[][] faces = model.faces(fit(worn));
                    assertTrue(front(faces, Limb.BODY) < fit(worn).front(), name + ": " + worn);
                    assertTrue(count(faces, Limb.GEAR) > 0, name + ": " + worn);
                }
            }
        }
    }

    @Test
    void theStandardTakesTheEars() {
        int ears = 1 << Limb.RIGHT_EAR.ordinal() | 1 << Limb.LEFT_EAR.ordinal();
        assertEquals(ears, model("item", "standard").hides());
        assertEquals(0, model("item", "door").hides());
    }

    @Test
    void looksNameModelsThatAreThere() {
        JsonObject looks = json("occupied/looks.json");
        looks.getAsJsonObject("bodies")
                .asMap()
                .values()
                .forEach(body ->
                        body.getAsJsonObject()
                                .asMap()
                                .values()
                                .forEach(id -> model("body", id.getAsString().split(":")[1])));
        looks.getAsJsonObject("items")
                .asMap()
                .values()
                .forEach(id -> model("item", id.getAsString().split(":")[1]));
    }

    @Test
    void aRayFindsTheNearestFace() {
        Rays rays = new Rays();
        for (float z : new float[] {2, 1, 3}) {
            rays.addVertex(0, 0, z).addVertex(1, 0, z).addVertex(1, 1, z).addVertex(0, 1, z);
        }
        // Seen from its edge it covers nothing.
        rays.addVertex(.5F, 0, 0).addVertex(.5F, 0, 1).addVertex(.5F, 1, 1).addVertex(.5F, 1, 0);
        assertEquals(1, rays.meet(0.5F, 0.5F, false));
        assertEquals(3, rays.meet(0.5F, 0.5F, true));
        assertTrue(Float.isNaN(rays.meet(1.5F, 0.5F, false)));
    }

    @Test
    void aDepthIsRoundedAwayFromTheBody() {
        assertEquals(new Fit(1, -5.25F, 2.5F, -2.5F), new Fit(1, -5.05F, 2.3F, -2.3F).rounded());
    }
}
