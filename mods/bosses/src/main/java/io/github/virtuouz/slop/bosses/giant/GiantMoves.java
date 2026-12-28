package io.github.virtuouz.slop.bosses.giant;

import static io.github.virtuouz.slop.bosses.giant.GiantStance.GONE;
import static io.github.virtuouz.slop.bosses.giant.GiantStance.LIDS;
import static io.github.virtuouz.slop.bosses.giant.GiantStance.LIFE;
import static io.github.virtuouz.slop.bosses.giant.GiantStance.LIGHT;
import static io.github.virtuouz.slop.bosses.giant.GiantStance.RAYS;
import static io.github.virtuouz.slop.bosses.giant.GiantStance.RISE;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * The stances of her moves, and where she is between two of them. Only numbers go in, and the same
 * ones give the same stance on the server and in every player's game.
 */
public final class GiantMoves {
    /** Where the fist and the fingers come down: this far east or west of the middle. */
    public static final float STRIP = 66;

    public static final float FIST_Z = -46;

    /** The middle of the fist as it lies: from the wrist on, and its palm looks to the middle. */
    public static final float FIST_MIDDLE_X = STRIP - 9;

    public static final float FIST_MIDDLE_Z = FIST_Z - 14;
    public static final float FIST_UP = 12;
    public static final float RAKE_FROM = -26;
    public static final float RAKE_TO = 92;
    private static final float RAKE_UP = 45;
    // Out of a move she comes to rest in this time.
    static final int SETTLE = 50;
    private static final int HURT = 18;

    private GiantMoves() {}

    /**
     * A stance and when she is in it.
     *
     * @param still she stops in it, and doesn't pass through
     * @param via she falls into it, ever faster, in a curve toward this one
     */
    private record Key(float at, GiantStance stance, boolean still, @Nullable GiantStance via) {}

    /** Her stance at a moment, with her breath and what a hit does to her. */
    public static GiantStance at(GiantMotion motion, float partialTick) {
        float age = Math.max(0, motion.age() + partialTick);
        float clock = motion.clock() + partialTick;
        GiantStance s = track(motion, age).copy();
        float life = s.v[LIFE];
        s.v[RISE] += life * 2.6F * sin(clock, 160, 0.25F);
        s.v[GiantStance.LEAN] += life * 1.3F * sin(clock, 160, 0);
        s.v[GiantStance.SIDE] += life * 1.1F * sin(clock, 290, 0.3F);
        s.v[GiantStance.TWIST] += life * 1.6F * sin(clock, 370, 0.1F);
        s.v[GiantStance.LOOK] += life * 1.6F * sin(clock, 160, 0.82F);
        s.v[GiantStance.TURN] += life * 4F * sin(clock, 430, 0.5F);
        s.v[GiantStance.TILT] += life * 2.4F * sin(clock, 290, 0.6F);
        for (int arm = 0; arm < 2; arm++) {
            int at = GiantStance.arm(arm, GiantStance.WRIST);
            float late = 0.2F + arm * 0.37F;
            s.v[at] += life * 2 * sin(clock, 230, late);
            s.v[at + 1] += life * 3.4F * sin(clock, 160, 0.8F + arm * 0.12F);
            s.v[at + 2] += life * 3 * sin(clock, 210, late);
            s.v[GiantStance.arm(arm, GiantStance.CURL)] += life * 0.16F * sin(clock, 190, late);
        }
        // A blink every few breaths.
        float blink = clock % 137;
        if (blink < 9 && life > 0) {
            float shut = 1 - Math.abs(blink - 4.5F) / 4.5F;
            s.v[LIDS] = Math.max(s.v[LIDS], Math.min(1, shut * 1.8F) * life);
        }
        float hurt = motion.hurtAge() + partialTick;
        if (motion.hurtAge() >= 0 && hurt >= 0 && hurt < HURT) {
            // The shoulder takes the hit. Don't displace a blow that is already marked.
            life = Math.max(0, life);
            float side = motion.side() == 0 ? 1 : -1;
            float hit = pulse(hurt, 5, HURT);
            float flinch = pulse(hurt - 2, 5, HURT - 2);
            s.v[GiantStance.LEAN] -= 4 * hit * life;
            s.v[GiantStance.TWIST] += 5 * side * hit * life;
            s.v[GiantStance.LOOK] -= 10 * flinch;
            s.v[GiantStance.TILT] += 7 * side * flinch;
            s.v[RAYS] += 0.12F * flinch;
            s.v[LIDS] = Math.max(s.v[LIDS], 0.95F * hit);
            for (int arm = 0; arm < 2; arm++) {
                float back = life * pulse(hurt - 3 - arm, 6, HURT - 3 - arm);
                s.v[GiantStance.arm(arm, GiantStance.WRIST) + 1] += 6 * back;
                s.v[GiantStance.arm(arm, GiantStance.CURL)] += 0.4F * back;
            }
        }
        return s;
    }

