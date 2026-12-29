package io.github.virtuouz.slop.core.api.unique;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import org.junit.jupiter.api.Test;

class UniqueTest {
    @Test
    void aVillageIsAllowedButCertaintyIsNot() {
        String source =
                "{\"kind\":\"chest\",\"id\":\"minecraft:chests/village/village_plains_house\"";
        var village =
                Unique.Source.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(source + "}"))
                        .getOrThrow();
        assertEquals(0.03, village.chance());
        for (String extra :
                List.of("\"chance\":1", "\"chance\":0", "\"chance\":-0.2", "\"chanc\":0.3")) {
            assertTrue(
                    Unique.Source.CODEC
                            .parse(
                                    JsonOps.INSTANCE,
                                    JsonParser.parseString(source + "," + extra + "}"))
                            .error()
                            .isPresent(),
                    extra);
        }
    }
}
