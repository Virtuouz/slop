package io.github.virtuouz.slop.bosses.follower;

/**
 * What a follower does that others don't. A kind names the class, and each follower in the world
 * gets its own object. All of this runs on the server, and none of it is saved: after a restart an
 * attack starts anew.
 *
 * <p>Ask {@link Followers#takeTurn} before an attack, and end it when {@link Followers#hasTurn}
 * says the turn is gone.
 */
public class FollowerBehavior {
    /**
     * Every tick while it is up, the boss is alive and has arrived, and it isn't walking back to
     * the boss. Its target is the nearest player of the boss's fight, if any.
     */
    public void tick(Follower follower) {}
}
