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
    private static final int SETTLE = 50;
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
        if (motion.hurtAge() >= 0 && hurt < HURT) {
            float t = hurt / HURT;
            float hit = (float) Math.sin(Math.PI * Math.sqrt(t)) * (1 - t * 0.4F);
            s.v[GiantStance.LEAN] -= 2.2F * hit;
            s.v[GiantStance.LOOK] -= 7 * hit;
            s.v[GiantStance.TILT] += 6 * hit * (motion.side() == 0 ? 1 : -1);
            s.v[RAYS] += 0.12F * hit;
            s.v[LIDS] = Math.max(s.v[LIDS], 0.7F * hit);
        }
        return s;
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
            float f = (float) Math.pow(t, 1.7);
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
        int o = 1 - s;
        // Toward the side of the arm that moves, for what turns to the east or the west.
        float way = s == 0 ? 1 : -1;
        float floor = motion.floor();
        float[] end = motion.ends();
        switch (motion.move()) {
            case IDLE -> pass(keys, SETTLE, GiantStance.idle(), true);
            case RISE -> rise(keys, end);
            case RAISE -> {
                gather(keys, end[0], s, way);
                GiantStance up = raised(s, way);
                pass(keys, end[0], up, true);
                pass(keys, end[1], breath(up, s, way), true);
                pass(keys, end[2], GiantStance.idle(), true);
            }
            case SLAM -> {
                gather(keys, end[0], s, way);
                GiantStance up = raised(s, way);
                pass(keys, end[0], up, true);
                pass(keys, end[1], breath(up, s, way), true);
                GiantStance down =
                        GiantStance.idle()
                                .set(LIFE, 0)
                                .set(RAYS, 1.12F)
                                .body(27, 8 * way, 3 * way)
                                .head(-4, -14 * way, 5 * way)
                                .hand(s, STRIP, FIST_UP + floor, FIST_Z, 2)
                                .points(s, -0.02F, -0.03F, -1, -1, 0, 0)
                                .elbow(s, 0.8F, 0.7F, 0)
                                .hand(o, 88, 34, 66, 0.8F);
                GiantStance via =
                        down.copy()
                                .body(14, 0, 0)
                                .head(14, -10 * way, 0)
                                .hand(s, STRIP + 6, 132, -34, 2)
                                .points(s, -0.02F, 0.35F, -1, -1, 0, 0);
                keys.add(new Key(end[2], down, true, via));
                // It sinks in, and comes to rest a little higher.
                GiantStance deep = down.copy().hand(s, STRIP, FIST_UP - 2.5F + floor, FIST_Z, 2);
                pass(keys, end[2] + 3, deep.body(28.5F, 8 * way, 3 * way), true);
                pass(keys, end[2] + 14, down, true);
                pass(keys, end[3], down.copy().head(0, -10 * way, 3 * way), true);
                pass(
                        keys,
                        end[3] + (end[4] - end[3]) * 0.45F,
                        GiantStance.idle()
                                .body(12, 0, 0)
                                .head(10, -8 * way, 0)
                                .hand(s, 82, 58, 4, 1.35F)
                                .points(s, -0.1F, -0.5F, -1, -0.8F, -0.6F, 0.2F),
                        false);
                pass(keys, end[4], GiantStance.idle(), true);
            }
            case SWEEP -> sweep(keys, end, s, way, floor);
            case WEAK -> {
                GiantStance down = weak(floor);
                pass(
                        keys,
                        end[0] * 0.4F,
                        GiantStance.idle()
                                .body(-2, 0, 4 * way)
                                .head(-14, 6 * way, 9 * way)
                                .set(LIDS, 0.6F)
                                .set(RAYS, 0.9F)
                                .hand(0, 92, 62, 60, 0.6F)
                                .hand(1, 92, 62, 60, 0.6F),
                        false);
                pass(keys, end[0], down, true);
                pass(keys, end[1], down, true);
                pass(keys, end[2], GiantStance.idle(), true);
            }
            case DEATH -> death(keys, end, s, o, way);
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

    /** She draws the arm back and closes her hand on the way up. */
    private static void gather(List<Key> keys, float end, int s, float way) {
        pass(
                keys,
                end * 0.42F,
                GiantStance.idle()
                        .set(LIFE, 0.4F)
                        .body(7, -6 * way, 2 * way)
                        .head(16, -9 * way, 0)
                        .hand(s, 106, 52, 78, 1.6F)
                        .points(s, 0.1F, 0.25F, -1, -1, -0.5F, 0)
                        .elbow(s, 1, 0.35F, 0.3F),
                false);
    }

    private static GiantStance raised(int s, float way) {
        return GiantStance.idle()
                .set(LIFE, 0)
                .set(RAYS, 1.15F)
                .body(-1, -9 * way, -2 * way)
                .head(20, -13 * way, -3 * way)
                .hand(s, 94, 122, 62, 2)
                .points(s, -0.1F, 0.55F, -0.83F, -1, -0.1F, 0)
                .elbow(s, 1, 0.1F, 0.6F)
                .hand(1 - s, 90, 34, 62, 0.8F);
    }

    /** The held breath: a little farther up and back, until it falls. */
    private static GiantStance breath(GiantStance up, int s, float way) {
        return up.copy()
                .set(RAYS, 1.28F)
                .set(LIGHT, 1.12F)
                .body(-5, -12 * way, -3 * way)
                .head(23, -13 * way, -4 * way)
                .hand(s, 97, 133, 70, 2)
                .points(s, -0.1F, 0.75F, -0.7F, -1, -0.1F, 0);
    }

    private static void rise(List<Key> keys, float[] end) {
        GiantStance bowed =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(LIDS, 1)
                        .set(RAYS, 0.55F)
                        .body(9, 0, 0)
                        .head(34, 0, 0);
        for (int arm = 0; arm < 2; arm++) {
            pass(bowed, arm, 112, -10, 128, 0.8F, 0.1F, -0.8F, -0.6F, -0.5F, -0.4F, -0.8F);
        }
        pass(keys, end[0], bowed, false);
        GiantStance wide =
                GiantStance.idle()
                        .set(RAYS, 1.45F)
                        .set(LIGHT, 1.2F)
                        .set(LIFE, 0)
                        .set(RISE, 8)
                        .body(-4, 0, 0)
                        .head(-6, 0, 0);
        for (int arm = 0; arm < 2; arm++) {
            pass(wide, arm, 158, 78, 92, 0.5F, 0.45F, 0.45F, -0.7F, -0.6F, 0.1F, -0.7F);
        }
        pass(keys, end[1], wide, false);
        pass(keys, end[2], GiantStance.idle(), true);
    }

    private static void pass(
            GiantStance stance,
            int arm,
            float x,
            float y,
            float z,
            float curl,
            float fx,
            float fy,
            float fz,
            float px,
            float py,
            float pz) {
        stance.hand(arm, x, y, z, curl).points(arm, fx, fy, fz, px, py, pz);
    }

    /** Before she rises: under the edge of everything, asleep. */
    static GiantStance below() {
        GiantStance s =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(LIDS, 1)
                        .set(RAYS, 0.4F)
                        .set(RISE, -440)
                        .body(9, 0, 0)
                        .head(38, 0, 0);
        for (int arm = 0; arm < 2; arm++) {
            pass(s, arm, 96, -520, 140, 0.8F, 0.1F, -0.9F, -0.4F, -0.5F, -0.3F, -0.8F);
        }
        return s;
    }

    private static void sweep(List<Key> keys, float[] end, int s, float way, float floor) {
        GiantStance over =
                GiantStance.idle()
                        .set(LIFE, 0.2F)
                        .body(16, 3 * way, 2 * way)
                        .head(12, -12 * way, 4 * way)
                        .hand(s, 84, 92, 18, 0.5F)
                        .points(s, 0, -0.35F, -1, -0.1F, -1, 0.35F)
                        .elbow(s, 0.9F, 0.8F, 0)
                        .hand(1 - s, 88, 36, 62, 1);
        pass(keys, end[0] * 0.5F, over, false);
        GiantStance ready =
                over.copy()
                        .set(LIFE, 0)
                        .body(26, 0, 3 * way)
                        .head(4, -13 * way, 5 * way)
                        .hand(s, STRIP, RAKE_UP + 16 + floor, RAKE_FROM + 4, 0.35F)
                        .points(s, 0, -0.62F, -0.78F, 0, -0.78F, 0.62F)
                        .elbow(s, 0.45F, 1, 0);
        pass(keys, end[0], ready, true);
        pass(
                keys,
                end[1],
                ready.copy().hand(s, STRIP, RAKE_UP + 20 + floor, RAKE_FROM, 0.25F),
                true);
        GiantStance down =
                ready.copy()
                        .hand(s, STRIP, RAKE_UP + floor, RAKE_FROM + 6, 0.55F)
                        .points(s, 0, -0.75F, -0.66F, 0, -0.66F, 0.75F);
        float length = end[2] - end[1];
        pass(keys, end[1] + length * 0.2F, down, false);
        pass(
                keys,
                end[2],
                down.copy()
                        .body(8, -6 * way, 2 * way)
                        .head(20, -9 * way, 0)
                        .hand(s, STRIP, RAKE_UP + 1 + floor, RAKE_TO, 0.9F)
                        .elbow(s, 1, 0.8F, 0.2F),
                false);
        pass(
                keys,
                end[2] + (end[3] - end[2]) * 0.4F,
                GiantStance.idle().hand(s, 96, 66, 88, 1),
                false);
        pass(keys, end[3], GiantStance.idle(), true);
    }

    private static GiantStance weak(float floor) {
        GiantStance s =
                GiantStance.idle()
                        .set(LIFE, 0.12F)
                        .set(LIDS, 0.75F)
                        .set(RAYS, 0.6F)
                        .set(LIGHT, 0.85F)
                        .body(31, 0, 0)
                        .head(26, 0, 7);
        for (int arm = 0; arm < 2; arm++) {
            // Flat, or her fingers would dig through the island.
            pass(s, arm, STRIP, 9 + floor, 4, 0.2F, -0.05F, -0.06F, -1, 0, -1, 0.06F);
        }
        return s;
    }

    private static void death(List<Key> keys, float[] end, int s, int o, float way) {
        GiantStance struck =
                GiantStance.idle()
                        .set(LIFE, 0)
                        .set(RAYS, 1.5F)
                        .set(LIGHT, 1.35F)
                        .body(-9, 0, -4 * way)
                        .head(-26, 5 * way, -8 * way)
                        .hand(o, 128, 74, 96, 0.4F)
                        .hand(s, 122, 84, 92, 0.4F);
        pass(keys, end[0] * 0.55F, struck, false);
        GiantStance still =
                GiantStance.idle()
                        .set(LIFE, 0.3F)
                        .set(LIDS, 0.25F)
                        .set(LIGHT, 1.15F)
                        .body(6, 0, 0)
                        .head(20, 0, 6 * way)
                        .hand(o, 74, 6, 116, 1);
        pass(keys, end[0], still.copy().hand(s, 92, 70, 84, 0.8F), false);
        // A last time she holds her hand over the island, above every tower.
        GiantStance bless =
                still.copy()
                        .body(15, 0, 0)
                        .head(17, 0, 4 * way)
                        .hand(s, 24, 82, 34, 0.55F)
                        .points(s, -0.1F, -0.12F, -1, 0, -1, 0.12F)
                        .elbow(s, 1, 0.7F, 0);
        pass(keys, end[1], bless, true);
        pass(
                keys,
                end[1] + (end[2] - end[1]) * 0.4F,
                bless.copy().set(LIDS, 1).set(LIGHT, 1.5F).set(GONE, 0.3F).head(27, 0, 7 * way),
                false);
        pass(
                keys,
                end[2],
                bless.copy()
                        .set(LIDS, 1)
                        .set(LIFE, 0)
                        .set(LIGHT, 1.9F)
                        .set(GONE, 1)
                        .set(RISE, 26)
                        .set(RAYS, 1.7F)
                        .body(8, 0, 0)
                        .head(10, 0, 5 * way)
                        .hand(s, 40, 112, 60, 0.3F),
                true);
    }
}
