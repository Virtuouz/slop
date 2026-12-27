package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A combo is one movement. Plays combos tick by tick as the game does and measures the speed of
 * everything, so that nobody has to see where one attack ends and the next begins.
 */
class FlowTest {
    private static final double STEP = 0.05;
    private static final float REACH = 15;

    /**
     * A combo as the game times it.
     *
     * @param last which way the last attack goes, if that is up to the player
     * @param hits when each hits
     * @param lengths how long each attack takes, over and over
     * @param hands which hands strike each, and {@code steps} its place among those of that hand
     */
    private record Combo(
            StepWay last,
            String name,
            AnimationSet set,
            Holding holding,
            double[] hits,
            double[] lengths,
            Hands[] hands,
            int[] steps) {
        Combo(
                String name,
                AnimationSet set,
                Holding holding,
                double hit,
                double[] lengths,
                Hands[] hands,
                int[] steps) {
            this(
                    StepWay.NONE,
                    name,
                    set,
                    holding,
                    new double[lengths.length],
                    lengths,
                    hands,
                    steps);
            Arrays.fill(hits, hit);
        }

        BodyMotion.Blow blow(int n) {
            int i = n % lengths.length;
            boolean ends = i == lengths.length - 1;
            return new BodyMotion.Blow(
                    hands[i], steps[i], ends ? last : StepWay.NONE, false, hits[i], lengths[i]);
        }
    }

    @Test
    void contactStopsOnlyThePictureAndCatchesUp() throws Exception {
        var set = shipped("sword");
        var pose = new BodyMotion();
        var normal = new BodyMotion();
        for (var body : List.of(normal, pose)) {
            body.use(0, set);
            body.swing(10, new BodyMotion.Blow(Hands.MAIN, 0, false, 2, 13), null);
        }
        var contact = pose.at(12.25);
        pose.bite(12.25, 1);
        normal.bite(12.25, 0);
        assertTrue(Arrays.equals(contact, pose.at(12.75)));
        assertTrue(!Arrays.equals(contact, normal.at(12.75)));
        assertTrue(Arrays.equals(normal.at(16.25), pose.at(16.25)));
    }

