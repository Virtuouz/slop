package io.github.virtuouz.slop.combat.impl.weapon.harpoon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.*;
import java.nio.file.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HarpoonTest {
    @Test
    void boltNeedsRoom() {
        assertEquals(1.36, Harpoon.shotPower(2.99, false));
        assertEquals(1.56, Harpoon.shotPower(3, false));
        assertEquals(1.26, Harpoon.shotPower(4.59, true));
        assertEquals(1.53, Harpoon.shotPower(4.6, true));
    }

    @Test
    void installed() throws Exception {
        var root =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/data/slop_combat/slop_combat");
        for (String name : new String[] {"main", "special", "hook"}) {
            var id = ResourceLocation.parse("slop_combat:harpoon/" + name);
            var graph =
                    Graph.CODEC
                            .parse(
                                    JsonOps.INSTANCE,
                                    JsonParser.parseString(
                                            Files.readString(
                                                    root.resolve(
                                                            "graph/harpoon/" + name + ".json"))))
                            .getOrThrow();
            assertNotNull(
                    Plan.of(
                                    id,
                                    graph,
                                    clip -> {
                                        try {
                                            return BladePath.CODEC
                                                    .parse(
                                                            JsonOps.INSTANCE,
                                                            JsonParser.parseString(
                                                                    Files.readString(
                                                                            root.resolve(
                                                                                    "path/"
                                                                                            + clip
                                                                                                    .getPath()
                                                                                            + ".json"))))
                                                    .getOrThrow();
                                        } catch (Exception e) {
                                            throw new AssertionError(e);
                                        }
                                    })
                            .getOrThrow());
        }
    }

    @Test
    void triggerTiming() {
        assertEquals(7, Harpoon.launch("main"));
        assertEquals(25, 14 + Harpoon.launch("blue"));
        assertEquals(32, 25 + Harpoon.launch("slam"));
        assertEquals(9, Harpoon.launch("hookboss"));
        for (String n : new String[] {"recall", "special", "sight"})
            assertEquals(Integer.MAX_VALUE, Harpoon.launch(n));
    }

    @Test
    void oneCrash() {
        for (int t = 1; t <= 5; t++)
            assertEquals(Harpoon.Drive.STOP, Harpoon.driveAt(t, 7, true, true, false));
        for (int t = 6; t <= 15; t++)
            assertEquals(Harpoon.Drive.WIND, Harpoon.driveAt(t, 7, true, true, false));
        assertEquals(Harpoon.Drive.STOP, Harpoon.driveAt(12, 1, true, true, true));
        assertEquals(Harpoon.Drive.BREAK, Harpoon.driveAt(16, 2, true, true, false));
    }

    @Test
    void blockedOrOverextended() {
        assertEquals(Harpoon.Drive.BREAK, Harpoon.driveAt(9, 4, false, true, false));
        assertEquals(Harpoon.Drive.BREAK, Harpoon.driveAt(1, 10.01, true, true, false));
    }

    @Test
    void massiveTargetsOnlyStrain() {
        for (int t = 6; t <= 60; t++)
            assertEquals(Harpoon.Drive.STRAIN, Harpoon.driveAt(t, 10, true, false, false));
        assertEquals(Harpoon.Drive.BREAK, Harpoon.driveAt(61, 10, true, false, false));
    }

    @Test
    void lineSpeed() {
        assertEquals(.6, Harpoon.speed(7, true, false));
        assertEquals(.3, Harpoon.speed(7, false, true));
        assertEquals(.2, Harpoon.speed(.4, true, false));
        assertEquals(.4, Harpoon.speed(.4, false, false));
    }
}
