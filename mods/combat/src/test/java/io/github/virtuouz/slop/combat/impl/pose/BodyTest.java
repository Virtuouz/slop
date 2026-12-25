package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Drawn animations: their files, their blending, and limbs that reach and feet that stand. */
class BodyTest {
    private static final AnimationSet SET =
            read(
                    """
                    {"ready": {"hand": [7, 12, 3], "blade": [0, -20]},
                     "fight": {"hand": [6, 16, 4], "blade": [-10, 50], "hips": [0, -2, 0]},
                     "light": [
                       [{"at": 0, "hand": [11, 21, -2], "blade": [100, 50]},
                        {"at": 1, "hand": [3, 17, 11], "blade": [0, 0], "hips": [0, -3, 2]},
                        {"at": 1.3, "blade": [-110, -30]},
                        {"at": 2, "hand": [-3, 15, 7], "blade": [-120, -20]}],
                       [{"at": 0, "hand": [-3, 14, 6], "blade": [-130, -30]},
                        {"at": 1, "hand": [6, 18, 12], "blade": [0, 5]},
                        {"at": 2, "hand": [11, 22, 1], "blade": [105, 55]}]],
                     "heavy": [{"at": -1, "hand": [7, 17, 3]}, {"at": 0, "hand": [10, 20, -4]},
                               {"at": 1, "hand": [4, 16, 13]}],
                     "block": {"hand": [2, 19, 8], "blade": [-78, 26]}}
                    """);

    private static AnimationSet read(String json) {
        return AnimationSet.read(JsonParser.parseString(json).getAsJsonObject());
    }

    private static double[] numbers(double[] pose, Channel channel) {
        double[] numbers = new double[channel.size()];
        System.arraycopy(pose, channel.at(), numbers, 0, numbers.length);
        return numbers;
    }

    @Test
    void aKeyIsReachedExactlyAtItsTime() {
        Track first = SET.light(Hands.MAIN, 0);
        assertArrayEquals(new double[] {3, 17, 11}, numbers(first.at(1), Channel.HAND));
        assertArrayEquals(new double[] {-110, -30}, numbers(first.at(1.3), Channel.BLADE));
        // The hand has no key there and is on its way.
        double hand = numbers(first.at(1.3), Channel.HAND)[0];
        assertTrue(hand < 3 && hand > -3, "hand " + hand);
        // What no key mentions stays as in a fight, and the combo starts over after its end.
        assertArrayEquals(
                numbers(SET.fight(), Channel.REAR_FOOT), numbers(first.at(1), Channel.REAR_FOOT));
        assertSame(first, SET.light(Hands.MAIN, 2));
    }

    @Test
    void aMovementNeverGoesPastItsKeys() {
        double most = -200;
        double last = 200;
        for (double t = -1; t <= 2; t += 0.01) {
            double at = numbers(SET.light(Hands.MAIN, 0).at(t), Channel.BLADE)[0];
            assertTrue(at <= last + 1.0E-9, "turned back at " + t);
            most = Math.max(most, at);
            last = at;
        }
        assertEquals(100, most, 1.0E-9);
        assertEquals(-120, last, 0.01);
    }

    @Test
    void aBrokenFileSaysWhatIsWrong() {
        assertSays("{}", "\"light\" must be a list of attacks");
        assertSays("{\"light\": [[]]}", "light attack 1 must be a list of keys");
        assertSays("{\"light\": [[{\"hand\": [0, 0, 0]}]]}", "light attack 1, key 1 needs an");
        assertSays("{\"light\": [[{\"at\": 3}]]}", "from -1 to 2");
        assertSays("{\"light\": [[{\"at\": 1}, {\"at\": 1}]]}", "key 2 must come after");
        assertSays("{\"light\": [[{\"at\": 1, \"hand\": [0, 1]}]]}", "\"hand\" needs 3 numbers");
        assertSays("{\"light\": [[{\"at\": 1, \"elbow\": 1}]]}", "there is no \"elbow\"");
        assertSays("{\"light\": [[{\"at\": 1, \"hand\": [0, 900, 1]}]]}", "900.0 is more than");
        assertSays("{\"lite\": []}", "there is no \"lite\"");
        assertSays("{\"light\": [[{\"at\": 1}]], \"weight\": 2}", "\"weight\" must be from 0 to 1");
        assertSays("{\"light\": [[{\"at\": 1}]], \"pair\": {}}", "pair: \"light\" must be a list");
        assertSays(
                "{\"light\": [[{\"at\": 1}]],"
                        + " \"pair\": {\"light\": [[{\"at\": 1}]], \"other_light\": [[{}]]}}",
                "pair: other light attack 1, key 1 needs an");
        assertSays("{\"ready\": 1, \"light\": [[{\"at\": 1}]]}", "ready must be an object");
    }

