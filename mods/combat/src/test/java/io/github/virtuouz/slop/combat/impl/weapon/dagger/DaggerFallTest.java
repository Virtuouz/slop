package io.github.virtuouz.slop.combat.impl.weapon.dagger;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DaggerFallTest {
    @Test
    void toeStaysOnKneeSideThroughFallAndRise() throws IOException {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/client/resources/assets/slop_combat/falls.gz");
        try (var in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file)))) {
            for (int clip = 0; clip <= 5; clip++) {
                int count = in.readUnsignedShort();
                for (int i = 0; i < count; i++) {
                    in.skipNBytes(82);
                    var hip = point(in);
                    var pole = point(in).sub(hip);
                    var foot = point(in);
                    in.skipNBytes(20);
                    if (clip != 3 && clip != 5) continue;
                    var target = DaggerFall.sole(hip, foot);
                    assertEquals(foot.y, target.y);
                    if (hip.distance(foot) >= 9) assertEquals(foot, target);
                    var bend = Limb.reach(hip, target, 12, 6, false, pole, 0).bend();
                    var knee = bend.move(new Vector3f(0, 6, 0));
                    var ankle = bend.move(new Vector3f(0, 12, 0)).lerp(knee, 1.25f / 6);
                    var toe = bend.move(new Vector3f(0, 12, -2)).sub(ankle);
                    knee.fma(-knee.dot(ankle) / ankle.lengthSquared(), ankle);
                    assertTrue(knee.normalize().dot(toe.normalize()) > -.1f, "sample " + i);
                }
            }
        }
    }

    private static Vector3f point(DataInputStream in) throws IOException {
        return new Vector3f(in.readShort(), in.readShort(), in.readShort()).div(512);
    }
}
