package io.github.virtuouz.slop.bosses.lives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class LivesFilesTest {
    private static final ResourceLocation PLACEHOLDER = SlopBosses.id("placeholder");

    private static DataResult<List<Life>> read(ResourceLocation id, String json) {
        return LivesFiles.read(id, JsonParser.parseString(json.replace('\'', '"')));
    }

    private static void wrong(ResourceLocation id, String json, String why) {
        String message = read(id, json).error().orElseThrow().message();
        assertTrue(message.contains(why), message);
    }

    @Test
    void theTestBossHasThreeLives() throws IOException {
        try (Reader file =
                new InputStreamReader(
                        LivesFilesTest.class.getResourceAsStream(
                                "/data/slop_bosses/boss_lives/trial.json"),
                        StandardCharsets.UTF_8)) {
            JsonElement json = JsonParser.parseReader(file);
            // As the placeholder's own, so that its form is looked for.
            List<Life> lives = LivesFiles.read(PLACEHOLDER, json).getOrThrow();
            assertEquals(3, lives.size());
            assertEquals("grown", lives.get(1).form().orElseThrow());
        }
    }

    @Test
    void mistakesAreNamed() {
        wrong(PLACEHOLDER, "{'lives': []}", "no lives");
        wrong(PLACEHOLDER, "{'lives': [{'boss': 'slop_bosses:nobody'}]}", "there is no boss");
        String form = "'form': 'huge'";
        wrong(PLACEHOLDER, "{'lives': [{" + form + "}]}", "placeholder has no form huge");
        wrong(
                PLACEHOLDER,
                "{'lives': [{'boss': 'slop_bosses:aveline', " + form + "}]}",
                "aveline has no form huge");
    }
}