    private static void assertSays(String json, String what) {
        String said = assertThrows(JsonParseException.class, () -> read(json)).getMessage();
        assertTrue(said.contains(what), said);
    }

    /** Whatever interrupts whatever, no part of the body jumps or stops dead. */
    @Test
    void nothingJumpsWhenOneMovementTakesOver() {
        for (int at = 0; at <= 16; at++) {
            for (int what = 0; what < 5; what++) {
                BodyMotion body = new BodyMotion();
                body.use(0, SET);
                double[] last = null;
                for (int tick = 1; tick < 45; tick++) {
                    body.tick(tick, false);
                    if (tick == 5) {
                        body.swing(tick, Hands.MAIN, 0, false, 5, 12.5);
                    }
                    if (tick == 5 + at) {
                        double[] before = body.at(tick);
                        interrupt(body, tick, what);
                        assertNear(before, body.at(tick), 1.0E-6, "tick " + tick + " by " + what);
                    }
                    for (int part = 0; part < 20; part++) {
                        double[] pose = body.at(tick + part / 20.0);
                        if (last != null) {
                            assertNear(last, pose, 9, "tick " + tick + " by " + what);
                        }
                        last = pose;
                    }
                }
                double[] stance = body.at(45);
                if (what != 3 && what != 1) {
                    assertNear(SET.fight(), stance, 2, "back in the stance after " + what);
                }
            }
        }
    }

    private static void interrupt(BodyMotion body, int tick, int what) {
        switch (what) {
            case 0 -> body.swing(tick, Hands.MAIN, 1, false, 5, 12.5);
            case 1 -> body.hold(tick, tick, Hands.MAIN, 1, true, 6, 5);
            case 2 -> body.stop(tick);
            case 3 -> body.block(tick, true);
            default -> body.correct(tick, Hands.MAIN, 1, false, 6, 14);
        }
    }

    // Places in pixels, and directions, which are in degrees, a tenth of that.
    private static void assertNear(double[] a, double[] b, double most, String when) {
        for (Channel channel : Channel.values()) {
            boolean turns =
                    channel == Channel.BLADE
                            || channel == Channel.VIEW_BLADE
                            || channel == Channel.TURN
                            || channel == Channel.LEAN;
            for (int i = 0; i < channel.size(); i++) {
                int n = channel.at() + i;
                double step = Math.abs(a[n] - b[n]) * (turns ? 0.1 : 1);
                assertTrue(step <= most, when + ": " + channel + " by " + step);
            }
        }
    }

    @Test
    void theModelsAnglesTurnAsTheRotationDoes() {
        Vector3f point = new Vector3f(3, 5, -7);
        for (int i = 0; i < 4000; i++) {
            float y = i % 4 == 0 ? (float) (Math.PI / 2) : i * 0.71F;
            Quaternionf turn = new Quaternionf().rotationZYX(i * 1.3F, y, i * 0.37F);
            Vector3f angles = Limb.angles(turn);
            Quaternionf again = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
            float off =
                    turn.transform(new Vector3f(point))
                            .distance(again.transform(new Vector3f(point)));
            assertTrue(off < 0.06F, i + ": off by " + off);
        }
    }

