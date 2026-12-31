package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SparksPlanTest {
    private static SparksPlan plan(String keys) throws FxMistake {
        FxFile file =
                FxFile.read(
                        "test:sparks",
                        JsonParser.parseString(
                                "{\"layers\":[{\"kind\":\"slop_core:sparks\"" + keys + "}]}"));
        return (SparksPlan) file.layers().getFirst().plan();
    }

    @Test
    void readsTheExample() throws Exception {
        Path example =
                Path.of(
                        System.getProperty("slop.core.folder"),
                        "src/main/resources/assets/slop_core/slop_core/effect/sparks.json");
        FxFile file =
                FxFile.read("slop_core:sparks", JsonParser.parseString(Files.readString(example)));
        SparksPlan sparks = (SparksPlan) file.layers().getFirst().plan();
        assertEquals(48, sparks.count());
        assertEquals(1, file.layers().getFirst().until());
        // Added light alone can't carry a warning.
        assertFalse(sparks.covers());
        assertEquals(0xfff7ed, sparks.color().colorAt(key -> 0));
        assertEquals(0xffbc80, sparks.ember().colorAt(key -> 0));
    }

    @Test
    void rejectsBadKeysAtTheKey() {
        for (String key :
                new String[] {
                    "count:0",
                    "count:4097",
                    "count:1.5",
                    "seed:65536",
                    "lifetime:0",
                    "drag:0",
                    "speed:5",
                    "length:-1",
                    "colour:\"#ffffff\""
                }) {
            String[] parts = key.split(":", 2);
            FxMistake mistake =
                    assertThrows(FxMistake.class, () -> plan(",\"" + parts[0] + "\":" + parts[1]));
            assertTrue(
                    mistake.getMessage().startsWith("layers[0]." + parts[0] + ":"),
                    mistake.getMessage());
        }
    }

    @Test
    void sameShowerForEveryViewer() throws FxMistake {
        String keys = ",\"count\":350,\"length\":10,\"emit\":2,\"lifetime\":27,\"speed\":0.64";
        SparksPlan plan = plan(keys + ",\"seed\":812");
        SparksPlan.Spark[] sparks = plan.launch();
        assertEquals(350, sparks.length);
        assertArrayEquals(sparks, plan(keys + ",\"seed\":812").launch());
        assertNotEquals(sparks[0], plan(keys + ",\"seed\":813").launch()[0]);
        for (SparksPlan.Spark spark : sparks) {
            assertTrue(spark.birth() >= 0 && spark.birth() <= 2);
            assertTrue(spark.along() >= 0 && spark.along() <= 10);
            assertTrue(spark.life() >= 27 * .6F && spark.life() <= 27 * 1.15F + .001F);
            // Sideways it leaves at 35 to 115 % of the speed.
            double sideways = Math.hypot(spark.vy(), spark.vz());
            assertTrue(sideways >= .64 * .35 - .0001 && sideways <= .64 * 1.15 + .0001);
        }
    }

    @Test
    void flightIsWorkedOutFromTheAgeAlone() throws FxMistake {
        SparksPlan plan = plan(",\"drag\":0.25,\"gravity\":0.02");
        assertEquals(0, plan.travel(0));
        assertEquals(0, plan.fall(0));
        // Drag stops a spark within speed / drag blocks; then it falls evenly.
        assertEquals(4, plan.travel(400), .0001F);
        assertEquals(.02F * (400 - 4) / .25F, plan.fall(400), .001F);
        float last = 0, fallen = 0;
        for (float t = .5F; t <= 40; t += .5F) {
            assertTrue(plan.travel(t) > last);
            assertTrue(plan.fall(t) > fallen);
            last = plan.travel(t);
            fallen = plan.fall(t);
        }
        // One tick of drag keeps e^-0.25 of the speed.
        assertEquals((1 - Math.exp(-.25)) / .25, plan.travel(1), .00001);
    }
}