    private static AnimationSet shipped(String name) throws Exception {
        String at = "/assets/slop_combat/slop_combat/animation/" + name + ".json";
        try (var in = FlowTest.class.getResourceAsStream(at)) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return AnimationSet.read(JsonParser.parseString(json).getAsJsonObject());
        }
    }

    /** A kind of weapon that only files add, which the game tests' pack does. */
    static AnimationSet added(String name) throws Exception {
        Path at =
                Path.of(
                        "../../../src/gametest/resources/assets/slop_combat_test/slop_combat/animation");
        String json = Files.readString(at.resolve(name + ".json"));
        return AnimationSet.read(JsonParser.parseString(json).getAsJsonObject());
    }

    static Moveset colossus() throws Exception {
        Path at =
                Path.of(
                        "../../../src/gametest/resources/data/slop_combat_test/slop_combat/moveset",
                        "colossus.json");
        return Moveset.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(at)))
                .getOrThrow();
    }

    private static List<Combo> combos() throws Exception {
        Hands main = Hands.MAIN;
        List<Combo> combos = new ArrayList<>();
        List<Attack> light = colossus().light();
        for (StepWay way : StepWay.values()) {
            if (way != StepWay.NONE) {
                int count = light.size();
                double[] hits = new double[count];
                double[] lengths = new double[count];
                for (int i = 0; i < count; i++) {
                    Attack attack = light.get(i).toward(way);
                    lengths[i] = 20 * attack.duration();
                    hits[i] = attack.hitTick(lengths[i]);
                }
                combos.add(
                        new Combo(
                                way,
                                "colossus " + way.key(),
                                added("colossus"),
                                Holding.BOTH,
                                hits,
                                lengths,
                                Collections.nCopies(count, main).toArray(Hands[]::new),
                                IntStream.range(0, count).toArray()));
            }
        }
        combos.addAll(
                0,
                List.of(
                        new Combo(
                                "sword",
                                shipped("sword"),
                                Holding.ONE,
                                2,
                                new double[] {12.5, 12.5, 15},
                                new Hands[] {main, main, main},
                                new int[] {0, 1, 2}),
                        new Combo(
                                "hammer",
                                shipped("hammer"),
                                Holding.BOTH,
                                7,
                                new double[] {25, 25},
                                new Hands[] {main, main},
                                new int[] {0, 1}),
                        new Combo(
                                "pair",
                                shipped("sword").pair(),
                                Holding.PAIR,
                                2,
                                new double[] {12.5, 12.5, 12.5, 12.5, 15},
                                new Hands[] {main, Hands.OTHER, main, Hands.OTHER, Hands.BOTH},
                                new int[] {0, 0, 1, 1, 0}),
                        new Combo(
                                "glaive",
                                added("glaive"),
                                Holding.BOTH,
                                6,
                                new double[] {24, 24},
                                new Hands[] {main, main},
                                new int[] {0, 1})));
        return combos;
    }

    /** What moves, at one moment. */
    private record Moment(
            double time,
            Skeleton body,
            Vector3f tip,
            Vector3f otherTip,
            OwnView view,
            Vector3f viewTip,
            Vector3f viewOther) {}

    /**
     * @param hits is given the moments of the hits
     * @param late how many ticks too late the player asks for each next attack
     */
    private static List<Moment> play(Combo combo, int attacks, int late, List<Double> hits) {
        BodyMotion body = new BodyMotion();
        body.use(0, combo.set);
        List<Moment> moments = new ArrayList<>();
        double free = 10;
        int done = 0;
        for (int tick = 1; tick < 180; tick++) {
            body.tick(tick, false);
            if (done < attacks && tick >= free - 1.0E-6 + (done == 0 ? 0 : late)) {
                BodyMotion.Blow blow = combo.blow(done);
                free = (tick - free <= 3 ? free : tick) + blow.length();
                body.swing(tick, blow, combo.blow(done + 1));
                hits.add(tick + blow.hit());
                done++;
            } else if (done < attacks && tick >= free - 3 + (done == 0 ? 0 : late)) {
                body.hold(tick, tick, combo.blow(done), null, 6);
            }
            if (tick > 5) {
                for (int part = 0; part < 1 / STEP; part++) {
                    double[] pose = body.at(tick + part * STEP);
                    moments.add(moment(tick + part * STEP, pose, combo.holding));
                }
            }
        }
        return moments;
    }

    private static Moment moment(double time, double[] pose, Holding holding) {
        Gait.Step still = new Gait().at(0);
        Skeleton body = Skeleton.of(pose, still, 1, 0, 0, false, 1, holding, REACH, REACH);
        OwnView view = OwnView.of(pose, 1, 1.1F, holding, false);
        return new Moment(
                time,
                body,
                Skeleton.fist(body.hand(), -1).fma(REACH, body.blade()),
                Skeleton.fist(body.other(), 1).fma(REACH, body.otherBlade()),
                view,
                new Vector3f(view.main().grip()).fma(1.1F, view.main().blade()),
                view.other() == null
                        ? new Vector3f()
                        : new Vector3f(view.other().grip()).fma(1.1F, view.other().blade()));
    }

    /** Something's speed between two moments. */
    private interface Speed {
        double of(Moment a, Moment b);
    }

    private static List<Moment> between(List<Moment> all, double from, double to) {
        return all.stream().filter(m -> m.time >= from && m.time <= to).toList();
    }

    private static double[] speeds(List<Moment> moments, Speed speed) {
        double[] speeds = new double[moments.size() - 1];
        for (int i = 0; i < speeds.length; i++) {
            speeds[i] = speed.of(moments.get(i), moments.get(i + 1)) / STEP;
        }
        return speeds;
    }

    // Of a pair, the weapons together: one may rest while the other strikes.
    private static double tips(Moment a, Moment b) {
        return a.tip.distance(b.tip) + pair(a, a.otherTip.distance(b.otherTip));
    }

    private static double viewTips(Moment a, Moment b) {
        return a.viewTip.distance(b.viewTip) + pair(a, a.viewOther.distance(b.viewOther));
    }

    private static double pair(Moment at, double other) {
        return at.view.other() != null && at.body.otherBlade().dot(at.body.blade()) < 0.99999
                ? other
                : 0;
    }

    /** Between two hits a weapon slows down and speeds up, but never comes to rest. */
    @Test
    void aWeaponNeverStopsWithinACombo() throws Exception {
        for (Combo combo : combos()) {
            List<Double> hits = new ArrayList<>();
            List<Moment> all = play(combo, 7, 0, hits);
            for (int i = 0; i + 1 < hits.size(); i++) {
                List<Moment> way = between(all, hits.get(i), hits.get(i + 1));
                for (Speed speed : List.<Speed>of(FlowTest::tips, FlowTest::viewTips)) {
                    double[] speeds = speeds(way, speed);
                    double mean = 0;
                    double least = Double.POSITIVE_INFINITY;
                    for (double one : speeds) {
                        mean += one / speeds.length;
                        least = Math.min(least, one);
                    }
                    String what = combo.name + " after hit " + (i + 1) + ": ";
                    assertTrue(least > 0.12 * mean, what + least + " of " + mean);
                }
            }
        }
    }

    /** Looks at one hand in one's own view, and at the same hand a moment before. */
    private interface Look {
        void at(OwnView.Held held, OwnView.Held before, int side, String when);
    }

    /**
     * A fist is closed: in one's own view a weapon stays square to the forearm, give or take a
     * wrist, whatever is done and whenever, and the arm doesn't whirl around.
     */
    @Test
    void aFistNeverOpens() throws Exception {
        everywhere((held, before, side, when) -> {
            Vector3f forearm = held.arm().forearm();
            double tilt = Math.toDegrees(forearm.angle(held.blade())) - 90;
            assertTrue(Math.abs(tilt) < 28.5, when + " the weapon tilts by " + tilt);
            double turned = Math.toDegrees(forearm.angle(before.arm().forearm())) / STEP;
            assertTrue(turned < 90, when + " the arm turns by " + turned + " in a tick");
        });
    }

    /** No arm in one's own view seems to be somebody else's. */
    @Test
    void anElbowStaysOnItsOwnSide() throws Exception {
        everywhere((held, before, side, when) -> {
            Vector3f fist = new Vector3f(held.arm().fist()).mul(1, 1, -1);
            Vector3f forearm = new Vector3f(held.arm().forearm()).mul(1, 1, -1);
            double strays = SeenArm.strays(side, fist, forearm);
            // A little more while one movement still fades into another that came late.
            double most = when.contains(" late") && !when.contains(" 0 late") ? 0.15 : 0.1;
            assertTrue(strays < most, when + " the elbow is off by " + strays);
        });
    }

    /** Every combo, whenever the next click comes, every held attack and every still pose. */
    private static void everywhere(Look look) throws Exception {
        for (Combo combo : combos()) {
            for (int late = 0; late < 14; late++) {
                OwnView last = null;
                for (Moment at : play(combo, 7, late, new ArrayList<>())) {
                    String when = combo.name + ", " + late + " late at " + at.time;
                    look(look, at.view, last, when);
                    last = at.view;
                }
            }
            for (double[] pose : still(combo.set)) {
                OwnView view = OwnView.of(pose, 1, 1.1F, combo.holding, false);
                look(look, view, null, combo.name + " standing");
            }
            Flow.Part heavy = new Flow.Part(combo.set.heavy(), 9, 40);
            AnimationSet set = combo.set;
            Flow flow = new Flow(null, heavy, null, set.fight(), 6, set.weight());
            OwnView last = null;
            for (double time = -6; time < 40; time += STEP) {
                OwnView view = OwnView.of(flow.at(time), 1, 1.1F, combo.holding, false);
                look(look, view, last, combo.name + ", heavy at " + time);
                last = view;
            }
        }
    }

    private static void look(Look look, OwnView view, OwnView last, String when) {
        OwnView before = last == null ? view : last;
        look.at(view.main(), before.main(), 1, when);
        if (view.other() != null) {
            look.at(view.other(), before.other(), -1, when + ", other hand,");
        }
    }

    private static List<double[]> still(AnimationSet set) {
        return List.of(set.ready(), set.fight(), set.sprint(), set.block(), set.perfect());
    }

    /** Nothing gets faster or slower at once, also when the player asks late. */
    @Test
    void nothingChangesItsSpeedAtOnce() throws Exception {
        for (Combo combo : combos()) {
            for (int late = 0; late < 14; late++) {
                List<Moment> all = play(combo, 4, late, new ArrayList<>());
                String what = combo.name + ", " + late + " late, ";
                even(all, FlowTest::tips, 12, what + "tip");
                even(all, FlowTest::viewTips, 0.6, what + "tip in the own view");
                even(all, (a, b) -> fist(a).distance(fist(b)), 6, what + "hand");
                even(all, (a, b) -> elbow(a).distance(elbow(b)), 12, what + "elbow");
                even(all, (a, b) -> a.body.neck().distance(b.body.neck()), 3, what + "neck");
            }
        }
    }

    private static Vector3f fist(Moment at) {
        return Skeleton.fist(at.body.hand(), -1);
    }

    private static Vector3f elbow(Moment at) {
        return at.body.hand().point(new Vector3f(0, 4, 0));
    }

    private static void even(List<Moment> all, Speed speed, double most, String what) {
        double[] speeds = speeds(all, speed);
        for (int i = 1; i < speeds.length; i++) {
            double jump = Math.abs(speeds[i] - speeds[i - 1]);
            assertTrue(jump < most, what + " by " + jump + " at " + all.get(i).time);
        }
    }

    private static double rolled(Moment a, Moment b) {
        return rolled(a.body.blade(), a.body.flat(), b.body.blade(), b.body.flat());
    }

    // How far a weapon turned about itself, and not with where it points, in degrees.
    private static double rolled(Vector3f a, Vector3f flatA, Vector3f b, Vector3f flatB) {
        Vector3f carried = new Quaternionf().rotationTo(a, b).transform(new Vector3f(flatA));
        return Math.toDegrees(
                Math.abs(
                        Math.atan2(
                                carried.cross(flatB, new Vector3f()).dot(b), carried.dot(flatB))));
    }

    /**
     * The hand turns a weapon over while it slows and gathers, spread over the whole arc, and
     * neither on the spot nor during a strike.
     */
    @Test
    void aWeaponTurnsOverWhileItIsLedAround() throws Exception {
        for (Combo combo : combos()) {
            List<Double> hits = new ArrayList<>();
            List<Moment> all = play(combo, 7, 0, hits);
            for (int i = 0; i + 1 < hits.size(); i++) {
                List<Moment> way = between(all, hits.get(i), hits.get(i + 1));
                turns(way, combo.name + " after hit " + (i + 1), FlowTest::rolled);
                turns(
                        way,
                        combo.name + " in the own view after hit " + (i + 1),
                        (a, b) ->
                                rolled(
                                        a.view.main().blade(),
                                        a.view.main().flat(),
                                        b.view.main().blade(),
                                        b.view.main().flat()));
            }
        }
    }

    private static void turns(List<Moment> way, String what, Speed speed) {
        double[] speeds = speeds(way, speed);
        double whole = 0;
        double most = 0;
        for (double one : speeds) {
            whole += one;
            most = Math.max(most, one);
        }
        assertTrue(most < 50, what + ": turns by " + most + " in a tick");
        if (whole * STEP < 60) {
            return;
        }
        // The shortest time that half of the turning happens in.
        int half = speeds.length;
        for (int from = 0; from < speeds.length; from++) {
            double sum = 0;
            for (int to = from; to < speeds.length; to++) {
                sum += speeds[to];
                if (sum > whole / 2) {
                    half = Math.min(half, to - from + 1);
                    break;
                }
            }
        }
        double share = half / (double) speeds.length;
        assertTrue(share > 0.12, what + ": half of the turn in " + share + " of the way");
    }

    /** No wrist does what a wrist can't, or only just and for a moment. */
    @Test
    void wristsStayWithinWhatTheyCanDo() throws Exception {
        for (Combo combo : combos()) {
            List<Double> hits = new ArrayList<>();
            List<Moment> all = play(combo, 7, 0, hits);
            double sum = 0;
            for (Moment at : all) {
                Wrist wrist =
                        Wrist.of(
                                at.body.shoulder(-1),
                                elbow(at),
                                at.body.hand().point(new Vector3f(0, 9, 0)),
                                at.body.blade(),
                                Edge.of(at.body.blade(), at.body.flat()),
                                -1);
                sum += wrist.over();
                String what = combo.name + " at " + at.time + ": " + wrist;
                assertTrue(wrist.over() < 50, what);
            }
            double mean = sum / all.size();
            assertTrue(mean < 6, combo.name + " is over by " + mean);
        }
    }

    /** From the ground up: the hips turn back before the weapon does. */
    @Test
    void theHipsGoAheadOfTheWeapon() throws Exception {
        for (Combo combo : combos().subList(0, 2)) {
            BodyMotion.Blow first = combo.blow(0);
            BodyMotion.Blow second = combo.blow(1);
            Flow flow =
                    new Flow(
                            null,
                            part(combo, first),
                            part(combo, second),
                            combo.set.fight(),
                            2,
                            combo.set.weight());
            double from = first.hit() + 1;
            double to = first.length() + second.hit();
            double hips = turningPoint(flow, Channel.TURN.at(), from, to);
            double blade = turningPoint(flow, Channel.HAND.at(), from, to);
            assertTrue(hips < blade - 0.3, combo.name + ": hips at " + hips + ", " + blade);
        }
    }

    private static Flow.Part part(Combo combo, BodyMotion.Blow blow) {
        Track track = combo.set.light(blow.hands(), blow.step(), blow.way());
        return new Flow.Part(track, blow.hit(), blow.length());
    }

    // When a number that got smaller starts to get bigger.
    private static double turningPoint(Flow flow, int number, double from, double to) {
        double when = from;
        double least = Double.POSITIVE_INFINITY;
        for (double time = from; time < to; time += STEP) {
            double at = flow.at(time)[number];
            if (at < least) {
                least = at;
                when = time;
            }
        }
        return when;
    }
}
