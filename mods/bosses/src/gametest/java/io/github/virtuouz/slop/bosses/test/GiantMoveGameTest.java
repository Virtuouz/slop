package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantLens;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantNumbers;
import io.github.virtuouz.slop.bosses.giant.GiantReach;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** The giant's moves by themselves, without a world: they are worked out alike everywhere. */
public final class GiantMoveGameTest implements FabricGameTest {
    // As the game builds the towers of the End: ten in a ring, at most this broad and high.
    private static final double RING = 42;
    private static final double TOWER = 5;
    private static final double TOP = 45;
    private static final double WALK = 4.317 / 20;
    private static final double ISLAND = 90;
    private static final int REACTION = 10;
    private static final int DELAY = 3;
    private static final int NEVER = Integer.MAX_VALUE;

    private static GiantMotion begin(GiantMove move, int side) {
        GiantMotion before = move == GiantMove.RISE ? GiantMotion.below() : GiantMotion.resting();
        return before.then(move, side, GiantNumbers.get().lengths(move), 0);
    }

    private static int length(GiantMotion motion) {
        return motion.ends().length == 0 ? 400 : (int) motion.ends()[motion.ends().length - 1];
    }

    private static GiantBody body(GiantMotion motion, float age) {
        return new GiantBody(GiantMoves.at(motion.later(age - motion.age()), 0));
    }

