package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import java.util.OptionalDouble;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The attack key of a weapon that fights with moves. It only says what the key does; the server
 * decides what comes of it. Whoever talks to the server takes it from here.
 */
public final class MoveKeys {
    @FunctionalInterface
    public interface Sender {
        /**
         * @param held the movement keys at the press
         */
        void send(InputMessage.Kind kind, Steering held);
    }

    @Nullable private static Sender sender;

    private boolean pressed;
    private boolean moved;
    private Steering held = Steering.NONE;

    MoveKeys() {}

    /** Called once, by the part that sends. */
    public static void provide(Sender by) {
        sender = by;
    }

    private static void send(InputMessage.Kind kind, Steering held) {
        if (sender != null) {
            sender.send(kind, held);
        }
    }

    /** The player's own move, as their game knows it. */
    @Nullable
    private static Run run(Player player) {
        Seen seen = ClientRuns.of(player.getId());
        return seen == null ? null : seen.run();
    }

    static boolean moving(Player player) {
        return run(player) != null;
    }

    /** How many ticks the running move still takes, or 0. */
    static double left(Player player) {
        Run run = run(player);
        return run == null ? 0 : Math.max(0, run.end() - ClientRuns.now());
    }

    /** Whether a roll may start now. Shortly before a blow lands it waits until that is over. */
    static boolean mayRoll(Player player) {
        Run run = run(player);
        OptionalDouble at = run == null ? OptionalDouble.of(0) : Rules.roll(run, ClientRuns.now());
        return at.isPresent() && at.getAsDouble() <= (run == null ? 0 : ClientRuns.now());
    }

    /** Whether a roll only has to wait for a blow. */
    static boolean rollWaits(Player player) {
        Run run = run(player);
        return run != null && !mayRoll(player) && Rules.roll(run, ClientRuns.now()).isPresent();
    }

    /**
     * Before the key is read: a press in the middle of a move does nothing, neither to the move nor
     * to a block behind it.
     *
     * @param ticks the clock of the key
     */
    void before(Player player, AttackKey key, long ticks) {
        Run run = run(player);
        if (run != null) {
            moved = true;
            key.busyUntil(ticks + Rules.open(run) - ClientRuns.now());
        } else if (moved) {
            moved = false;
            if (!ClientRolls.rolling()) {
                key.open();
            }
        }
    }

    /**
     * After the key was read in a tick.
     *
     * @param now the movement keys
     * @param heavy whether there is a heavy move, and holding the key means anything
     * @param paid whether there is enough stamina for it
     * @return false if a heavy move was wanted that can't be paid
     */
    boolean tick(AttackKey key, Steering now, boolean heavy, boolean paid) {
        if (!key.coming()) {
            pressed = false;
            return true;
        }
        if (!pressed) {
            pressed = true;
            held = now;
            send(InputMessage.Kind.PRESS, held);
        }
        AttackKey.Kind wanted = key.wanted();
        if (wanted == null) {
            return true;
        }
        key.forget();
        pressed = false;
        if (wanted == AttackKey.Kind.HEAVY && !paid) {
            return false;
        }
        if (heavy) {
            send(
                    wanted == AttackKey.Kind.HEAVY
                            ? InputMessage.Kind.HOLD
                            : InputMessage.Kind.RELEASE,
                    held);
        }
        return true;
    }

    /** Another weapon, or none: the press that was to come is off. */
    void leave() {
        pressed = false;
    }
}
