package io.github.virtuouz.slop.occupations.client.clip;

/**
 * How a body stands, in degrees. A hanging arm or leg swings forward with a positive x, elbows bend
 * with a positive number and knees with a negative one.
 */
public final class Stance {
    /** What a clip can move. Those of the right side come right before those of the left. */
    enum Channel {
        HEAD("head", 3),
        BODY("body", 3),
        RIGHT_ARM("arm_r", 3),
        LEFT_ARM("arm_l", 3),
        RIGHT_ELBOW("elbow_r", 1),
        LEFT_ELBOW("elbow_l", 1),
        RIGHT_LEG("leg_r", 3),
        LEFT_LEG("leg_l", 3),
        RIGHT_KNEE("knee_r", 1),
        LEFT_KNEE("knee_l", 1);

        final String name;
        final int size;

        Channel(String name, int size) {
            this.name = name;
            this.size = size;
        }
    }

    static final Channel[] CHANNELS = Channel.values();
    static final int[] FIRST = new int[CHANNELS.length];
    static final int SIZE;

    static {
        int at = 0;
        for (int i = 0; i < CHANNELS.length; i++) {
            FIRST[i] = at;
            at += CHANNELS[i].size;
        }
        SIZE = at;
    }

    final float[] angles = new float[SIZE];

    public float head(int axis) {
        return angles[FIRST[Channel.HEAD.ordinal()] + axis];
    }

    public float body(int axis) {
        return angles[FIRST[Channel.BODY.ordinal()] + axis];
    }

    public float arm(boolean left, int axis) {
        return angles[FIRST[Channel.RIGHT_ARM.ordinal() + (left ? 1 : 0)] + axis];
    }

    public float elbow(boolean left) {
        return angles[FIRST[Channel.RIGHT_ELBOW.ordinal() + (left ? 1 : 0)]];
    }

    public float leg(boolean left, int axis) {
        return angles[FIRST[Channel.RIGHT_LEG.ordinal() + (left ? 1 : 0)] + axis];
    }

    public float knee(boolean left) {
        return angles[FIRST[Channel.RIGHT_KNEE.ordinal() + (left ? 1 : 0)]];
    }

    void add(Channel channel, int axis, float degrees) {
        angles[FIRST[channel.ordinal()] + axis] += degrees;
    }

    /** As in a mirror, for whoever fights with the left hand. */
    void mirror() {
        for (int i = 0; i < CHANNELS.length; i++) {
            int at = FIRST[i];
            boolean pair = i >= Channel.RIGHT_ARM.ordinal();
            if (pair && i % 2 != 0) {
                continue;
            }
            for (int axis = 0; axis < CHANNELS[i].size; axis++) {
                int sign = axis == 0 ? 1 : -1;
                if (pair) {
                    int other = FIRST[i + 1] + axis;
                    float right = angles[at + axis];
                    angles[at + axis] = sign * angles[other];
                    angles[other] = sign * right;
                } else {
                    angles[at + axis] *= sign;
                }
            }
        }
    }
}
