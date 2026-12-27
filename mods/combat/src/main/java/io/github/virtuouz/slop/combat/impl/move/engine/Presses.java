package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import java.util.function.BiConsumer;

/** What a player's game says about the attack key of a weapon that fights with moves. */
public final class Presses {
    private boolean pressed;
    private Steering held = Steering.NONE;

    /**
     * After the key was read in a tick.
     *
     * @param now the movement keys
     * @param heavy whether there is a heavy move, so that it matters when the key is let go
     * @param paid whether there is enough stamina for it
     * @param sender is told, with the movement keys at the press
     * @return false if a heavy move was wanted that can't be paid
     */
    public boolean tick(
            AttackKey key,
            Steering now,
            boolean heavy,
            boolean paid,
            BiConsumer<InputMessage.Kind, Steering> sender) {
        if (!key.coming()) {
            pressed = false;
            return true;
        }
        if (!pressed) {
            pressed = true;
            held = now;
            sender.accept(InputMessage.Kind.PRESS, held);
        }
        AttackKey.Kind wanted = key.wanted();
        if (wanted == null) {
            return true;
        }
        // Said, so the key is done with it. That also keeps today's swing from beginning.
        key.forget();
        pressed = false;
        if (wanted == AttackKey.Kind.HEAVY && !paid) {
            return false;
        }
        if (heavy) {
            sender.accept(
                    wanted == AttackKey.Kind.HEAVY
                            ? InputMessage.Kind.HOLD
                            : InputMessage.Kind.RELEASE,
                    held);
        }
        return true;
    }

    /** Another weapon, or none: the press that was to come is off. */
    public void leave() {
        pressed = false;
    }
}
