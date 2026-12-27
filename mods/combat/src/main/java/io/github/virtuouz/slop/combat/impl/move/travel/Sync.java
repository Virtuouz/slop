package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Run;

/**
 * Tells players' games what the engine decided. A stub: the messages are in {@code move.net}, but
 * nothing sends them yet.
 */
public final class Sync {
    private Sync() {}

    /** A move began, went on in another node or locked a thrown weapon. */
    public static void changed(Fighter fighter, Run run, Footing footing) {}

    public static void met(Fighter fighter, Contact contact, boolean hurt) {}

    public static void over(Fighter fighter, Run run, End end) {}
}