    @Test
    void aLimbReachesItsPlace() {
        Vector3f root = new Vector3f(-5, 2, 0);
        Vector3f pole = new Vector3f(-0.8F, 0.8F, 0.5F);
        for (int i = 0; i < 200; i++) {
            Vector3f way =
                    new Vector3f((float) Math.sin(i), (float) Math.cos(i * 1.7), -0.6F)
                            .normalize(4.8F + 3.6F * (i % 10) / 10F);
            if (way.angle(pole) > Math.toRadians(150)) {
                // Straight away from where the elbow should point, it can point anywhere.
                continue;
            }
            Vector3f goal = new Vector3f(root).add(way);
            Limb arm = Skeleton.arm(root, goal, pole, -1);
            Vector3f fist = arm.point(new Vector3f(-1, Skeleton.ARM, 0));
            assertTrue(fist.distance(goal) < 0.35F, i + ": off by " + fist.distance(goal));
            // The elbow is on the side it should be.
            Vector3f elbow = arm.point(new Vector3f(0, 4, 0)).sub(root);
            Vector3f across = new Vector3f(way).normalize();
            elbow.sub(across.mul(elbow.dot(across)));
            assertTrue(elbow.dot(pole) > -0.05F, i + ": elbow inside out");
        }
    }

    @Test
    void aFootThatIsDownStandsStill() {
        // Sneaking, walking, sprinting, strafing and walking backward, in blocks a tick.
        double[][] ways = {
            {0, 0.065}, {0, 0.216}, {0, 0.28}, {0.216, 0}, {0, -0.216}, {0.15, 0.15}
        };
        for (double[] way : ways) {
            Gait gait = new Gait();
            for (int tick = 0; tick < 40; tick++) {
                gait.tick(way[0], way[1], 0, 0, true, false, false);
            }
            double worst = 0;
            int down = 0;
            Vector3f[] last = null;
            for (int tick = 0; tick < 30; tick++) {
                gait.tick(way[0], way[1], 0, 0, true, false, false);
                for (int part = 0; part < 4; part++) {
                    Vector3f[] feet = feet(gait.at(part / 4.0));
                    for (int foot = 0; last != null && foot < 2; foot++) {
                        // Only where the sole is on the ground at both times.
                        if (feet[foot].y > 23.8F && last[foot].y > 23.8F) {
                            down++;
                            double quarter = Gait.PIXELS / 4;
                            double x = feet[foot].x - last[foot].x - way[0] * quarter;
                            double z = feet[foot].z - last[foot].z - way[1] * quarter;
                            worst = Math.max(worst, Math.hypot(x, z));
                        }
                    }
                    last = feet;
                }
            }
            assertTrue(down > 20, way[0] + ", " + way[1] + ": the feet are never down");
            assertTrue(worst < 0.5, way[0] + ", " + way[1] + ": slides by " + worst);
        }
    }

    // Where the soles' lowest points are.
    private static Vector3f[] feet(Gait.Step step) {
        Skeleton all = Skeleton.of(SET.ready(), step, 1, 0, 0, false, 1, Holding.ONE, 15, 15);
        return new Vector3f[] {sole(all.front()), sole(all.rear())};
    }

    private static Vector3f sole(Limb leg) {
        Vector3f middle = leg.point(new Vector3f(0, 12, 0));
        float low = middle.y;
        for (int i = 0; i < 4; i++) {
            low = Math.max(low, leg.point(new Vector3f((i & 1) * 4 - 2, 12, (i & 2) * 2 - 2)).y);
        }
        return new Vector3f(middle.x, low, middle.z);
    }

    @Test
    void theFeetStandWhileTheBodyTurns() {
        Gait gait = new Gait();
        gait.tick(0, 0, 0, 0, true, false, false);
        for (int tick = 1; tick <= 4; tick++) {
            gait.tick(0, 0, 0, tick * 5, true, false, false);
        }
        assertEquals(-20, gait.at(1).frontTurn(), 1.0E-6);
        for (int tick = 0; tick < 12; tick++) {
            gait.tick(0, 0, 0, 40, true, false, false);
        }
        assertEquals(0, gait.at(1).frontTurn(), 1.0E-6);
        assertEquals(0, gait.at(1).rearTurn(), 1.0E-6);
    }

