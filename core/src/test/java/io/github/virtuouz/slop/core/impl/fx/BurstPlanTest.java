package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BurstPlanTest {
    private static BurstPlan plan(String keys) throws FxMistake {
        FxFile file =
                FxFile.read(
                        "test:burst",
                        JsonParser.parseString(
                                "{\"layers\":[{\"kind\":\"slop_core:burst\"," + keys + "}]}"));
        return (BurstPlan) file.layers().getFirst().plan();
    }

    @Test
    void readsAllLayersOfTheExample() throws Exception {
        Path example =
                Path.of(
                        System.getProperty("slop.core.folder"),
                        "src/main/resources/assets/slop_core/slop_core/effect/burst.json");
        FxFile file =
                FxFile.read("slop_core:burst", JsonParser.parseString(Files.readString(example)));
        BurstPlan chips = (BurstPlan) file.layers().getFirst().plan();
        BurstPlan splinters = (BurstPlan) file.layers().get(1).plan();
        BurstPlan dust = (BurstPlan) file.layers().getLast().plan();
        assertEquals("surface", chips.texture());
        assertEquals(0, dust.depth());
        assertEquals(.8F, dust.size().at(key -> 5));
        assertEquals(40, chips.pieces(0) + splinters.pieces(0) + dust.pieces(0));
        assertEquals(21, chips.pieces(1) + splinters.pieces(1) + dust.pieces(1));
        assertEquals(0, chips.pieces(2) + splinters.pieces(2) + dust.pieces(2));
    }

    @Test
    void rejectsBadThrowsAtTheKey() {
        for (String key :
                new String[] {
                    "count:49",
                    "count:1.5",
                    "cone:181",
                    "direction:[0,0,0]",
                    "direction:[0,1]",
                    "texture:\"stone\"",
                    "lifetime:0",
                    "speeed:1"
                }) {
            String[] parts = key.split(":");
            FxMistake mistake =
                    assertThrows(FxMistake.class, () -> plan("\"" + parts[0] + "\":" + parts[1]));
            assertTrue(mistake.getMessage().startsWith("layers[0]." + parts[0] + ":"));
        }
    }

    @Test
    void sameThrowAtAnyFrameRateAndForLateArrivals() throws FxMistake {
        BurstPlan burst = plan("\"count\":48,\"cone\":30,\"direction\":[2,0,0],\"speed\":1");
        Quaternionf turn = new Quaternionf().rotateY((float) Math.PI / 2);
        BurstPlan.Piece[] full = burst.launch(91, turn, 1);
        assertArrayEquals(full, burst.launch(91, turn, 1));
        BurstPlan.Piece[] weak = burst.launch(91, turn, .5F);
        for (int i = 0; i < full.length; i++) {
            Vector3f v = full[i].velocity();
            assertTrue(-v.z / v.length() >= Math.cos(Math.toRadians(30)) - .00001);
            assertEquals(v.length() / 2, weak[i].velocity().length(), .00001F);
            Vector3f point = full[i].position(6, .05F, new Vector3f());
            assertEquals(v.y * 6 - .9F, point.y, .00001F);
        }
    }
}
