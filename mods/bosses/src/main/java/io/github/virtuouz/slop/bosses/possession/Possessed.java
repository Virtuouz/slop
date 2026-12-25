package io.github.virtuouz.slop.bosses.possession;

/**
 * Put on every player by a mixin: whether their body is held right now. The server sets it, a
 * player's game learns it from the {@link Puppet} it sees.
 */
public interface Possessed {
    void slop_bosses$setPossessed(boolean possessed);

    boolean slop_bosses$possessed();

    static boolean is(Object entity) {
        return entity instanceof Possessed player && player.slop_bosses$possessed();
    }
}
