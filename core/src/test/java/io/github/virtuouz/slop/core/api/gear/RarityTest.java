package io.github.virtuouz.slop.core.api.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class RarityTest {
    private static DataResult<Rarity> read(int effects, int gems, String more) {
        String json =
                "{'effects':%d,'gems':%d,'weight':1,'color':'#A8A8A8'%s}"
                        .formatted(effects, gems, more);
        return Rarity.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void theFileSaysWhichFormARarityHas() {
        for (int form = 1; form <= 5; form++) {
            Rarity rarity = read(0, 0, ",'form':" + form).getOrThrow();
            assertEquals(form, rarity.form());
            // As it goes to players.
            var sent = Rarity.CODEC.encodeStart(JsonOps.INSTANCE, rarity).getOrThrow();
            assertEquals(rarity, Rarity.CODEC.parse(JsonOps.INSTANCE, sent).getOrThrow());
        }
        assertTrue(read(0, 0, ",'form':0").isError() && read(0, 0, ",'form':6").isError());
    }

    @Test
    void aFileWithoutAFormGetsOneByItsEffectsAndGems() {
        // The numbers of our five, and one far beyond them.
        int[][] files = {{0, 0, 1}, {1, 0, 2}, {2, 0, 3}, {2, 1, 4}, {3, 2, 5}, {16, 16, 5}};
        for (int[] file : files) {
            assertEquals(file[2], read(file[0], file[1], "").getOrThrow().form());
        }
    }
}
