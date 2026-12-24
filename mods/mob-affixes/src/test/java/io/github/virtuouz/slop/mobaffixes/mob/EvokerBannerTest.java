package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class EvokerBannerTest {
    // A raid captain's banner is drawn at this bone, so a look without it would hide the captain.
    @Test
    void everyLookHasAPlaceForTheBannerOnItsBack() throws IOException {
        for (String tier : List.of("leather", "gold", "iron", "diamond")) {
            String file = "/assets/slop_mob_affixes/geo/look/evoker/evoker_" + tier + ".geo.json";
            try (InputStream in = getClass().getResourceAsStream(file);
                    Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject geometry =
                        JsonParser.parseReader(reader)
                                .getAsJsonObject()
                                .getAsJsonArray("minecraft:geometry")
                                .get(0)
                                .getAsJsonObject();
                boolean found = false;
                for (JsonElement element : geometry.getAsJsonArray("bones")) {
                    JsonObject bone = element.getAsJsonObject();
                    found |=
                            bone.get("name").getAsString().equals("banner")
                                    && bone.get("parent").getAsString().equals("torso");
                }
                assertTrue(found, file);
            }
        }
    }
}
