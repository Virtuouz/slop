package io.github.virtuouz.slop.combat.client.knight;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class KnightMotionTest {
    @Test
    void linksShareTheMainDrawing() {
        String[] links = {"Falling-Cut", "Backhand", "High-Thrust", "Step-Bash"};
        double[] starts = {0, 10, 20, 28.75};
        for (int i = 0; i < links.length; i++) {
            var poses = KnightMotion.clips.get(links[i]);
            for (int frame = 0; frame < poses.length; frame++) {
                var original = KnightMotion.clips.get("Main")[(int) (starts[i] * 4) + frame];
                assertArrayEquals(original.points(), poses[frame].points());
                assertArrayEquals(original.rotations(), poses[frame].rotations());
            }
        }
    }

    @Test
    void cadence() {
        for (boolean drive : new boolean[] {true, false}) {
            var stride = new Footwork();
            for (int i = 0; i <= 20; i++) {
                var root = new net.minecraft.world.phys.Vec3(i * (drive ? .19 : .04), 0, 0);
                stride.tick(Guard.KNIGHT, root, 0, false, at -> 0);
                bones(stride.draw(root, 0, 0, 1, false, i, null, 0));
            }
            assertTrue(stride.cycles * 2 <= 3.000001);
        }
    }

    @Test
    void drivenTravelDoesNotTriggerWalking() {
        var stride = new Footwork();
        for (int i = 0; i < 15; i++) {
            var root = new net.minecraft.world.phys.Vec3(0, 0, i * .17);
            stride.tick(Guard.KNIGHT, root, 0, true, at -> 0);
        }
        assertEquals(0, stride.cycles);
    }

    @Test
    void ramStepsOnlyAsTheRushTravels() {
        var drawn = KnightMotion.at("Ram", 15);
        for (int tick : new int[] {0, 3, 6, 12, 18, 24, 26}) {
            var expected = KnightMotion.at("Ram", tick);
            var pose = KnightPlayback.rush(drawn, expected.points()[18].z);
            bones(pose);
            for (int ankle : new int[] {9, 16})
                assertEquals(0, expected.points()[ankle].distanceTo(pose.points()[ankle]), .00001);
        }
    }

    static void bones(KnightMotion.Pose pose) {
        var a = pose.points();
        for (int arm : new int[] {4, 11}) {
            int i = 0;
            for (double length : new double[] {.24158824, .29296875, 0, .3515625, .2783203125}) {
                if (length > 0)
                    assertEquals(length, a[arm + i].distanceTo(a[arm + i + 1]), .000002);
                i++;
            }
        }
        for (int hip : new int[] {7, 14}) assertTrue(a[hip].distanceTo(a[hip + 2]) <= .624002);
        assertEquals(.215, a[13].distanceTo(a[17]), .000002);
    }

    @Test
    void rightCounterKeepsAuthoredForearmRoll() {
        for (var sample : KnightMotion.clips.get("Counter-Right")) {
            var drawn = sample.oriented();
            assertEquals(1, Math.abs(sample.rotations()[7].dot(drawn.rotations()[7])), .00001);
        }
    }

    @Test
    void fixedBonesAndSampling() throws IOException {
        assertEquals(35, KnightMotion.clips.size());
        var previous = KnightMotion.at("Raise", 0);
        Files.createDirectories(Path.of("build"));
        try (var out = Files.newBufferedWriter(Path.of("build/knight.tsv"))) {
            for (var entry : KnightMotion.clips.entrySet()) {
                var name = entry.getKey();
                for (int f = 0; f < entry.getValue().length; f++) {
                    var pose = KnightMotion.at(name, f / 4.);
                    bones(pose);
                    bones(previous.mix(pose, .43));
                    var same = pose.mix(pose, .5).points();
                    for (int j : new int[] {8, 9, 15, 16})
                        assertEquals(0, same[j].distanceTo(pose.points()[j]), .000002);
                    previous = pose;
                    out.write(f + "\t" + name + "\t" + (f / 4.));
                    for (var v : pose.landmarks()) {
                        var p = v.add(pose.points()[18]);
                        out.write("\t" + p.x + "\t" + p.y + "\t" + p.z);
                    }
                    out.newLine();
                }
            }
        }
    }

    @Test
    void shieldAbsorbsRealBlowsAndReturnsToHold() {
        var hold = KnightPlayback.stand(20, 20, 1);
        var light = KnightPlayback.stand(20, 3, .5f);
        var heavy = KnightPlayback.stand(20, 3, 1);
        bones(light);
        bones(heavy);
        assertTrue(heavy.points()[0].y < light.points()[0].y);
        assertTrue(light.points()[0].y < hold.points()[0].y);
        assertTrue(heavy.points()[17].z < hold.points()[17].z);
        assertSame(hold, KnightPlayback.stand(55, 16, 1));
    }
}