    @Test
    void aLongBladeStaysOutOfTheGround() {
        Vector3f down = new Vector3f(0.3F, 0.7F, -0.6F).normalize();
        Vector3f raised = Skeleton.above(new Vector3f(down), 9, 26);
        assertEquals(1, raised.length(), 1.0E-3);
        assertEquals(9, raised.y * 26, 1.0E-3);
        assertEquals(down.x / down.z, raised.x / raised.z, 1.0E-3);
        assertEquals(down, Skeleton.above(new Vector3f(down), 9, 10));
    }

    private static AnimationSet shipped(String name) throws Exception {
        String at = "/assets/slop_combat/slop_combat/animation/" + name + ".json";
        try (var in = BodyTest.class.getResourceAsStream(at)) {
            return read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Every pose of a file: how it is held, and its attacks from beginning to end. */
    private static List<List<double[]>> all(AnimationSet set) {
        List<List<double[]>> all = new ArrayList<>();
        for (double[] pose :
                List.of(set.ready(), set.fight(), set.sprint(), set.block(), set.perfect())) {
            all.add(List.of(pose));
        }
        List<Track> tracks = new ArrayList<>(set.light());
        tracks.addAll(set.other());
        tracks.addAll(set.both());
        tracks.add(set.heavy());
        for (Track track : tracks) {
            List<double[]> poses = new ArrayList<>();
            for (double time = -1; time <= 2; time += 0.01) {
                poses.add(track.at(time));
            }
            all.add(poses);
        }
        return all;
    }

    // Where a pose wants a hand, as the model counts.
    private static Vector3f wanted(double[] pose, Channel channel) {
        double[] hand = numbers(pose, channel);
        return new Vector3f((float) -hand[0], (float) (24 - hand[1]), (float) -hand[2]);
    }

    @Test
    void theShippedAnimationsAreWithinReach() throws Exception {
        Gait.Step still = new Gait().at(0);
        AnimationSet sword = shipped("sword");
        // As many as the sword's moveset has, and as its pair strikes with each hand.
        assertEquals(3, sword.light().size());
        assertEquals(2, sword.pair().light().size());
        assertEquals(2, sword.pair().other().size());
        assertEquals(1, sword.pair().both().size());
        for (Track track : sword.light()) {
            for (double time = -1; time <= 2; time += 0.05) {
                double[] pose = track.at(time);
                Limb arm = Skeleton.of(pose, still, 1, 0, 0, false, 1, Holding.ONE, 15, 0).hand();
                float off = Skeleton.fist(arm, -1).distance(wanted(pose, Channel.HAND));
                assertTrue(off < 0.5, "out of reach by " + off + " at " + time);
            }
        }
        for (List<double[]> poses : all(sword.pair())) {
            for (double[] pose : poses) {
                Skeleton body = Skeleton.of(pose, still, 1, 0, 0, false, 1, Holding.PAIR, 15, 15);
                float main = Skeleton.fist(body.hand(), -1).distance(wanted(pose, Channel.HAND));
                Vector3f other = wanted(pose, Channel.OTHER_HAND);
                float off = Skeleton.fist(body.other(), 1).distance(other);
                assertTrue(Math.max(main, off) < 3, "out of reach by " + main + ", " + off);
            }
        }
    }

    /** However one stands, walks, looks and swings, and however large the weapon is. */
    @Test
    void bothHandsAreReallyOnATwoHandedWeapon() throws Exception {
        Gait walk = new Gait();
        Gait sprint = new Gait();
        for (int tick = 0; tick < 23; tick++) {
            walk.tick(0, 0.216, 0, 0, true, false, false);
            sprint.tick(0, 0.28, 0, 0, true, false, true);
        }
        List<Gait.Step> steps = List.of(new Gait().at(0), walk.at(0.5), sprint.at(0));
        for (List<double[]> poses : all(shipped("hammer"))) {
            for (double[] pose : poses) {
                for (Gait.Step step : steps) {
                    for (float pitch : new float[] {-1.2F, 0, 1.2F}) {
                        for (float length : new float[] {15, 21, 27}) {
                            Skeleton body =
                                    Skeleton.of(
                                            pose,
                                            step,
                                            1,
                                            0.3F,
                                            pitch,
                                            false,
                                            1,
                                            Holding.BOTH,
                                            length,
                                            0);
                            Vector3f between =
                                    Skeleton.fist(body.other(), 1)
                                            .sub(Skeleton.fist(body.hand(), -1));
                            float along = between.dot(body.blade());
                            float beside = new Vector3f(between).fma(-along, body.blade()).length();
                            assertTrue(beside < 0.6F, "beside the shaft by " + beside);
                            assertTrue(along < -4, "the fists are " + along + " apart");
                        }
                    }
                }
            }
        }
    }

    /** In one's own view hands turn smoothly, whatever the wrist has to do. */
    @Test
    void theOwnHandsNeverJump() throws Exception {
        AnimationSet sword = shipped("sword");
        smooth(sword, Holding.ONE);
        smooth(sword.pair(), Holding.PAIR);
        smooth(shipped("hammer"), Holding.BOTH);
        smooth(shipped("hammer").pair(), Holding.PAIR);
    }

    private static void smooth(AnimationSet set, Holding holding) {
        for (List<double[]> poses : all(set)) {
            OwnView last = null;
            for (double[] pose : poses) {
                OwnView view = OwnView.of(pose, 1, 1.1F, holding, false);
                if (last != null) {
                    near(last.main(), view.main());
                    if (view.other() != null) {
                        near(last.other(), view.other());
                    }
                }
                last = view;
            }
        }
    }

    @Test
    void theEmptyHandOfARollComesUpFromOutOfSight() {
        for (OwnArm.Quad quad : OwnView.reaching(0, -1, false).quads()) {
            for (Vector3f corner : quad.corners()) {
                // With the game's usual field of view, 35 degrees down is where sight ends.
                assertTrue(corner.y < -0.7F * -corner.z || corner.z > -0.05F, corner.toString());
            }
        }
    }

    private static void near(OwnView.Held a, OwnView.Held b) {
        for (int i = 0; i < a.arm().quads().size(); i++) {
            OwnArm.Quad one = a.arm().quads().get(i);
            OwnArm.Quad two = b.arm().quads().get(i);
            // The order of the corners may turn around, their middle can't.
            float way = middle(one).distance(middle(two));
            assertTrue(way < 0.1F, "piece " + i + " jumps by " + way);
        }
    }

    private static Vector3f middle(OwnArm.Quad quad) {
        Vector3f middle = new Vector3f();
        for (Vector3f corner : quad.corners()) {
            middle.add(corner);
        }
        return middle.div(4);
    }

    /** The hand is the end of a block, which the grip goes through. */
    @Test
    void theGripGoesThroughTheEndOfTheArm() throws Exception {
        for (AnimationSet set : List.of(shipped("sword"), shipped("hammer").pair())) {
            Holding holding = set.pair() == null ? Holding.PAIR : Holding.ONE;
            for (List<double[]> poses : all(set)) {
                for (double[] pose : poses) {
                    OwnView view = OwnView.of(pose, 1, 1.1F, holding, false);
                    through(view.main(), numbers(pose, Channel.VIEW_HAND));
                    if (view.other() != null) {
                        through(view.other(), numbers(pose, Channel.VIEW_OTHER));
                    }
                }
            }
        }
    }

    private static void through(OwnView.Held held, double[] hand) {
        Vector3f at = new Vector3f((float) hand[0], (float) hand[1], (float) -hand[2]);
        // The weapon's line goes through the hand's middle.
        Vector3f off = new Vector3f(held.grip()).sub(at);
        assertTrue(off.fma(-off.dot(held.blade()), held.blade()).length() < 1.0E-3);
        float end = -1;
        for (OwnArm.Quad quad : held.arm().quads()) {
            for (Vector3f corner : quad.corners()) {
                end = Math.max(end, new Vector3f(corner).sub(at).dot(held.arm().forearm()));
            }
        }
        // Neither beyond the arm nor deep inside it.
        assertEquals(2.1 * OwnArm.PIXEL, end, 0.2 * OwnArm.PIXEL);
    }

    /** Standing, a sword in one's own view is where the game itself shows one, and as upright. */
    @Test
    void aSwordStandsInTheOwnViewAsTheGameShowsIt() throws Exception {
        // From the game's hand and its display of a tool held in it.
        Vector3f blade = new Vector3f(0, 0.94F, 0.342F);
        Vector3f grip = new Vector3f(0.631F, -0.573F, -0.742F);
        AnimationSet sword = shipped("sword");
        for (double[] pose : List.of(sword.ready(), sword.fight())) {
            OwnView.Held held = OwnView.of(pose, 1, 0.75F, Holding.ONE, false).main();
            double off = Math.toDegrees(held.blade().angle(blade));
            assertTrue(off < 8, "turned by " + off);
            assertTrue(held.grip().distance(grip) < 0.13F, "away by " + held.grip().distance(grip));
        }
        for (double[] pose : List.of(sword.pair().ready(), sword.pair().fight())) {
            OwnView view = OwnView.of(pose, 1, 0.75F, Holding.PAIR, false);
            mirrored(view.main().blade(), view.other().blade());
            mirrored(view.main().grip(), view.other().grip());
            assertTrue(Math.toDegrees(view.main().blade().angle(blade)) < 8);
        }
    }

    /** What strikes goes ahead: a hammer's face, a blade's edge, from either side. */
    @Test
    void theStrikingSideLeadsInEverySwing() throws Exception {
        AnimationSet sword = shipped("sword");
        AnimationSet hammer = shipped("hammer");
        leads(sword, Holding.ONE);
        leads(sword.pair(), Holding.PAIR);
        leads(hammer, Holding.BOTH);
        leads(hammer.pair(), Holding.PAIR);
        // Drawn without a word about flat sides.
        leads(SET, Holding.ONE);
    }

    private static void leads(AnimationSet set, Holding holding) {
        List<Track> tracks = new ArrayList<>(set.light());
        tracks.addAll(set.other());
        tracks.addAll(set.both());
        tracks.add(set.heavy());
        for (int side = -1; side <= 1; side += 2) {
            for (Track track : tracks) {
                for (double time = 0.3; time <= 1; time += 0.05) {
                    List<Vector3f[]> before = weapons(track.at(time - 0.02), side, holding);
                    List<Vector3f[]> now = weapons(track.at(time), side, holding);
                    for (int i = 0; i < now.size(); i++) {
                        Vector3f way = new Vector3f(now.get(i)[0]).sub(before.get(i)[0]);
                        // The other hand of a pair only moves along.
                        if (way.length() > 0.02F) {
                            float led = Edge.of(now.get(i)[0], now.get(i)[1]).dot(way.normalize());
                            assertTrue(led > 0.6F, i + " leads by " + led + " at " + time);
                        }
                    }
                }
            }
        }
    }

    // The blades and the flat sides, in one's own view and as others see them.
    private static List<Vector3f[]> weapons(double[] pose, int side, Holding holding) {
        List<Vector3f[]> all = new ArrayList<>();
        OwnView view = OwnView.of(pose, side, 1.1F, holding, false);
        Gait.Step still = new Gait().at(0);
        Skeleton body = Skeleton.of(pose, still, side, 0, 0, false, 1, holding, 15, 15);
        all.add(new Vector3f[] {view.main().blade(), view.main().flat()});
        all.add(new Vector3f[] {seen(body.blade()), seen(body.flat())});
        if (holding == Holding.PAIR) {
            all.add(new Vector3f[] {view.other().blade(), view.other().flat()});
            all.add(new Vector3f[] {seen(body.otherBlade()), seen(body.otherFlat())});
        }
        return all;
    }

    // A model counts to the left and down.
    private static Vector3f seen(Vector3f model) {
        return new Vector3f(-model.x, -model.y, model.z);
    }

    @Test
    void theWristTurnsAWeaponOverBetweenTwoSwings() throws Exception {
        Track first = shipped("hammer").light(Hands.MAIN, 0);
        Vector3f last = null;
        double turned = 0;
        for (double time = 1.3; time <= 2; time += 0.01) {
            Vector3f[] weapon = weapons(first.at(time), 1, Holding.BOTH).getFirst();
            Vector3f edge = Edge.of(weapon[0], weapon[1]);
            if (last != null) {
                double step = Math.toDegrees(edge.angle(last));
                assertTrue(step < 12, "turns by " + step + " at once at " + time);
                turned += step;
            }
            last = edge;
        }
        assertTrue(turned > 130, "turned by " + turned);
    }

    @Test
    void theMiddleOfTheViewIsFreeWhileStanding() throws Exception {
        AnimationSet sword = shipped("sword");
        AnimationSet hammer = shipped("hammer");
        free(OwnView.of(sword.ready(), 1, 1.1F, Holding.ONE, false));
        free(OwnView.of(sword.fight(), 1, 1.1F, Holding.ONE, false));
        free(OwnView.of(sword.pair().ready(), 1, 1.1F, Holding.PAIR, false));
        free(OwnView.of(sword.pair().fight(), 1, 1.1F, Holding.PAIR, false));
        free(OwnView.of(hammer.pair().ready(), 1, 1.1F, Holding.PAIR, false));
        free(OwnView.of(hammer.pair().fight(), 1, 1.1F, Holding.PAIR, false));
        free(OwnView.of(hammer.ready(), 1, 1.1F, Holding.BOTH, false));
        free(OwnView.of(hammer.fight(), 1, 1.1F, Holding.BOTH, false));
    }

    private static void free(OwnView view) {
        for (OwnView.Held held :
                view.other() == null ? List.of(view.main()) : List.of(view.main(), view.other())) {
            for (float part = 0; part <= 1; part += 0.05F) {
                Vector3f at = new Vector3f(held.grip()).fma(1.1F * part, held.blade());
                double off = Math.hypot(at.x, at.y) / -at.z;
                assertTrue(off > 0.12, "the weapon is " + off + " from the crosshair");
            }
        }
    }

    @Test
    void aHeavierWeaponLagsFurtherBehindTheView() {
        Gait.Step still = new Gait().at(0);
        double light = lag(0.2, still);
        double heavy = lag(1, still);
        assertTrue(light < -0.5, "light " + light);
        assertTrue(heavy < 1.5 * light, "heavy " + heavy + ", light " + light);
        Sway sway = turned(1);
        for (int tick = 0; tick < 60; tick++) {
            sway.tick(60, 0, 0, 1);
        }
        double[] pose = new double[Channel.SIZE];
        sway.apply(pose, still, 1, 1);
        assertArrayEquals(new double[Channel.SIZE], pose, 1.0E-2);
    }

    private static Sway turned(double weight) {
        Sway sway = new Sway();
        for (int tick = 0; tick <= 4; tick++) {
            sway.tick(tick * 15, 0, 0, weight);
        }
        return sway;
    }

    private static double lag(double weight, Gait.Step step) {
        double[] pose = new double[Channel.SIZE];
        turned(weight).apply(pose, step, weight, 1);
        return pose[Channel.VIEW_BLADE.at()];
    }

    @Test
    void aLeftHandedPlayerIsTheMirrorImage() {
        Gait gait = new Gait();
        for (double time = 0; time <= 2; time += 0.25) {
            double[] pose = SET.light(Hands.MAIN, 0).at(time);
            Skeleton right =
                    Skeleton.of(pose, gait.at(0), 1, 0.4F, 0.2F, false, 1, Holding.ONE, 15, 15);
            Skeleton left =
                    Skeleton.of(pose, gait.at(0), -1, -0.4F, 0.2F, false, 1, Holding.ONE, 15, 15);
            mirrored(right.blade(), left.blade());
            mirrored(right.neck(), left.neck());
            mirrored(
                    right.hand().point(new Vector3f(-1, 9, 0)),
                    left.hand().point(new Vector3f(1, 9, 0)));
            mirrored(
                    right.front().point(new Vector3f(0, 12, 0)),
                    left.front().point(new Vector3f(0, 12, 0)));
        }
    }

    private static void mirrored(Vector3f a, Vector3f b) {
        assertEquals(0, new Vector3f(-a.x, a.y, a.z).distance(b), 0.02);
    }
}
