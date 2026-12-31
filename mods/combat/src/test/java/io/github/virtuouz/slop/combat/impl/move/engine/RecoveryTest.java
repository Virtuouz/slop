package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class RecoveryTest {
    private static final String DOWN =
            """
            {"at":0,"state":"prone"}
            """;

    private static com.mojang.serialization.DataResult<Profile.Node> read(String keys)
            throws IOException {
        var path =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat/profile/exits.json");
        var node =
                JsonParser.parseString(Files.readString(path))
                        .getAsJsonObject()
                        .getAsJsonObject("rules")
                        .getAsJsonObject("nodes")
                        .getAsJsonObject("wrath");
        if (!keys.isEmpty()) node.add("body", JsonParser.parseString("[" + keys + "]"));
        return Profile.Node.CODEC.parse(JsonOps.INSTANCE, node);
    }

    @Test
    void aLateEntryReadsThePostureAtTheCatch() throws IOException {
        var rise =
                read(DOWN
                                + """
                                ,{"at":1.5,"state":"kneeling"},{"at":4,"state":"standing"}
                                """)
                        .getOrThrow();
        assertEquals(Posture.PRONE, rise.posture(1.49));
        assertEquals(Posture.KNEELING, rise.posture(1.5));
        assertEquals(Posture.STANDING, rise.posture(4));
        assertTrue(read("").getOrThrow().body().isEmpty());
        assertTrue(read(DOWN + "," + DOWN).error().isPresent());
        assertTrue(read(DOWN.replace(":0", ":1")).error().isPresent());
        assertTrue(read(DOWN.replace("prone", "unknown")).error().isPresent());
    }

    @Test
    void lowTargetsKeepTheirFeetAndTakeLowHits() {
        var box = new AABB(0, 17, 0, 1, 19, 1);
        assertSame(box, Recovery.lower(box, Posture.STANDING));
        assertSame(box, Recovery.lower(box, Posture.AIRBORNE));
        assertEquals(18.3, Recovery.lower(box, Posture.KNEELING).maxY, 1e-6);
        var low = Recovery.lower(box, Posture.PRONE);
        assertEquals(17, low.minY);
        assertEquals(17.7, low.maxY, 1e-6);
        assertTrue(low.contains(.5, 17.2, .5));
    }
}
