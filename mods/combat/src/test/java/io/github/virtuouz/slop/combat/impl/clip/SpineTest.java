package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SpineTest {
    @Test
    void sectionsMeetTheChestWaistAndBelt() {
        Quaternionf chest = new Quaternionf().rotationYXZ(.6F, -.7F, .4F);
        Quaternionf waist = new Quaternionf().rotationYXZ(-.3F, -.5F, -.4F);
        Quaternionf hips = new Quaternionf().rotationY(-.5F);
        Bend curve = Bend.torso(hips, waist, chest);
        for (var direction :
                new Vector3f[] {
                    new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)
                }) {
            for (int i = 0; i < 3; i++) {
                Quaternionf expected = i == 0 ? chest : i == 1 ? waist : hips;
                Vector3f actual = chest.transform(curve.turn(new Vector3f(direction), 2 + 4 * i));
                assertEquals(
                        0, actual.distance(expected.transform(new Vector3f(direction))), .00001);
            }
        }
        assertEquals(new Vector3f(5, 2, 0), curve.move(new Vector3f(5, 2, 0)));
        Bend bank =
                Bend.torso(new Quaternionf(), new Quaternionf().rotationZ(1), new Quaternionf());
        assertTrue(bank.move(new Vector3f(0, 12, 0)).x < -3);
    }

    @Test
    void packedWaistMovesBothSocketsAndMirrorsWithTheDrawing() throws IOException {
        Path file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "art/test/slop_combat_test/cross.gltf");
        var plain = ClipCompiler.compile(Files.readAllBytes(file));
        Clip old = plain.clip().orElseThrow();
        assertNull(Drawing.joints(old, 3, false).waist().spine());

        // Give the middle of the trunk the right upper arm's motion.
        var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        var nodes = json.getAsJsonArray("nodes");
        var channels =
                json.getAsJsonArray("animations")
                        .get(0)
                        .getAsJsonObject()
                        .getAsJsonArray("channels");
        var extra = channels.get(4).deepCopy().getAsJsonObject();
        extra.getAsJsonObject("target").addProperty("node", nodes.size());
        nodes.add(JsonParser.parseString("{\"name\":\"waist\"}"));
        channels.add(extra);
        var compiled = ClipCompiler.compile(json.toString().getBytes(StandardCharsets.UTF_8));
        byte[] bytes = compiled.clip().orElseThrow().write();
        Clip clip = Clip.read(bytes);
        assertArrayEquals(bytes, clip.write());
        var right = Drawing.joints(clip, 3, false);
        var left = Drawing.joints(clip, 3, true);
        assertTrue(right.neck().distance(Drawing.joints(old, 3, false).neck()) > 1);
        assertEquals(right.neck().x, -left.neck().x, .0001);
        assertEquals(right.neck().z, left.neck().z, .0001);
        for (Graph.Side side : new Graph.Side[] {Graph.Side.MAIN, Graph.Side.OFF}) {
            var socket = compiled.path().tracks().get(side.track()).at(3).place();
            assertTrue(socket.distance(SupportBake.fist(clip, side, 3)) < .002);
            boolean main = side == Graph.Side.MAIN;
            var fist = Skeleton.fist(main ? left.main() : left.other(), main ? 1 : -1);
            assertEquals(0, fist.distance(Drawing.place(socket, true)), .04);
        }
        var pose = Drawing.body(clip, compiled.path(), 3, false);
        var base = Drawing.body(old, plain.path(), 3, false);
        assertEquals(.5F, base.mix(pose, .5F).spineWeight());
        assertEquals(0, pose.mended(base, pose, 1).spineWeight());
        var solved = pose.solve(1, false, true);
        var down = solved.waist().move(new Vector3f(0, 12, 0));
        assertEquals(
                0, solved.chest().transform(down).add(solved.neck()).distance(solved.hips()), .001);
    }
}
