package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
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
        void send(InputMessage.Kind kind, Steering held, int phase);
    }

    @Nullable private static Sender sender;

    private final Presses presses = new Presses();
    private boolean moved;

    MoveKeys() {}

    /** Called once, by the part that sends. */
    public static void provide(Sender by) {
        sender = by;
    }

    private static int downPhase;
    private static int upPhase;

    public static void edge(boolean down, float partial) {
        if (down) downPhase = InputMessage.phase(partial);
        else upPhase = InputMessage.phase(partial);
    }

    boolean charging() {
        return presses.charging();
    }

    void release(boolean down, boolean screen, Steering keys) {
        if (presses.release(down && !screen && upPhase == 0))
            send(InputMessage.Kind.RELEASE, keys, screen ? -1 : Math.max(1, upPhase));
    }

    private static void send(InputMessage.Kind kind, Steering held, int phase) {
        if (sender != null) {
            sender.send(kind, held, phase);
        }
    }

    /** The player's own move, as their game knows it. */
    @Nullable
    private static Run run(Player player) {
        return OwnMove.predicted(player);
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
     * Before the key is read, set the window for the current move.
     *
     * @param ticks the clock of the key
     */
    void before(Player player, AttackKey key, long ticks) {
        Run run = run(player);
        if (run != null) {
            moved = true;
            var profile = Presses.profile(player, run);
            presses.before(
                    key,
                    ticks,
                    ClientRuns.now(),
                    run,
                    profile,
                    profile.rules().isPresent()
                            && Weapon.of(player).flatMap(w -> w.moves().heavy()).isPresent(),
                    Presses.buffer(player, run));
        } else if (moved) {
            moved = false;
            presses.finished(key);
            if (!ClientRolls.rolling()) {
                key.open();
            }
        }
    }

    /** After the key was read in a tick, see {@link Presses#tick}. */
    boolean tick(Player player, AttackKey key, Steering now, boolean heavy, boolean paid) {
        return presses.tick(
                key,
                now,
                heavy,
                paid,
                (kind, keys) -> {
                    boolean charge = kind == InputMessage.Kind.HOLD && Weapon.charges(player);
                    if (charge) {
                        upPhase = 0;
                        presses.charge();
                    }
                    send(kind, keys, charge ? Math.max(1, downPhase) : 0);
                });
    }

    /** Another weapon, or none: the press that was to come is off. */
    void leave() {
        presses.leave();
    }
}
