package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PoleCarryTest {
    @Test
    void bothPalmsStayOnTheShaftAboveTheBelt() throws Exception {
        var folder =
                Path.of(System.getProperty("slop.combat.folder"), "src/client/resources/carry");
        for (String name : new String[] {"great_hammer", "scythe"}) {
            for (int side : new int[] {-1, 1}) {
                try (var in =
                        new DataInputStream(Files.newInputStream(folder.resolve(name + ".bin")))) {
                    for (int i = 0; i < 113; i++) {
                        var pose = Waiting.read(in, 0, side);
                        float spread = pose.main().fist().distance(pose.other().fist());
                        assertTrue(spread > 6 && spread < 8, name + " grip " + i);
                        assertTrue(pose.main().fist().y < pose.hips().y, name + " rear hand " + i);
                        assertTrue(
                                pose.other().fist().y < pose.hips().y, name + " front hand " + i);
                        assertTrue(pose.solveGuard(side, false, true).otherLeg().turn().isFinite());
                    }
                    assertEquals(-1, in.read());
                }
            }
        }
    }
}
