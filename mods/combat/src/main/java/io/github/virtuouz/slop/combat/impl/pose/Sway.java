package io.github.virtuouz.slop.combat.impl.pose;

/**
 * A weapon's weight in one's own view: it comes after the view when that turns, swings on when the
 * view stops, and rocks with the steps. Only the hands move by this, never the view.
 */
public final class Sway {
    // How many degrees the weapon may lag behind.
    private static final double MOST = 16;

    /** A mass on a spring: where it is now and a tick ago, and how fast it goes. */
    private static final class Spring {
        double was;
        double is;
        double pace;

        void tick(double push, double stiff) {
            was = is;
            // A little less damping than would stop it at once: it swings over a bit.
            pace += push - stiff * is - 1.4 * Math.sqrt(stiff) * pace;
            is = Math.clamp(is + pace, -MOST, MOST);
        }

        double at(double partial) {
            return was + (is - was) * partial;
        }
    }

    private final Spring aside = new Spring();
    private final Spring up = new Spring();
    private final Spring dip = new Spring();
    private boolean started;
    private double yaw;
    private double pitch;

    /**
     * Once a tick.
     *
     * @param yaw where the view points, in degrees, to the main hand's side
     * @param pitch how far down it points
     * @param rise how fast the player goes up, in blocks a tick
     * @param weight how heavy the weapon is, 0 to 1
     */
    public void tick(double yaw, double pitch, double rise, double weight) {
        double turned = started ? Math.IEEEremainder(yaw - this.yaw, 360) : 0;
        double nodded = started ? pitch - this.pitch : 0;
        started = true;
        this.yaw = yaw;
        this.pitch = pitch;
        if (Math.abs(turned) > 90) {
            // Set to look elsewhere, not turned.
            turned = 0;
        }
        double stiff = 0.42 - 0.27 * weight;
        double much = 0.1 + 0.14 * weight;
        aside.tick(-much * turned, stiff);
        up.tick(much * nodded, stiff);
        dip.tick(-much * 14 * Math.clamp(rise, -0.8, 0.8), stiff);
    }

    /** Moves the hands of a pose accordingly. */
    public void apply(double[] pose, Gait.Step step, double weight, double partial) {
        double side = aside.at(partial);
        double high = up.at(partial) + dip.at(partial);
        double walking = step.moving() * (1 - step.air()) * (0.6 + 0.8 * step.sprint());
        double rock = step.swing() * walking;
        double bob = step.bounce() * walking;
        double heavy = 0.5 + weight;
        double handSide = 0.006 * side + 0.012 * heavy * rock;
        double handUp = 0.006 * high + 0.022 * heavy * bob;
        move(pose, Channel.VIEW_HAND, handSide, handUp);
        move(pose, Channel.VIEW_OTHER, handSide, handUp);
        // The tip has further to go than the hand.
        turn(pose, Channel.VIEW_BLADE, side + 1.5 * heavy * rock, high + 4 * heavy * bob);
        turn(pose, Channel.VIEW_OTHER_BLADE, side + 1.5 * heavy * rock, high + 4 * heavy * bob);
    }

    private static void move(double[] pose, Channel channel, double side, double up) {
        pose[channel.at()] += side;
        pose[channel.at() + 1] += up;
    }

    private static void turn(double[] pose, Channel channel, double side, double up) {
        pose[channel.at()] += side;
        pose[channel.at() + 1] += up;
    }
}
