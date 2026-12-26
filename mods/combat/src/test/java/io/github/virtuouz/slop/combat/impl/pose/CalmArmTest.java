package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import io.github.virtuouz.slop.combat.impl.pose.BodyMotion.Blow;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The arm in one's own view has no jerks: it doesn't whip, swing out or spin while its weapon
 * hardly moves, whatever is done and whatever breaks it off. Looks at it as often as a screen with
 * 60 pictures a second shows it.
 */
class CalmArmTest {
    private static final double FRAME = 1 / 3.0;
    // What one sees, sideways and up, as parts of how far away it is.
    private static final double WIDE = 1.24;
    private static final double HIGH = 0.7;

    /**
     * How much an arm may do, all in degrees a tick.
     *
     * @param turn how fast it may turn
     * @param alone how much faster than its weapon
     * @param sudden how much that may change from one picture to the next
     * @param spin how fast it may spin about itself
     */
    private record Limits(double turn, double alone, double sudden, double spin) {}

    /** While one movement goes on as it was planned. */
    private static final Limits PLANNED = new Limits(60, 22, 45, 120);

    /** While something breaks it off. The weapon itself turns by up to 85 then. */
    private static final Limits BROKEN = new Limits(90, 60, 90, 145);

    private record Kind(
            String name,
            AnimationSet set,
            Holding holding,
            float reach,
            Blow[] combo,
            Blow heavy,
            int holdTicks) {
        Blow blow(int n) {
            return combo[n % combo.length];
        }
    }

    /** What a player does in a tick. */
    private interface Doing {
        void at(int tick, BodyMotion body);
    }

    private static List<Kind> kinds() throws Exception {
        AnimationSet sword = shipped("sword");
        Blow heavy = new Blow(Hands.MAIN, 0, true, 4, 18.75);
        return List.of(
                new Kind(
                        "sword",
                        sword,
                        Holding.ONE,
                        1.1F,
                        new Blow[] {
                            new Blow(Hands.MAIN, 0, false, 2, 12.5),
                            new Blow(Hands.MAIN, 1, false, 2, 12.5),
                            new Blow(Hands.MAIN, 2, false, 2, 15)
                        },
                        heavy,
                        10),
                new Kind(
                        "hammer",
                        shipped("hammer"),
                        Holding.BOTH,
                        1.4F,
                        new Blow[] {
                            new Blow(Hands.MAIN, 0, false, 7, 25),
                            new Blow(Hands.MAIN, 1, false, 7, 25)
                        },
                        new Blow(Hands.MAIN, 0, true, 9, 40),
                        10),
                new Kind(
                        "pair",
                        sword.pair(),
                        Holding.PAIR,
                        1.1F,
                        new Blow[] {
                            new Blow(Hands.MAIN, 0, false, 2, 12.5),
                            new Blow(Hands.OTHER, 0, false, 2, 12.5),
                            new Blow(Hands.MAIN, 1, false, 2, 12.5),
                            new Blow(Hands.OTHER, 1, false, 2, 12.5),
                            new Blow(Hands.BOTH, 0, false, 2, 15)
                        },
                        heavy,
                        10),
                // A kind that a pack adds with files only.
                new Kind(
                        "glaive",
                        FlowTest.added("glaive"),
                        Holding.BOTH,
                        1.4F,
                        new Blow[] {
                            new Blow(Hands.MAIN, 0, false, 6, 24),
                            new Blow(Hands.MAIN, 1, false, 6, 24)
                        },
                        new Blow(Hands.MAIN, 0, true, 8, 34),
                        10));
    }

    /** A very long weapon whose combo turns the whole body and ends in a dash, each way. */
    private static List<Kind> colossi() throws Exception {
        AnimationSet set = FlowTest.added("colossus");
        var moveset = FlowTest.colossus();
        List<Kind> kinds = new ArrayList<>();
        for (StepWay way : StepWay.values()) {
            if (way == StepWay.NONE) {
                continue;
            }
            int count = moveset.light().size();
            Blow[] combo = new Blow[count];
            for (int i = 0; i < count; i++) {
                Attack attack = moveset.light().get(i).toward(way);
                double length = 20 * attack.duration();
                StepWay goes = i == count - 1 ? way : StepWay.NONE;
                combo[i] = new Blow(Hands.MAIN, i, goes, false, attack.hitTick(length), length);
            }
            Attack heavy = moveset.heavy().orElseThrow();
            double length = 20 * heavy.duration();
            kinds.add(
                    new Kind(
                            "colossus " + way.key(),
                            set,
                            Holding.BOTH,
                            1.4F,
                            combo,
                            new Blow(Hands.MAIN, 0, true, heavy.hitTick(length), length),
                            10));
        }
        return kinds;
    }

