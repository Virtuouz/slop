package io.github.virtuouz.slop.bosses.giant;

/**
 * All there is to know about how the giant moves now. Ages are in ticks.
 *
 * @param side the arm that moves: 0 her right one, in the east, 1 her left one, in the west
 * @param age since the move began
 * @param clock since she appeared, for her breath
 * @param hurtAge since she was last hit, or -1
 * @param from the stance in which the move began, and how it changed then in a tick
 * @param ends when each part of the move is over, counted from its beginning
 * @param floor how much higher the ground lies where her hand comes down than in the middle
 * @param yaw where she will look at rest, relative to the chest, in degrees
 * @param pitch how far she will bow her head at rest
 */
public record GiantMotion(
        GiantMove move,
        int side,
        float age,
        float clock,
        float hurtAge,
        float[] from,
        float[] speed,
        float[] ends,
        float floor,
        float yaw,
        float pitch) {
    // A game that is out of step goes this much slower or faster until it is right.
    private static final float MOST = 0.5F;

    /**
     * How many ticks of hers go by in the next one of a player's game, which is this many behind
     * the server. Never less than half of one: she doesn't move back.
     */
    public static float pace(float behind) {
        return 1 + Math.clamp(behind * 0.15F, -MOST, MOST);
    }

    /** Asleep below the island, before she has moved at all. */
    public static GiantMotion below() {
        float[] none = new float[GiantStance.SIZE];
        return new GiantMotion(
                GiantMove.IDLE, 0, 0, 0, -1, GiantMoves.below().v, none, new float[0], 0, 0, 22);
    }

    /** At rest beside the island. */
    public static GiantMotion resting() {
        float[] none = new float[GiantStance.SIZE];
        return new GiantMotion(
                GiantMove.IDLE, 0, 0, 0, -1, GiantStance.idle().v, none, new float[0], 0, 0, 22);
    }

    /** What follows it when another move begins now, without a jerk. */
    public GiantMotion then(GiantMove next, int arm, int[] lengths, float ground) {
        // Her breath is added to both, so it has no part in what she sets out from.
        float[] now = GiantMoves.bare(this, 0).v;
        float[] before = GiantMoves.bare(this, -1).v;
        float[] change = new float[now.length];
        for (int i = 0; i < now.length; i++) {
            change[i] = age < 1 ? speed[i] : now[i] - before[i];
        }
        float[] times = new float[next.parts().size()];
        float sum = 0;
        for (int i = 0; i < times.length; i++) {
            sum += Math.max(1, lengths[i]);
            times[i] = sum;
        }
        return new GiantMotion(next, arm, 0, clock, hurtAge, now, change, times, ground, 0, 22);
    }

    /** Turn toward a player while at rest. */
    GiantMotion watch(float turn, float look) {
        GiantMotion idle = then(GiantMove.IDLE, side, new int[0], 0);
        return new GiantMotion(
                GiantMove.IDLE,
                side,
                0,
                clock,
                hurtAge,
                idle.from,
                idle.speed,
                idle.ends,
                0,
                turn,
                look);
    }

    /** The same, this many ticks later. */
    public GiantMotion later(float ticks) {
        float hurt = hurtAge < 0 ? -1 : hurtAge + ticks;
        return new GiantMotion(
                move, side, age + ticks, clock + ticks, hurt, from, speed, ends, floor, yaw, pitch);
    }

    public GiantMotion hit() {
        return new GiantMotion(move, side, age, clock, 0, from, speed, ends, floor, yaw, pitch);
    }

    /** Whether the move is over. Idling never is. */
    public boolean over() {
        return ends.length > 0 && age >= ends[ends.length - 1];
    }

    /** When a part of the move begins. */
    public float begins(int part) {
        return part == 0 ? 0 : ends[part - 1];
    }

    /**
     * Until when in the move the ground shows where she will strike, or 0 if she won't. A game
     * draws moments before the first tick, too, so an age below 0 is no mistake.
     */
    public float warnsUntil() {
        return switch (move) {
            case SLAM -> begins(GiantMove.SLAM.part("lie"));
            case SWEEP -> begins(GiantMove.SWEEP.part("back"));
            default -> 0;
        };
    }

    /** The part of the move it is in. */
    public int part() {
        int part = 0;
        while (part + 1 < ends.length && age >= ends[part]) {
            part++;
        }
        return part;
    }
}
