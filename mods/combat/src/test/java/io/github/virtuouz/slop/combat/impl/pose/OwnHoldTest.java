package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.ClipCompiler;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class OwnHoldTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));

    private record Sample(double[] hand_r, double[] hand_l, double[] elbow_r, double[] elbow_l) {}

    private record Eyes(Sample[] main, Sample[] single) {}

    private static Track.Pose joint(double[] v) {
        return new Track.Pose(
                new Vector3d(v[0], v[1], v[2]),
                new Quaterniond(v[3], v[4], v[5], v[6]).normalize());
    }

    @Test
    void hammerHandsKeepBothSkinLayersAcrossTheMirror() throws IOException {
        var samples =
                new Gson()
                        .fromJson(
                                Files.readString(MOD.resolve("art/trial/hammer/main/poses.json")),
                                Eyes.class);
        for (var take : new Sample[][] {samples.main, samples.single}) {
            for (var frame : take) {
                for (boolean front : new boolean[] {true, false}) {
                    var grip = joint(front ? frame.hand_r : frame.hand_l);
                    var elbow = joint(front ? frame.elbow_r : frame.elbow_l);
                    for (boolean mirror : new boolean[] {false, true}) {
                        var fist = Drawing.seen(grip.place(), mirror);
                        var root = Drawing.seen(elbow.place(), mirror);
                        var hold = OwnHold.of(fist, root, Drawing.seen(grip, mirror));
                        for (boolean slim : new boolean[] {true, false}) {
                            var arm =
                                    OwnArm.grip(
                                            hold,
                                            root,
                                            Drawing.seen(elbow, mirror),
                                            front == mirror ? -1 : 1,
                                            slim);
                            assertTrue(arm.fist().distance(fist) < .0001);
                            assertTrue(arm.quads().stream().filter(OwnArm.Quad::skin).count() == 9);
                            assertTrue(arm.quads().size() == 18);
                            for (var face : arm.quads()) {
                                assertTrue(face.normal().isFinite());
                                for (var v : face.corners()) assertTrue(v.isFinite());
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void wristCanFollowAWeaponInLineWithTheForearm() {
        try {
            OwnHold.wristLimit(() -> 90);
            var blade = new org.joml.Quaternionf().rotationY((float) Math.PI);
            var hand = OwnHold.of(new Vector3f(0, 0, -1), new Vector3f(), blade);
            assertTrue(hand.forearm().dot(hand.blade()) > .999F);
            var back = OwnHold.of(new Vector3f(0, 0, 1), new Vector3f(), blade);
            assertTrue(back.forearm().isFinite());
        } finally {
            OwnHold.wristLimit(() -> 28);
        }
    }

    private static Clip study(String name) throws IOException {
        Path file = MOD.resolve("src/test/resources/eye/" + name + ".gltf");
        byte[] packed = ClipCompiler.compile(Files.readAllBytes(file)).clip().orElseThrow().write();
        Path out = MOD.resolve("build/eye/" + name + ".clip");
        Files.createDirectories(out.getParent());
        Files.write(out, packed);
        return Clip.read(packed);
    }

    @Test
    void missingOrShortEyesLeaveTheOldDrawingAlone() throws IOException {
        Clip clip = study("middle");
        assertFalse(OwnHold.covers(null, 21));
        assertFalse(OwnHold.covers(new Clip(clip.body(), Map.of()), 21));
        assertFalse(OwnHold.covers(clip, 22));
        assertTrue(OwnHold.covers(clip, 21));
    }

    @Test
    void middleAndBraceKeepAimClearInEitherHand() throws IOException {
        Clip wrath = study("wrath");
        Clip cut = study("middle");
        // The stock graph jumps to the rest span at 40 before the second tap.
        for (int h = 0; h < 2; h++) {
            OwnHold catchPose = Drawing.own(wrath, 41, false)[h];
            OwnHold entry = Drawing.own(cut, 8, false)[h];
            assertTrue(catchPose.fist().distance(entry.fist()) < .002);
            assertTrue(catchPose.forearm().distance(entry.forearm()) < .005);
            assertTrue(catchPose.blade().distance(entry.blade()) < .005);
        }
        Clip brace = study("shield");
        for (int i = 0; i <= 520; i++) {
            double tick = 8 + i / 40.0;
            for (int side : new int[] {1, -1}) {
                OwnHold[] plain = Drawing.own(cut, tick, side < 0);
                OwnHold[] guard = Drawing.own(brace, tick, side < 0);
                for (int h = 0; h < 2; h++) {
                    if (i <= 160) {
                        assertTrue(plain[h].fist().distance(guard[h].fist()) < .002);
                        assertTrue(plain[h].blade().distance(guard[h].blade()) < .005);
                    }
                    check(plain[h], h == 0 ? side : -side, h == 0, "cut " + tick);
                    check(guard[h], h == 0 ? side : -side, h == 0, "brace " + tick);
                }
            }
        }
    }

    private static void check(OwnHold hold, int side, boolean sword, String at) {
        Vector3f arm = hold.forearm();
        assertTrue(hold.clear(), at);
        assertTrue(Math.abs(arm.dot(hold.blade())) <= Math.sin(Math.toRadians(28)), at);
        assertTrue(arm.y > 0 && arm.z < 0 && side * (hold.fist().x - .5 * arm.x) >= 0, at);
        for (boolean slim : new boolean[] {true, false}) {
            for (var quad : hold.arm(side, slim).quads()) {
                assertTrue(clear(quad.corners()), "arm " + at);
            }
        }
        // V6 envelopes in grip space. The shield plate spans 12 by 22 own-view pixels.
        if (sword) {
            box(hold, .035F, -.057F, .057F, -.25F, .72F, at);
            box(hold, .035F, -.166F, .166F, .125F, .161F, at);
        } else {
            box(hold, .30F, -.20F, -.15F, -.55F, .55F, at);
        }
    }

    private static void box(
            OwnHold hold, float x, float y0, float y1, float z0, float z1, String at) {
        Vector3f[] corners = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            Vector3f corner =
                    new Vector3f(
                            (i & 1) == 0 ? -x : x, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
            corners[i] = hold.weapon().transform(corner).add(hold.fist());
        }
        assertTrue(clear(corners), "item " + at);
    }

    // One plane through the eye must separate every corner from the whole 12 px aim
    // circle at 480 x 270 and 70 degrees. Also works for sleeves extending behind the eye.
    private static boolean clear(Vector3f[] corners) {
        double slope = 12 * Math.tan(Math.toRadians(35)) / 135;
        for (int angle = 0; angle < 360; angle += 5) {
            double x = Math.cos(Math.toRadians(angle));
            double y = Math.sin(Math.toRadians(angle));
            boolean clear = true;
            for (Vector3f v : corners) {
                if (v.x * x + v.y * y <= -v.z * slope) {
                    clear = false;
                    break;
                }
            }
            if (clear) return true;
        }
        return false;
    }

    @Test
    void gripLeavesTheShaftOffsetAlongTheTurningBlade() {
        for (int side : new int[] {-1, 1}) {
            var pose =
                    AnimationSet.read(
                                    com.google.gson.JsonParser.parseString(
                                                    """
                                                    {"light":[[{"at":1}]],"ready":{"hold":[0.2,-0.15,1]}}
                                                    """)
                                            .getAsJsonObject())
                            .ready();
            var held = OwnView.of(pose, side, 1.2F, Holding.BOTH, false).main();
            var fist = held.arm().fist();
            var turn = new org.joml.Quaternionf().rotationTo(new Vector3f(0, 0, 1), held.blade());
            var base = new OwnHold(fist, held.arm().forearm(), turn);
            assertTrue(fist.distance(held.grip()) > .05);
            assertTrue(held.gripDuring(base, 0).distance(held.grip()) < 1e-5);
            var target =
                    new OwnHold(
                            new Vector3f(.2F, -.4F, -.8F),
                            held.arm().forearm(),
                            new org.joml.Quaternionf(turn).rotateY(.6F));
            for (int i = 0; i <= 20; i++) {
                float t = i / 20F;
                var poseAt = base.mix(target, t);
                var offset = held.gripDuring(poseAt, t).sub(poseAt.fist());
                assertTrue(Math.abs(offset.length() - (1 - t) * held.grip().distance(fist)) < 1e-5);
                assertTrue(offset.cross(poseAt.blade()).length() < 1e-5);
            }
        }
    }
}
