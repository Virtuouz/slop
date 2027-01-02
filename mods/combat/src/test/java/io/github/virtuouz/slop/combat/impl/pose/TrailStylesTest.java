package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.gear.GearMod.Identity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TrailStylesTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.parse("slop_combat:" + path);
    }

    private static Identity item(String rarity) {
        return new Identity(Optional.of(id(rarity)), Optional.empty(), false);
    }

    @Test
    void defaultsAndStepsWorkWithoutAnyGearMod() throws IOException {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        var order = List.of("common", "uncommon", "rare", "epic", "legendary");
        for (String grade : order) {
            try (var in =
                    getClass()
                            .getResourceAsStream(
                                    "/assets/slop_combat/slop_combat/trail/style/"
                                            + grade
                                            + ".json")) {
                assertNotNull(in);
                files.put(
                        id("style/" + grade),
                        JsonParser.parseString(
                                new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            }
            files.put(
                    id("rarity/" + grade),
                    JsonParser.parseString("{\"style\":\"slop_combat:" + grade + "\"}"));
        }
        var styles = new TrailStyles(files, message -> fail(message));
        var last = styles.player(Identity.PLAIN);
        assertEquals(last, styles.player(item("missing")));
        assertEquals(last, styles.player(item("common")));
        assertTrue(last.ticks() <= 2);
        assertTrue(last.width() < .1);
        for (String grade : order.subList(1, order.size())) {
            var style = styles.player(item(grade));
            assertTrue(style.width() > last.width());
            assertTrue(style.profile().compareTo(last.profile()) > 0);
            assertTrue(style.ticks() > last.ticks());
            assertTrue(style.sweepTicks() > last.sweepTicks());
            assertTrue(style.sweepTicks() <= 5);
            assertTrue(style.opacity() > last.opacity());
            assertNotEquals(style.texture("bone"), style.texture("arcane"));
            assertNotEquals(style.texture("bone"), style.texture("metal"));
            last = style;
        }
        assertEquals(4, last.ticks());
        assertTrue(last.width() <= .72);
        assertTrue(last.opacity() <= .7);
        assertEquals(
                styles.player(item("rare")),
                styles.player(new Identity(item("legendary").rarity(), Optional.empty(), true)));
    }

    @Test
    void onlyNamedWeaponsAndBossesGetThePainting() {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        var link = JsonParser.parseString("{\"style\":\"slop_combat:painting\"}");
        files.put(id("rarity/grand"), link);
        files.put(id("named/grand"), link);
        files.put(
                id("style/painting"),
                JsonParser.parseString(
                        """
                        {"width":1.3,"ticks":4,"opacity":1,"texture":"example:art.png"}
                        """));
        files.put(id("style/broken"), JsonParser.parseString("{\"width\":-1}"));
        List<String> errors = new ArrayList<>();
        var styles = new TrailStyles(files, errors::add);
        assertEquals(2, errors.size());
        assertEquals(styles.player(Identity.PLAIN), styles.player(item("grand")));
        var named = styles.player(new Identity(Optional.empty(), Optional.of(id("grand")), false));
        assertEquals(styles.boss(id("painting")), named);
        assertEquals(ResourceLocation.parse("example:art.png"), named.texture("bone"));
    }
}