    private static float pulse(float age, float peak, float end) {
        float t = Math.clamp(age < peak ? age / peak : (end - age) / (end - peak), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The same without her breath. */
    static GiantStance bare(GiantMotion motion, float partialTick) {
        return track(motion, Math.max(0, motion.age() + partialTick)).copy();
    }

    private static float sin(float clock, float period, float shift) {
        return (float) Math.sin((clock / period + shift) * 2 * Math.PI);
    }

    private static GiantStance track(GiantMotion motion, float age) {
        List<Key> keys = keys(motion);
        int next = 1;
        while (next < keys.size() && age >= keys.get(next).at) {
            next++;
        }
        if (next == keys.size()) {
            return keys.getLast().stance;
        }
        Key a = keys.get(next - 1);
        Key b = keys.get(next);
        float length = b.at - a.at;
        float t = (age - a.at) / length;
        float[] from = a.stance.v;
        float[] to = b.stance.v;
        float[] out = new float[GiantStance.SIZE];
        if (b.via != null) {
            // Gather speed until just before contact, then arrest it over the last few ticks.
            float f = t * t * (1 + 2 * t * (1 - t));
            for (int i = 0; i < out.length; i++) {
                float p = from[i] + (b.via.v[i] - from[i]) * f;
                float q = b.via.v[i] + (to[i] - b.via.v[i]) * f;
                out[i] = p + (q - p) * f;
            }
            return new GiantStance(out);
        }
        float[] start = next == 1 ? motion.speed() : speed(keys, next - 1);
        float[] end = speed(keys, next);
        float t2 = t * t;
        float t3 = t2 * t;
        for (int i = 0; i < out.length; i++) {
            float u = start == null ? 0 : start[i] * length;
            float w = end == null ? 0 : end[i] * length;
            out[i] =
                    (2 * t3 - 3 * t2 + 1) * from[i]
                            + (t3 - 2 * t2 + t) * u
                            + (3 * t2 - 2 * t3) * to[i]
                            + (t3 - t2) * w;
        }
        return new GiantStance(out);
    }

    /** How fast she passes through a stance, or null if she stops in it. */
    @Nullable
    private static float[] speed(List<Key> keys, int at) {
        Key key = keys.get(at);
        if (key.still || at + 1 >= keys.size() || keys.get(at + 1).via != null) {
            return null;
        }
        Key before = keys.get(at - 1);
        Key after = keys.get(at + 1);
        float[] speed = new float[GiantStance.SIZE];
        for (int i = 0; i < speed.length; i++) {
            speed[i] = (after.stance.v[i] - before.stance.v[i]) / (after.at - before.at);
        }
        return speed;
    }

    private static List<Key> keys(GiantMotion motion) {
        List<Key> keys = new ArrayList<>();
        keys.add(new Key(0, new GiantStance(motion.from()), false, null));
        int s = motion.side();

        // Toward the side of the arm that moves, for what turns to the east or the west.
        float way = s == 0 ? 1 : -1;
        float floor = motion.floors()[s];
        GiantStance rest = motion.narrow() ? GiantStance.narrow() : GiantStance.idle();
        float[] end = motion.ends();
        switch (motion.move()) {
            case IDLE ->
                    pass(keys, SETTLE, rest.copy().head(motion.pitch(), motion.yaw(), 0), true);
            case RISE -> rise(keys, end);
            case RAISE, SLAM -> {
                gather(keys, end, s, way);
                if (motion.move() == GiantMove.SLAM) {
                    slam(keys, end, s, way, floor, rest);
                } else {
                    pass(
                            keys,
                            end[1] + (end[2] - end[1]) * 0.46F,
                            GiantStance.idle()
                                    .body(10, 3 * way, 4 * way)
                                    .head(15, -16 * way, 4 * way)
                                    .hand(s, 124, 60, 30, 1.3F)
                                    .points(s, -0.22F, 0.08F, -1, -0.7F, -0.7F, 0)
                                    .hand(1 - s, 87, 24, 62, 0.67F),
                            false);
                    pass(keys, end[2], rest, true);
                }
            }
            case SHATTER -> shatter(keys, end, motion.floors(), rest);
            case SWEEP -> sweep(keys, end, s, way, floor, rest);
            case WEAK -> weak(keys, end, s, way, floor, rest);
            case DEATH -> death(keys, end, s, way);
        }
        for (int i = 1; i < keys.size(); i++) {
            GiantStance before = keys.get(i - 1).stance;
            if (keys.get(i).via != null) {
                keys.get(i).via.nearTo(before);
            }
            keys.get(i).stance.nearTo(before);
        }
        return keys;
    }

    private static void pass(List<Key> keys, float at, GiantStance stance, boolean still) {
        keys.add(new Key(at, stance.copy(), still, null));
    }

    /** Turn and sight the strip while the fingertips still rest on the rim. */
    private static GiantStance lead(List<Key> keys, float length, int s, float way) {
        GiantStance first = keys.getFirst().stance;
        GiantStance turn =
                GiantStance.idle().body(7, -8 * way, -2 * way).head(16, -10 * way, -3 * way);
        // Lead with the shoulders even when she was looking the other way.
        GiantStance start = first.copy();
        for (int i = GiantStance.LEAN; i <= GiantStance.TILT; i++) {
            float part = i < GiantStance.LOOK ? 0.42F : 0.22F;
            start.v[i] += (turn.v[i] - start.v[i]) * part;
        }
        pass(keys, length * 0.08F, start, false);
        pass(keys, length * 0.17F, turn, false);
        GiantStance brace =
                turn.copy()
                        .set(LIFE, 0.4F)
                        .set(RISE, 3)
                        .body(8, -13 * way, -5 * way)
                        .head(15, -6 * way, -5 * way)
                        .elbow(s, 1, -0.09F, 0.17F)
                        .hand(1 - s, 84, 25, 56, 0.72F)
                        .elbow(1 - s, 1, -0.15F, 0);
        pass(keys, length * 0.32F, brace, false);
        return brace;
    }

    private static void gather(List<Key> keys, float[] end, int s, float way) {
        GiantStance brace = lead(keys, end[0], s, way);
        pass(
                keys,
                end[0] * 0.58F,
                brace.copy()
                        .set(LIFE, 0)
                        .set(RISE, 6)
                        .body(1, -16 * way, -6 * way)
                        .head(22, -3 * way, -4 * way)
                        .hand(s, 115, 56, 87, 1.25F)
                        .points(s, -0.1F, 0.06F, -1, -0.8F, -0.6F, 0)
                        .elbow(s, 1, -0.12F, 0.3F),
                false);
        GiantStance up =
                brace.copy()
                        .set(LIFE, 0)
                        .set(RISE, 10)
                        .set(RAYS, 1.15F)
                        .body(-3, -10 * way, -5 * way)
                        .head(26, -7 * way, -4 * way)
                        .hand(s, 101, 119, 58, 2)
                        .points(s, -0.25F, 0.76F, -1, -1, -0.15F, 0)
                        .elbow(s, 1, -0.18F, 0.25F)
                        .hand(1 - s, 81, 26, 43, 0.75F)
                        .points(1 - s, -0.14F, -0.08F, -1, 0, -1, 0)
                        .elbow(1 - s, 1, 0.04F, 0);
        pass(keys, end[0], up, false);
        // The fist hangs as the chest unwinds underneath it.
        pass(
                keys,
                end[0] + (end[1] - end[0]) * 0.55F,
                up.copy()
                        .set(RAYS, 1.28F)
                        .set(LIGHT, 1.12F)
                        .body(2, -6 * way, -4 * way)
                        .head(22, -11 * way, -3 * way)
                        .hand(s, 94, 128, 43, 2)
                        .hand(1 - s, 82, 26, 58, 0.75F),
                false);
        pass(
                keys,
                end[1],
                up.copy()
                        .set(RAYS, 1.24F)
                        .set(LIGHT, 1.12F)
                        .body(11, way, -way)
                        .head(11, -18 * way, 0)
                        .hand(s, 83, 119, 21, 2)
                        .points(s, -0.25F, 0.52F, -1, -1, -0.1F, 0)
                        .elbow(s, 1, 0.08F, 0.1F)
                        .hand(1 - s, 88, 21, 66, 0.9F),
                true);
    }

    private static void slam(
            List<Key> keys, float[] end, int s, float way, float floor, GiantStance rest) {
        // The pose that casts the mark. The fist and forearm both count.
        GiantStance down =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(RAYS, 1.12F)
                        .body(27, 8 * way, 3 * way)
                        .head(-6, -24 * way, 5 * way)
                        .hand(s, STRIP, FIST_UP + floor, FIST_Z, 2)
                        .points(s, -0.02F, -0.03F, -1, -1, 0, 0)
                        .elbow(s, 0.8F, 0.7F, 0)
                        .hand(1 - s, 105, 32, 82, 0.61F)
                        .elbow(1 - s, 1, 0, 0)
                        .points(1 - s, -0.48F, -0.1F, -1, -0.3F, -1, 0.1F);
        GiantStance via =
                down.copy()
                        .set(RISE, 3)
                        .body(24, 7 * way, 2 * way)
                        .head(-2, -22 * way, 1 * way)
                        .hand(s, 72, 92, -31, 2)
                        .points(s, -0.13F, 0.37F, -1, -1, 0, 0)
                        .elbow(s, 1, 0.35F, 0);
        keys.add(new Key(end[2], down, true, via));
        float lie = end[3] - end[2];
        pass(
                keys,
                end[2] + lie * 0.07F,
                down.copy()
                        .set(RISE, -3)
                        .body(29, 10 * way, 5 * way)
                        .head(1, -24 * way, 6 * way)
                        .hand(s, STRIP, FIST_UP - 2 + floor, FIST_Z, 2),
                false);
        pass(
                keys,
                end[2] + lie * 0.2F,
                down.copy()
                        .set(RISE, 2)
                        .body(25, 7 * way, 3 * way)
                        .head(-9, -22 * way, 2 * way)
                        .hand(1 - s, 96, 24, 78, 0.75F),
                false);
        pass(keys, end[3], down.copy().head(-2, -19 * way, 3 * way), true);
        pass(
                keys,
                end[3] + (end[4] - end[3]) * 0.47F,
                GiantStance.idle()
                        .body(13, -4 * way, -3 * way)
                        .head(12, -13 * way, 0)
                        .hand(s, 104, 59, 7, 1.4F)
                        .points(s, -0.22F, -0.24F, -1, -0.8F, -0.6F, 0.2F),
                false);
        pass(keys, end[4], rest, true);
    }

    /** Both arms rise like wings and hang there, then fall as one. */
    private static void shatter(List<Key> keys, float[] end, float[] floors, GiantStance rest) {
        // She bows over the island and presses down on the rim before she lets go of it.
        GiantStance press =
                GiantStance.idle()
                        .set(LIFE, 0.4F)
                        .set(RISE, -4)
                        .set(RAYS, 0.86F)
                        .body(13, -2, -1)
                        .head(27, 4, 2)
                        .hand(0, 88, 20, 64, 0.86F)
                        .hand(1, 92, 21, 56, 0.8F);
        pass(keys, end[0] * 0.2F, press, false);
        GiantStance part = press.copy().set(LIFE, 0).set(RISE, 5).set(RAYS, 1.02F);
        part.body(3, 2, 1).head(17, -3, -1);
        GiantStance up = press.copy().set(LIFE, 0).set(RISE, 15).set(RAYS, 1.22F);
        up.set(LIGHT, 1.08F).body(-7, 0, 0).head(19, 0, 0);
        GiantStance hang = up.copy().set(RISE, 19).set(RAYS, 1.4F).set(LIGHT, 1.16F);
        hang.body(-9, -2, -1).head(24, 3, 2);
        GiantStance drawn = hang.copy().set(RISE, 17).set(RAYS, 1.34F).set(LIGHT, 1.22F);
        drawn.body(-5, 2, 1).head(27, -3, -1);
        GiantStance cocked = drawn.copy().set(RISE, 14).body(9, 0, 0).head(13, 0, 0);
        GiantStance down =
                GiantStance.idle().set(LIFE, 0).set(RAYS, 1.16F).body(33, 0, 0).head(-4, 0, 0);
        GiantStance via = down.copy().set(RISE, 4).body(27, 0, 0).head(0, 0, 0);
        GiantStance sunk = down.copy().set(RISE, -4).body(35, 0, 0).head(4, 0, 0);
        GiantStance through = down.copy().set(RISE, -8).body(33, 0, 0).head(12, 0, 0);
        GiantStance back = rest.copy().set(RISE, 4).body(12, 1, 1).head(20, -2, -1);
        for (int arm = 0; arm < 2; arm++) {
            // The right one leads on the way up. They come down together.
            float late = arm == 0 ? 0 : 1;
            part.hand(arm, 122, 76 - 9 * late, 80, 1.1F)
                    .points(arm, 0.12F, -0.1F, -1, -0.6F, -0.8F, 0)
                    .elbow(arm, 1, -0.1F, 0.25F);
            up.hand(arm, 112, 128 - 5 * late, 60, 1.8F)
                    .points(arm, -0.12F, 0.7F, -1, -1, -0.15F, 0)
                    .elbow(arm, 1, -0.1F, 0.25F);
            hang.hand(arm, 104, 139 - 2 * late, 48, 2)
                    .points(arm, -0.2F, 0.78F, -1, -1, -0.15F, 0)
                    .elbow(arm, 1, -0.14F, 0.25F);
            drawn.hand(arm, 108, 136 + 2 * late, 54, 2)
                    .points(arm, -0.2F, 0.8F, -1, -1, -0.15F, 0)
                    .elbow(arm, 1, -0.16F, 0.25F);
            cocked.hand(arm, 88, 119, 21, 2)
                    .points(arm, -0.25F, 0.55F, -1, -1, -0.1F, 0)
                    .elbow(arm, 1, 0.08F, 0.1F);
            down.hand(arm, STRIP, FIST_UP + floors[arm], FIST_Z, 2)
                    .points(arm, -0.02F, -0.03F, -1, -1, 0, 0)
                    .elbow(arm, 0.8F, 0.7F, 0);
            via.hand(arm, 74, 92, -30, 2)
                    .points(arm, -0.13F, 0.37F, -1, -1, 0, 0)
                    .elbow(arm, 1, 0.35F, 0);
            sunk.hand(arm, STRIP, FIST_UP - 3 + floors[arm], FIST_Z, 2)
                    .points(arm, -0.02F, -0.03F, -1, -1, 0, 0)
                    .elbow(arm, 0.8F, 0.7F, 0);
            // The ground gives way under them.
            through.hand(arm, STRIP + 2, FIST_UP - 17 + floors[arm], FIST_Z + 5, 1.9F)
                    .points(arm, -0.02F, -0.16F, -1, -1, 0, 0)
                    .elbow(arm, 0.85F, 0.6F, 0);
            back.hand(arm, 94, 42 - 5 * late, 34, 1.1F)
                    .points(arm, -0.16F, -0.16F, -1, -0.6F, -0.8F, 0.1F)
                    .elbow(arm, 1, 0.1F, 0);
        }
        pass(keys, end[0] * 0.58F, part, false);
        pass(keys, end[0], up, false);
        float hold = end[1] - end[0];
        pass(keys, end[0] + hold * 0.34F, hang, false);
        pass(keys, end[0] + hold * 0.7F, drawn, false);
        pass(keys, end[1], cocked, true);
        keys.add(new Key(end[2], down, true, via));
        float lie = end[3] - end[2];
        pass(keys, end[2] + lie * 0.12F, sunk, false);
        pass(keys, end[3], through, false);
        pass(keys, end[3] + (end[4] - end[3]) * 0.5F, back, false);
        pass(keys, end[4], rest, true);
    }

    private static void sweep(
            List<Key> keys, float[] end, int s, float way, float floor, GiantStance rest) {
        GiantStance brace = lead(keys, end[0], s, way);
        pass(
                keys,
                end[0] * 0.64F,
                brace.copy()
                        .set(LIFE, 0)
                        .set(RISE, 14)
                        .body(14, -5 * way, -3 * way)
                        .head(10, -14 * way, 0)
                        .hand(s, 108, 80, 24, 0.28F)
                        .points(s, -0.38F, 0.12F, -1, 0, -1, 0)
                        .elbow(s, 1, 0, 0),
                false);
        GiantStance ready =
                brace.copy()
                        .set(LIFE, 0)
                        .set(RISE, 17)
                        .body(23, 6 * way, 4 * way)
                        .head(0, -26 * way, 5 * way)
                        .hand(s, STRIP, RAKE_UP + 16 + floor, RAKE_FROM + 4, 0.35F)
                        .points(s, 0, -0.62F, -0.78F, 0, -0.78F, 0.62F)
                        .elbow(s, 1, 0.29F, 0)
                        .hand(1 - s, 94, 22, 72, 0.8F);
        pass(keys, end[0], ready, false);
        pass(
                keys,
                end[1],
                ready.copy()
                        .set(RISE, 23)
                        .body(27, 9 * way, 5 * way)
                        .head(-4, -30 * way, 6 * way)
                        .hand(s, STRIP, RAKE_UP + 20 + floor, RAKE_FROM, 0.25F)
                        .hand(1 - s, 105, 26, 90, 0.9F),
                true);
        // Keep the hand's path through the mark. Pull the elbow back and roll out of the reach.
        GiantStance down =
                ready.copy()
                        .set(RISE, 12)
                        .body(25, 7 * way, 5 * way)
                        .head(-1, -29 * way, 6 * way)
                        .hand(s, STRIP, RAKE_UP + floor, RAKE_FROM + 6, 0.55F)
                        .points(s, 0, -0.75F, -0.66F, 0, -0.66F, 0.75F)
                        .elbow(s, 1, 0.32F, 0);
        pass(keys, end[1] + (end[2] - end[1]) * 0.2F, down, false);
        pass(
                keys,
                end[2],
                down.copy()
                        .set(RISE, 4)
                        .body(1, -15 * way, -6 * way)
                        .head(34, -12 * way, -5 * way)
                        .hand(s, STRIP, RAKE_UP + 1 + floor, RAKE_TO, 0.9F)
                        .elbow(s, 1, 0.42F, 0.35F)
                        .hand(1 - s, 82, 25, 44, 0.72F)
                        .points(1 - s, -0.14F, -0.08F, -1, 0, -1, 0),
                false);
        pass(
                keys,
                end[2] + (end[3] - end[2]) * 0.4F,
                GiantStance.idle()
                        .body(-3, -11 * way, -4 * way)
                        .head(30, -8 * way, -2 * way)
                        .hand(s, 96, 66, 88, 1)
                        .points(s, -0.12F, -0.12F, -1, -0.1F, -1, 0.1F),
                false);
        pass(keys, end[3], rest, true);
    }

    static GiantStance below() {
        GiantStance asleep =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(LIDS, 1)
                        .set(RAYS, 0.4F)
                        .set(RISE, -440)
                        .body(9, 0, 0)
                        .head(32, 0, 0);
        for (int arm = 0; arm < 2; arm++) {
            trail(asleep, arm, -536);
        }
        return asleep;
    }

    private static void trail(GiantStance stance, int arm, float y) {
        stance.hand(arm, 109, y, 112, 0.75F).points(arm, -0.25F, -0.72F, -0.7F, -0.8F, -0.4F, 0.5F);
    }

    private static void rise(List<Key> keys, float[] end) {
        GiantStance wake = below().set(RISE, -76).set(RAYS, 0.68F).body(6, -4, -3).head(-8, -9, -4);
        trail(wake, 0, -138);
        trail(wake, 1, -178);
        pass(keys, end[0] * 0.69F, wake, false);
        // Clear the edge before reaching across it.
        GiantStance reach =
                wake.copy()
                        .set(RISE, -55)
                        .set(LIDS, 0.45F)
                        .body(10, -1, 2)
                        .head(0, -18, 3)
                        .hand(0, 120, 15, 98, 0.35F)
                        .points(0, -0.18F, 0.1F, -1, 0, -1, 0)
                        .elbow(0, 1, -0.35F, 0);
        trail(reach, 1, -135);
        pass(keys, end[0] * 0.88F, reach, false);
        GiantStance grip =
                wake.copy()
                        .set(RISE, -48)
                        .set(LIDS, 0.2F)
                        .body(12, 3, 4)
                        .head(3, -22, 5)
                        .hand(0, 81, 26, 72, 0.22F)
                        .points(0, -0.25F, -0.05F, -1, 0, -1, 0)
                        .elbow(0, 1, -0.32F, 0);
        trail(grip, 1, -115);
        pass(keys, end[0], grip, true);
        float pull = end[1] - end[0];
        grip.set(RISE, -43).set(LIDS, 0).body(15, 5, 6).head(9, -24, 6).hand(0, 81, 20, 72, 0.93F);
        trail(grip, 1, -84);
        pass(keys, end[0] + pull * 0.25F, grip, true);
        pass(
                keys,
                end[1],
                grip.copy()
                        .set(RISE, 9)
                        .set(RAYS, 1.26F)
                        .set(LIGHT, 1.2F)
                        .body(-2, -4, -3)
                        .head(6, 6, -3)
                        .elbow(0, 1, -0.18F, 0)
                        .hand(1, 117, 40, 85, 0.38F)
                        .points(1, -0.36F, -0.34F, -1, -0.3F, -1, 0.3F),
                false);
        pass(keys, end[2], GiantStance.idle(), true);
    }

    private static void weak(
            List<Key> keys, float[] end, int s, float way, float floor, GiantStance rest) {
        pass(
                keys,
                end[0] * 0.31F,
                GiantStance.idle()
                        .set(RISE, 5)
                        .body(0, -6 * way, -4 * way)
                        .head(-6, 9 * way, -8 * way)
                        .set(LIDS, 0.6F)
                        .set(RAYS, 0.9F)
                        .hand(s, 90, 36, 51, 0.25F)
                        .points(s, -0.08F, -0.1F, -1, 0, -1, 0)
                        .hand(1 - s, 98, 32, 78, 0.55F),
                false);
        GiantStance catchArm =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(RISE, 10 + floor)
                        .set(LIDS, 0.8F)
                        .set(RAYS, 0.62F)
                        .set(LIGHT, 0.85F)
                        .body(22, 4 * way, 6 * way)
                        .head(10, -5 * way, 6 * way)
                        .hand(s, STRIP + 2, 9 + floor, -26, 0.13F)
                        .points(s, -0.12F, -0.04F, -1, 0, -1, 0.04F)
                        .elbow(s, 1, -0.04F, 0)
                        .hand(1 - s, 107, 23 + floor, 84, 0.68F);
        pass(keys, end[0] * 0.82F, catchArm, true);
        GiantStance down =
                catchArm.copy()
                        .set(RISE, floor)
                        .body(31, 6 * way, 9 * way)
                        .head(21, 3 * way, 11 * way)
                        .elbow(s, 1, 0.1F, 0)
                        .hand(1 - s, 101, 18 + floor, 77, 0.72F);
        pass(keys, end[0], down, true);
        // The wrist stays planted as she heaves up and sags again.
        float lie = end[1] - end[0];
        int breaths = Math.round(lie / 50);
        for (int i = 0; i < breaths; i++) {
            pass(
                    keys,
                    end[0] + lie * (i + 0.42F) / breaths,
                    down.copy()
                            .set(RISE, 5 + floor)
                            .set(RAYS, 0.72F)
                            .body(27, 4 * way, 7 * way)
                            .head(23, -way, 8 * way)
                            .elbow(s, 1, 0.04F, 0)
                            .hand(1 - s, 99, 21 + floor, 74, 0.85F),
                    false);
            pass(keys, end[0] + lie * (i + 1) / breaths, down, true);
        }
        if (breaths == 0) {
            pass(keys, end[1], down, true);
        }
        pass(
                keys,
                end[1] + (end[2] - end[1]) * 0.54F,
                catchArm.copy()
                        .set(RISE, 8)
                        .set(LIDS, 0.25F)
                        .set(RAYS, 0.88F)
                        .body(14, -3 * way, -2 * way)
                        .head(21, -8 * way, 2 * way)
                        .hand(s, 82, 22, 24, 0.42F),
                false);
        pass(keys, end[2], rest, true);
    }

    private static void death(List<Key> keys, float[] end, int s, float way) {
        GiantStance bow =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(LIGHT, 1.25F)
                        .body(15, -7 * way, 5 * way)
                        .head(27, 4 * way, 8 * way)
                        .hand(s, 84, 32, 53, 0.52F)
                        .points(s, -0.14F, -0.08F, -1, 0, -1, 0)
                        .hand(1 - s, 87, 21, 69, 0.8F)
                        .points(1 - s, -0.2F, -0.1F, -1, 0, -1, 0);
        pass(keys, end[0] * 0.52F, bow, false);
        pass(
                keys,
                end[0],
                bow.copy()
                        .set(RISE, 6)
                        .set(LIDS, 0.55F)
                        .body(7, -3 * way, 2 * way)
                        .head(16, 3 * way, 6 * way)
                        .hand(s, 87, 78, 18, 0.25F)
                        .hand(1 - s, 84, 58, 30, 0.4F),
                false);
        GiantStance open =
                bow.copy()
                        .set(RISE, 14)
                        .set(LIDS, 1)
                        .set(RAYS, 1.52F)
                        .body(-7, 0, 0)
                        .head(-14, 0, 0);
        GiantStance sink =
                open.copy()
                        .set(RISE, -212)
                        .set(GiantStance.AWAY, 110)
                        .set(LIGHT, 1.9F)
                        .set(GONE, 1)
                        .set(RAYS, 0.65F)
                        .body(-16, 0, 0)
                        .head(23, 0, 4 * way);
        for (int arm = 0; arm < 2; arm++) {
            open.hand(arm, 215, arm == s ? 90 : 77, 119, 0.05F)
                    .points(arm, 0.7F, 0.45F, -0.6F, -0.2F, 0.84F, 0.42F)
                    .elbow(arm, 0.5F, -1, 0.3F);
            sink.hand(arm, 197, -223, 202, 0.62F)
                    .points(arm, 0.45F, -0.35F, -1, 0.1F, 1, -0.3F)
                    .elbow(arm, 0.5F, -1, 0.2F);
        }
        pass(keys, end[1], open, true);
        pass(
                keys,
                end[1] + (end[2] - end[1]) * 0.38F,
                open.copy()
                        .set(RISE, -34)
                        .set(GiantStance.AWAY, 35)
                        .set(GONE, 0.2F)
                        .set(LIGHT, 1.55F)
                        .head(6, 0, 3 * way)
                        .hand(s, 219, 71, 161, 0.18F)
                        .hand(1 - s, 213, 51, 150, 0.22F),
                false);
        pass(keys, end[2], sink, true);
    }
}