    /** Her arms go over and beside the towers, never through one. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void herArmsMissTheTowers(GameTestHelper helper) {
        for (GiantMove move : GiantMove.values()) {
            for (int side = 0; side < 2; side++) {
                GiantMotion motion = begin(move, side);
                for (int age = 0; age <= length(motion); age++) {
                    GiantBody body = body(motion, age);
                    for (int arm = 0; arm < 2; arm++) {
                        for (GiantReach.Length length : GiantReach.arm(body, arm)) {
                            String what = move + " " + side + " at " + age + ": " + length.name();
                            helper.assertTrue(missesTowers(length), what + " is in a tower");
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    private static boolean missesTowers(GiantReach.Length length) {
        return missesTowers(length, RING);
    }

    /**
     * @param stand only the towers this near to the middle, from east to west, still stand
     */
    private static boolean missesTowers(GiantReach.Length length, double stand) {
        for (int i = 0; i <= 32; i++) {
            Vector3f at = length.from().lerp(length.to(), i / 32F, new Vector3f());
            for (int tower = 0; tower < 10; tower++) {
                double turn = Math.PI * tower / 5;
                if (Math.abs(RING * Math.cos(turn)) > stand) {
                    continue;
                }
                double x = at.x - RING * Math.cos(turn);
                double z = at.z - RING * Math.sin(turn);
                double across = Math.max(0, Math.hypot(x, z) - TOWER);
                if (Math.hypot(across, Math.max(0, at.y - TOP)) < length.thick()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whoever stands in her fingers' way can walk out of it in time, wherever that is. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void theSweepCanBeWalkedAwayFrom(GameTestHelper helper) {
        for (int side = 0; side < 2; side++) {
            GiantMotion motion = begin(GiantMove.SWEEP, side);
            int from = (int) motion.begins(GiantMove.SWEEP.part("sweep"));
            int to = (int) motion.begins(GiantMove.SWEEP.part("back"));
            List<GiantBody> bodies = new ArrayList<>();
            for (int age = from; age < to; age++) {
                bodies.add(body(motion, age));
            }
            int arm = side;
            allCanWalkAway(
                    helper,
                    side,
                    one -> {
                        for (int i = 0; i < bodies.size(); i++) {
                            if (GiantReach.rakes(bodies.get(i), arm, one)) {
                                return from + i;
                            }
                        }
                        return NEVER;
                    });
        }
        helper.succeed();
    }

    /** The same for her fist and the whole length of her arm. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void theFistCanBeWalkedAwayFrom(GameTestHelper helper) {
        for (GiantMove move : List.of(GiantMove.SLAM, GiantMove.SHATTER)) {
            for (int side = 0; side < 2; side++) {
                GiantMotion motion = begin(move, side);
                int blow = (int) motion.begins(move.part("lie"));
                helper.assertTrue(blow >= 60, "Announced for only " + blow + " ticks");
                List<GiantReach.Length> arm = GiantReach.arm(body(motion, blow), side);
                allCanWalkAway(helper, side, one -> GiantReach.crushes(arm, one) ? blow : NEVER);
            }
        }
        helper.succeed();
    }

    /** They fall as one, and nothing of the blow reaches what is left of the island. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void bothFistsLandAtOnce(GameTestHelper helper) {
        GiantMotion motion = begin(GiantMove.SHATTER, 0);
        int fall = (int) motion.begins(GiantMove.SHATTER.part("fall"));
        int blow = (int) motion.warnsUntil();
        for (int age = fall; age <= blow; age++) {
            GiantBody body = body(motion, age);
            Vector3f right = body.wrist[0];
            Vector3f left = body.wrist[1];
            helper.assertTrue(
                    Math.abs(right.x + left.x) < 1.5
                            && Math.abs(right.y - left.y) < 1.5
                            && Math.abs(right.z - left.z) < 1.5,
                    "Apart at " + age + ": " + right + " and " + left);
            helper.assertTrue(body.fist(0) > 0.99F && body.fist(1) > 0.99F, "Open at " + age);
        }
        GiantBody down = body(motion, blow);
        double shock = GiantNumbers.get().shock().reach();
        for (int x = -26; x <= 26; x++) {
            for (int z = -90; z <= 90; z++) {
                for (int arm = 0; arm < 2; arm++) {
                    helper.assertTrue(
                            !GiantReach.shakes(GiantReach.arm(down, arm), standing(x, z), shock),
                            "The middle isn't safe at " + x + ", " + z);
                }
            }
        }
        helper.succeed();
    }

    /** Once the sides are gone, her fingers lie on what is left, clear of the towers there. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void herHandsRestWithinReach(GameTestHelper helper) {
        GiantMotion motion =
                GiantMotion.resting().then(GiantMove.IDLE, 0, new int[0], new float[2], true);
        for (int age = 60; age < 1200; age++) {
            GiantBody body = body(motion, age);
            for (int arm = 0; arm < 2; arm++) {
                GiantReach.Length fingers = GiantReach.arm(body, arm).getLast();
                float out = Math.abs(fingers.to().x);
                // The island is lower in the west.
                int ground = arm == 0 ? 0 : -3;
                helper.assertTrue(
                        out > 10 && out < 28 && Math.abs(fingers.to().y - ground) < 8,
                        "Her fingers end at " + fingers.to());
                for (GiantReach.Length length : GiantReach.arm(body, arm)) {
                    helper.assertTrue(missesTowers(length, 20), length.name() + " is in a tower");
                }
            }
        }
        helper.succeed();
    }

    /**
     * Somebody who only walks, takes half a second to understand and plays with a delay of 150 ms
     * gets out of danger from every place on this side. The other side may be gone, and out toward
     * the edge doesn't count.
     *
     * @param struck when a box is hit, in ticks of the move
     */
    private static void allCanWalkAway(
            GameTestHelper helper, int side, ToIntFunction<AABB> struck) {
        int size = (int) ISLAND;
        int[][] when = new int[size + 1][2 * size + 1];
        int places = 0;
        for (int x = 0; x <= size; x++) {
            for (int z = -size; z <= size; z++) {
                when[x][z + size] = struck.applyAsInt(standing(side == 0 ? x : -x, z));
                places += when[x][z + size] == NEVER ? 0 : 1;
            }
        }
        helper.assertTrue(places > 200, "She strikes only " + places + " places");
        for (int x = 0; x <= size; x++) {
            for (int z = -size; z <= size; z++) {
                int hit = when[x][z + size];
                if (hit == NEVER || Math.hypot(x, z) >= ISLAND) {
                    continue;
                }
                double away = nearestSafe(when, x, z);
                double needed = away / WALK + REACTION + DELAY;
                helper.assertTrue(
                        needed <= hit,
                        "From %d, %d it is %.1f blocks to safety: %.0f ticks, hit at %d"
                                .formatted(x, z, away, needed, hit));
            }
        }
    }

    private static double nearestSafe(int[][] when, int x, int z) {
        double best = Double.MAX_VALUE;
        for (int toX = 0; toX <= x; toX++) {
            for (int toZ = -(int) ISLAND; toZ <= ISLAND; toZ++) {
                double away = Math.hypot(toX - x, toZ - z);
                if (away < best
                        && when[toX][toZ + (int) ISLAND] == NEVER
                        && Math.hypot(toX, toZ) < ISLAND - 5
                        && !inTower(toX, toZ)) {
                    best = away;
                }
            }
        }
        return best;
    }

    private static boolean inTower(double x, double z) {
        for (int tower = 0; tower < 10; tower++) {
            double turn = Math.PI * tower / 5;
            if (Math.hypot(x - RING * Math.cos(turn), z - RING * Math.sin(turn)) < TOWER + 1) {
                return true;
            }
        }
        return false;
    }

    private static AABB standing(double x, double z) {
        return new AABB(x - 0.3, 0, z - 0.3, x + 0.3, 1.8, z + 0.3);
    }

    /** A game asks before the first tick of a move, too, and she must not strike unannounced. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void onlyBlowsAreMarked(GameTestHelper helper) {
        for (GiantMove move : GiantMove.values()) {
            boolean strikes = move.slams() || move == GiantMove.SWEEP;
            for (int age = -2; age <= 400; age++) {
                GiantMotion motion = begin(move, 0).later(age);
                helper.assertTrue(motion.warnsUntil() > 0 == strikes, move + " at " + age);
            }
        }
        helper.succeed();
    }

    /** Out of any moment of any move, another begins without a jerk. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void movesFlowIntoEachOther(GameTestHelper helper) {
        Random random = new Random(402);
        GiantMove[] moves = GiantMove.values();
        for (int i = 0; i < 400; i++) {
            GiantMotion first = begin(moves[random.nextInt(moves.length)], random.nextInt(2));
            first = first.later(random.nextInt(length(first)));
            GiantMove move = moves[random.nextInt(moves.length)];
            int[] lengths = GiantNumbers.get().lengths(move);
            GiantMotion next = first.then(move, random.nextInt(2), lengths, 0);
            GiantBody a = new GiantBody(GiantMoves.at(first, 0));
            GiantBody b = new GiantBody(GiantMoves.at(next, 0));
            for (int arm = 0; arm < 2; arm++) {
                float jump = a.wrist[arm].distance(b.wrist[arm]);
                float turn = Math.abs(a.hand[arm].dot(b.hand[arm]));
                String what = first.move() + " at " + first.age() + " into " + move;
                helper.assertTrue(jump < 0.05F, what + ": the hand jumps by " + jump);
                helper.assertTrue(turn > 0.9999F, what + ": the hand turns at once");
            }
        }
        helper.succeed();
    }

    /** Her elbows and wrists stay where her arms are long enough for them. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void herArmsKeepTheirLength(GameTestHelper helper) {
        for (GiantMove move : GiantMove.values()) {
            GiantMotion motion = begin(move, 0);
            for (int age = 0; age <= length(motion); age++) {
                GiantBody body = body(motion, age);
                for (int arm = 0; arm < 2; arm++) {
                    float upper = body.shoulder[arm].distance(body.elbow[arm]);
                    float fore = body.elbow[arm].distance(body.wrist[arm]);
                    helper.assertTrue(
                            Math.abs(upper - GiantBody.UPPER) < 0.1F
                                    && Math.abs(fore - GiantBody.FORE) < 0.1F,
                            move + " at " + age + ": " + upper + " and " + fore);
                }
            }
        }
        helper.succeed();
    }

    /** Check the actual joint frames, including the arm that takes her weight. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void herElbowsHingeAndHerWristsFollow(GameTestHelper helper) {
        for (GiantMove move : GiantMove.values()) {
            for (int side = 0; side < 2; side++) {
                GiantMotion motion = begin(move, side);
                for (float age = 0; age <= length(motion); age += 0.5F) {
                    GiantBody pose = body(motion, age);
                    for (int arm = 0; arm < 2; arm++) {
                        Vector3f fore =
                                pose.wrist[arm].sub(pose.elbow[arm], new Vector3f()).normalize();
                        Vector3f palm = pose.hand[arm].transform(new Vector3f(0, -1, 0));
                        double wrist = Math.toDegrees(fore.angle(palm));
                        pose.upper[arm].transformInverse(fore);
                        double elbow = Math.toDegrees(Math.atan2(-fore.z, -fore.y));
                        String what = move + " " + side + " at " + age + " arm " + arm;
                        helper.assertTrue(
                                Math.abs(fore.x) < 0.001 && elbow >= 10 && elbow <= 145,
                                what + " elbow " + elbow);
                        helper.assertTrue(wrist <= 60.01, what + " wrist " + wrist);
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Change of velocity, including a change of direction, in blocks per tick squared. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void sheDoesNotJoltBetweenTicks(GameTestHelper helper) {
        for (GiantMove move : GiantMove.values()) {
            for (int side = 0; side < 2; side++) {
                checkSpeed(helper, begin(move, side));
                if (move == GiantMove.IDLE) {
                    checkSpeed(helper, begin(move, side).hit());
                }
                if (move.slams() || move == GiantMove.SWEEP) {
                    for (int floor : new int[] {-14, 14}) {
                        checkSpeed(
                                helper,
                                GiantMotion.resting()
                                        .then(move, side, GiantNumbers.get().lengths(move), floor));
                    }
                }
            }
        }
        helper.succeed();
    }

    private static void checkSpeed(GameTestHelper helper, GiantMotion motion) {
        GiantBody before = body(motion, 0);
        GiantBody now = body(motion, 1);
        for (int age = 1; age < length(motion); age++) {
            GiantBody next = body(motion, age + 1);
            boolean falling =
                    motion.move().slams()
                            && age >= motion.begins(motion.move().part("fall"))
                            && age <= motion.warnsUntil();
            String what = motion.move() + " " + motion.side() + " at " + age;
            checkChange(helper, what + " head", head(before), head(now), head(next), 3.5F);
            for (int arm = 0; arm < 2; arm++) {
                float limit = falling && motion.strikes(arm) ? 10 : 2.5F;
                checkChange(
                        helper,
                        what + " shoulder",
                        before.shoulder[arm],
                        now.shoulder[arm],
                        next.shoulder[arm],
                        2.5F);
                checkChange(
                        helper,
                        what + " elbow",
                        before.elbow[arm],
                        now.elbow[arm],
                        next.elbow[arm],
                        limit);
                checkChange(
                        helper,
                        what + " wrist",
                        before.wrist[arm],
                        now.wrist[arm],
                        next.wrist[arm],
                        limit);
                checkChange(
                        helper,
                        what + " knuckles",
                        before.onHand(arm, 0, GiantBody.PALM, 0),
                        now.onHand(arm, 0, GiantBody.PALM, 0),
                        next.onHand(arm, 0, GiantBody.PALM, 0),
                        limit);
            }
            before = now;
            now = next;
        }
    }

    private static Vector3f head(GiantBody pose) {
        return pose.head.transformPosition(new Vector3f(0, 20, -14));
    }

    private static void checkChange(
            GameTestHelper helper,
            String what,
            Vector3f before,
            Vector3f now,
            Vector3f next,
            float limit) {
        Vector3f incoming = now.sub(before, new Vector3f());
        Vector3f outgoing = next.sub(now, new Vector3f());
        float change = incoming.distance(outgoing);
        helper.assertTrue(change <= limit, what + " changes velocity by " + change);
    }

    /** Compare with the same breath so that swaying at rest can't pass for a wind-up. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void sheLooksBeforeLiftingHerArm(GameTestHelper helper) {
        for (GiantMove move : List.of(GiantMove.RAISE, GiantMove.SLAM, GiantMove.SWEEP)) {
            for (int side = 0; side < 2; side++) {
                GiantMotion motion = begin(move, side);
                float length = motion.ends()[0];
                float way = side == 0 ? 1 : -1;
                String what = move + " " + side;
                GiantMotion idle = GiantMotion.resting();
                GiantBody turn = body(motion, length * 0.17F);
                GiantBody still = body(idle, length * 0.17F);
                helper.assertTrue(
                        (still.stance.twist() - turn.stance.twist()) * way > 6
                                && (still.stance.turn() - turn.stance.turn()) * way > 8,
                        what + " hasn't sighted the strip");
                helper.assertTrue(
                        turn.wrist[side].distance(still.wrist[side]) < 0.1F
                                && turn.elbow[side].distance(still.elbow[side]) < 7,
                        what + " arm already moving");
                GiantBody lift = body(motion, length * 0.6F);
                helper.assertTrue(
                        lift.wrist[side].y > turn.wrist[side].y + 25
                                && lift.wrist[1 - side].distance(turn.wrist[1 - side]) > 4,
                        what + " missing lift or counterbalance");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void aClosedFistFallsAndTheFingersDrag(GameTestHelper helper) {
        for (int side = 0; side < 2; side++) {
            GiantMotion slam = begin(GiantMove.SLAM, side);
            GiantMotion sweep = begin(GiantMove.SWEEP, side);
            int fall = (int) slam.begins(GiantMove.SLAM.part("fall"));
            int rake = (int) sweep.begins(GiantMove.SWEEP.part("sweep"));
            helper.assertTrue(slam.warnsUntil() == 126 && rake == 126, "The warnings changed");
            for (int age = fall - 20; age <= slam.warnsUntil(); age++) {
                helper.assertTrue(body(slam, age).fist(side) > 0.99F, "Open at " + age);
            }
            float last = Float.NEGATIVE_INFINITY;
            int low = 0;
            for (int age = rake; age < sweep.warnsUntil(); age++) {
                GiantReach.Length fingers = GiantReach.arm(body(sweep, age), side).getLast();
                Vector3f tip = fingers.to();
                if (tip.y <= 2) {
                    helper.assertTrue(tip.z > last, "Fingers reverse at " + age);
                    last = tip.z;
                    low++;
                }
            }
            helper.assertTrue(low >= 30 && last > 60, "She lifts before raking the strip");
        }
        helper.succeed();
    }

    /** What is near has the very depth the game gives it, and what is far lies behind that. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void sheHasTheDepthOfTheGround(GameTestHelper helper) {
        Random random = new Random(16);
        for (int chunks : new int[] {2, 6, 12, 16, 32}) {
            for (int i = 0; i < 40; i++) {
                // The game's own view, with the bobbing of a walk.
                Matrix4f view =
                        new Matrix4f()
                                .setPerspective(
                                        (float) Math.toRadians(30 + random.nextInt(80)),
                                        1.6F,
                                        0.05F,
                                        chunks * 16 * 4F);
                view.translate(random.nextFloat() * 0.1F, random.nextFloat() * 0.1F, 0)
                        .rotateZ(random.nextFloat() * 0.05F)
                        .rotateX(random.nextFloat() * 0.05F);
                GiantLens lens = GiantLens.of(view);
                helper.assertTrue(lens != null, "No lens for the game's view");
                float before = 0;
                for (float away = 1; away < 2300; away *= 1.07F) {
                    Vector4f at = new Vector4f(away * 0.1F, away * -0.2F, -away, 1);
                    Vector4f usual = view.transform(at, new Vector4f());
                    boolean far = usual.w > lens.split();
                    Vector4f own = lens.slice(far).transform(at, new Vector4f());
                    helper.assertTrue(
                            Math.abs(own.x / own.w - usual.x / usual.w) < 1e-4,
                            "It is elsewhere in the picture");
                    float depth = (own.z / own.w + 1) / 2;
                    helper.assertTrue(depth >= -1e-4 && depth <= 1.0001, "Cut off at " + away);
                    depth = far ? lens.depth() + depth * (1 - lens.depth()) : depth * lens.depth();
                    if (!far) {
                        float game = (usual.z / usual.w + 1) / 2;
                        helper.assertTrue(
                                Math.abs(depth - game) < 3e-6,
                                "At " + away + " of " + chunks + " chunks: " + depth + ", " + game);
                    }
                    helper.assertTrue(depth >= before - 1e-7, "Farther is nearer at " + away);
                    before = depth;
                }
            }
        }
        helper.assertTrue(GiantLens.of(new Matrix4f().ortho(0, 1, 0, 1, 0, 1)) == null, "Flat");
        helper.succeed();
    }

    /** A game that is out of step gets into it within two seconds, and never goes back. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void aGameGetsIntoStep(GameTestHelper helper) {
        for (float behind : new float[] {-19, -6, -1, 0.5F, 7, 19}) {
            float left = behind;
            for (int tick = 0; tick < 50; tick++) {
                float pace = GiantMotion.pace(left);
                helper.assertTrue(pace >= 0.5F && pace <= 1.5F, "Pace " + pace);
                left -= pace - 1;
            }
            helper.assertTrue(Math.abs(left) < 0.2F, behind + " leaves " + left);
        }
        helper.succeed();
    }
}
