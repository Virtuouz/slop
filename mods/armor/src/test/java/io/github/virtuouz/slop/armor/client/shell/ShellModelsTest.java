package io.github.virtuouz.slop.armor.client.shell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Layer;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;

/** What cuts and materials look like: each pair has a model of its own in five forms. */
class ShellModelsTest {
    private static final List<String> CUTS = List.of("wrap", "mail", "plate");
    private static final List<String> MATERIALS = List.of("metal", "bone", "arcane");
    private static final int FORMS = 5;
    private static final int PIECES = 4;

    private static JsonObject read(String file) {
        try (InputStream in = ShellModelsTest.class.getResourceAsStream(file)) {
            assertNotNull(in, file);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(file, e);
        }
    }

    private static void all(BiConsumer<String, Integer> test) {
        for (String cut : CUTS) {
            for (String material : MATERIALS) {
                for (int form = 1; form <= FORMS; form++) {
                    test.accept(cut + "_" + material, form);
                }
            }
        }
    }

    private static JsonObject model(String look, int form) {
        return read("/assets/slop_armor/shell_models/" + look + "_" + form + ".json");
    }

    @Test
    void everyCutNamesItsOwnLookForEveryMaterial() {
        for (String cut : CUTS) {
            JsonObject file = read("/data/slop_armor/slop_armor/cut/" + cut + ".json");
            JsonObject looks = file.getAsJsonObject("looks");
            for (String material : MATERIALS) {
                String id = "slop_core:" + material;
                String look = (looks.has(id) ? looks.get(id) : file.get("look")).getAsString();
                assertEquals("slop_armor:" + cut + "_" + material, look);
            }
        }
    }

    @Test
    void everyPieceIsThereFromNearAndFarAndTakesTrimsAndTwoGems() {
        all((look, form) -> {
            ShellModel model = ShellModel.read(model(look, form));
            for (int piece = 0; piece < PIECES; piece++) {
                String where = look + " " + form + ", piece " + piece;
                assertTrue(model.has(Layer.NEAR, piece), where);
                assertTrue(model.has(Layer.FAR, piece), where + ": from far");
                assertTrue(model.has(Layer.TRIM, piece), where + ": trim");
                for (int place = 0; place < 2; place++) {
                    float[] gem = model.gem(piece, place);
                    assertNotNull(gem, where + ": gem " + place);
                    // In front of the skin, and not in the air.
                    assertTrue(gem[2] < -2 && gem[2] > -8, where + ": gem at " + gem[2]);
                    // On the brow. The head counts from the neck.
                    assertTrue(piece > 0 || gem[1] < -6, where + ": gem at height " + gem[1]);
                }
            }
        });
    }

    @Test
    void everyFormDiffersFromTheOneBefore() {
        all((look, form) -> {
            if (form > 1) {
                assertNotEquals(
                        model(look, form - 1).get("boxes"),
                        model(look, form).get("boxes"),
                        look + " " + form);
            }
        });
    }

    @Test
    void onlyTheBestArcaneArmorPulses() {
        all((look, form) ->
                assertEquals(
                        look.endsWith("arcane") && form == FORMS,
                        ShellModel.read(model(look, form)).pulses(),
                        look + " " + form));
    }
}