    /** All kinds, and one of the long ones. */
    private static List<Kind> all() throws Exception {
        List<Kind> kinds = new ArrayList<>(kinds());
        kinds.add(colossi().getFirst());
        return kinds;
    }

    private static AnimationSet shipped(String name) throws Exception {
        String at = "/assets/slop_combat/slop_combat/animation/" + name + ".json";
        try (var in = CalmArmTest.class.getResourceAsStream(at)) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return AnimationSet.read(JsonParser.parseString(json).getAsJsonObject());
        }
    }

    /** A combo from tick 10 on, whose clicks come so many ticks late. */
    private static Doing combo(Kind kind, int blows, int late) {
        double[] free = {10};
        int[] done = {0};
        return (tick, body) -> {
            if (done[0] == blows) {
                return;
            }
            double due = free[0] + (done[0] == 0 ? 0 : late);
            Blow blow = kind.blow(done[0]);
            if (tick >= due - 1.0E-6) {
                free[0] = (tick - free[0] <= 3 ? free[0] : tick) + blow.length();
                body.swing(tick, blow, kind.blow(done[0] + 1));
                done[0]++;
            } else if (tick >= due - 3) {
                body.hold(tick, tick, blow, null, 6);
            }
        };
    }

    /** The same until a tick at which something else happens. */
    private static Doing until(int end, Doing doing, Doing after) {
        return (tick, body) -> (tick < end ? doing : after).at(tick, body);
    }

    private static void calm(Kind kind, String what, int ticks, Doing doing, Limits limits) {
        calm(kind, kind, 0, what, ticks, doing, limits);
    }

    private static void calm(
            Kind kind, Kind next, int from, String what, int ticks, Doing doing, Limits limits) {
        BodyMotion body = new BodyMotion();
        body.use(0, kind.set);
        List<OwnView> views = new ArrayList<>();
        for (int tick = 1; tick < ticks; tick++) {
            doing.at(tick, body);
            body.tick(tick, false);
            for (int i = 0; i < 3; i++) {
                double[] pose = body.at(tick + i * FRAME);
                if (tick >= from) {
                    views.add(OwnView.of(pose, 1, next.reach, next.holding, false));
                }
            }
        }
        for (int i = 2; i < views.size(); i++) {
            String when =
                    kind.name
                            + ", "
                            + what
                            + ", at %.1f: ".formatted(Math.max(1, from) + i * FRAME);
            OwnView a = views.get(i - 2);
            OwnView b = views.get(i - 1);
            OwnView c = views.get(i);
            calm(a.main(), b.main(), c.main(), limits, when);
            if (c.other() != null) {
                calm(a.other(), b.other(), c.other(), limits, when + "other hand, ");
            }
        }
    }

    private static void calm(
            OwnView.Held a, OwnView.Held b, OwnView.Held c, Limits limits, String when) {
        if (!seen(c.arm())) {
            return;
        }
        Vector3f was = b.arm().forearm();
        Vector3f is = c.arm().forearm();
        double turn = degrees(was, is);
        double alone = turn - degrees(b.blade(), c.blade());
        Vector3f before = new Vector3f(was).sub(a.arm().forearm());
        double sudden = Math.toDegrees(new Vector3f(is).sub(was).distance(before)) / FRAME;
        Vector3f thumb = Weapon.square(b.blade(), was);
        Vector3f carried = new Quaternionf().rotationTo(was, is).transform(thumb);
        double spin = degrees(carried, Weapon.square(c.blade(), is));
        assertTrue(turn < limits.turn, when + "turns by " + turn);
        assertTrue(alone < limits.alone, when + "turns by " + alone + " more than the weapon");
        assertTrue(sudden < limits.sudden, when + "changes its turning by " + sudden);
        assertTrue(spin < limits.spin, when + "spins by " + spin);
        for (OwnArm.Quad quad : c.arm().quads()) {
            for (Vector3f corner : quad.corners()) {
                // The arm goes on behind the shoulder, out of sight.
                boolean end = corner.distance(c.arm().fist()) > 1.3;
                assertTrue(!end || !inSight(corner), when + "the arm's end is in sight");
            }
        }
    }

    private static double degrees(Vector3f a, Vector3f b) {
        return Math.toDegrees(a.angle(b)) / FRAME;
    }

    /** Whether more than a corner of it is in the picture. */
    private static boolean seen(OwnArm arm) {
        int in = 0;
        for (int i = 0; i < 10; i++) {
            in += inSight(new Vector3f(arm.fist()).fma(-0.1F * i, arm.forearm())) ? 1 : 0;
        }
        return in > 1;
    }

    private static boolean inSight(Vector3f at) {
        return at.z < -0.05 && Math.abs(at.x) < -WIDE * at.z && Math.abs(at.y) < -HIGH * at.z;
    }

    @Test
    void itIsCalmInEveryCombo() throws Exception {
        for (Kind kind : kinds()) {
            for (int late = 0; late < 14; late++) {
                String what = "clicks " + late + " late";
                calm(kind, what, 140, combo(kind, 7, late), late == 0 ? PLANNED : BROKEN);
            }
            for (int blows = 1; blows <= kind.combo.length; blows++) {
                calm(kind, blows + " blows", 160, combo(kind, blows, 0), PLANNED);
            }
        }
    }

    @Test
    void itIsCalmWhenAComboIsBrokenOff() throws Exception {
        for (Kind kind : kinds()) {
            for (int end = 10; end < 14 + 2 * kind.combo[0].length(); end++) {
                Doing roll = (tick, body) -> body.stop(tick);
                calm(
                        kind,
                        "a roll at " + end,
                        end + 30,
                        until(end, combo(kind, 2, 0), roll),
                        BROKEN);
            }
            // No block goes up while a blow lasts, but one does while the key is down for the next.
            for (int end = 8; end < 24; end++) {
                int over = (int) Math.ceil(10 + 2 * kind.combo[0].length());
                int at = end < 10 ? end : over + end - 10;
                Doing block = (tick, body) -> body.block(tick, tick < at + 10);
                calm(
                        kind,
                        "a block at " + at,
                        at + 30,
                        until(at, combo(kind, 2, 0), block),
                        BROKEN);
            }
        }
    }

    @Test
    void itIsCalmInALongCombo() throws Exception {
        for (Kind kind : colossi()) {
            for (int late = 0; late < 14; late++) {
                String what = "clicks " + late + " late";
                calm(kind, what, 280, combo(kind, 7, late), late == 0 ? PLANNED : BROKEN);
            }
            for (int blows = 1; blows <= kind.combo.length; blows++) {
                calm(kind, blows + " blows", 190, combo(kind, blows, 0), PLANNED);
            }
        }
    }

    @Test
    void itIsCalmWhenALongComboIsBrokenOff() throws Exception {
        for (Kind kind : colossi()) {
            // They differ in the last attack only.
            int first = kind.name.endsWith("forward") ? 0 : kind.combo.length - 1;
            double start = 10;
            for (int n = 0; n < kind.combo.length; n++) {
                double over = start + kind.combo[n].length();
                for (int end = (int) start; n >= first && end < over + 14; end++) {
                    int at = end;
                    Doing blows = combo(kind, n + 1, 0);
                    Doing roll = (tick, body) -> body.stop(tick);
                    calm(kind, "a roll at " + at, at + 30, until(at, blows, roll), BROKEN);
                    if (at < over) {
                        continue;
                    }
                    Doing block = (tick, body) -> body.block(tick, tick < at + 10);
                    blows = combo(kind, n + 1, 0);
                    calm(kind, "a block at " + at, at + 30, until(at, blows, block), BROKEN);
                }
                start = over;
            }
        }
    }

    @Test
    void itIsCalmInAHeldAttack() throws Exception {
        for (Kind kind : all()) {
            for (int hold = 3; hold <= kind.holdTicks; hold++) {
                int end = 10 + hold;
                boolean whole = hold == kind.holdTicks;
                Blow blow = whole ? kind.heavy : kind.blow(0);
                Doing doing =
                        (tick, body) -> {
                            if (tick >= 10 && tick < end) {
                                body.hold(tick, 10, kind.blow(0), kind.heavy, kind.holdTicks);
                            } else if (tick == end) {
                                body.swing(tick, blow, whole ? null : kind.blow(1));
                            }
                        };
                calm(kind, "held for " + hold, 110, doing, whole ? PLANNED : BROKEN);
            }
        }
    }

    @Test
    void itIsCalmAsAnotherWeaponIsTaken() throws Exception {
        for (Kind kind : all()) {
            for (Kind next : all()) {
                for (int end = 10; end < 14 + kind.combo[0].length(); end++) {
                    int at = end;
                    Doing takes = (tick, body) -> body.use(tick, next.set);
                    // Until the next one comes up from below, the game lowers the last.
                    String what = "takes the " + next.name + " at " + at;
                    Doing doing = until(at, combo(kind, 1, 0), takes);
                    calm(kind, next, at + 3, what, at + 30, doing, BROKEN);
                }
            }
        }
    }
}
