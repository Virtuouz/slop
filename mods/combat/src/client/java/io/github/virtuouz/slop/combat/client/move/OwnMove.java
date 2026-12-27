package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * This player's own moves: tells the server what is pressed, and shows at once what will come of
 * it. {@link Prediction} does the reckoning. Only on the game's main thread.
 */
public final class OwnMove {
    /** What the engine's part knows of the keys and of the weapon in the hands. */
    public interface Hands {
        /** The attack that the server will make of this, or empty if none begins by it. */
        Optional<Graph.Input> reads(LocalPlayer player, InputMessage.Kind kind);

        /** The move it would begin with, as the server will ask for it. */
        Optional<Ask> ask(LocalPlayer player, Graph.Input input, Steering held);
    }

    // Until a weapon has a move, nothing is predicted.
    private static Hands hands =
            new Hands() {
                @Override
                public Optional<Graph.Input> reads(LocalPlayer player, InputMessage.Kind kind) {
                    return Optional.empty();
                }

                @Override
                public Optional<Ask> ask(LocalPlayer player, Graph.Input input, Steering held) {
                    return Optional.empty();
                }
            };

    @Nullable private static LocalPlayer player;
    @Nullable private static Prediction own;
    private static int number;
    // What is shown of it.
    @Nullable private static Run shown;

    private OwnMove() {}

    public static void provide(Hands known) {
        hands = known;
    }

    /**
     * The player pressed, held or let go of the attack key.
     *
     * @return false if the server doesn't know such messages
     */
    public static boolean send(InputMessage.Kind kind, Steering held) {
        LocalPlayer now = Minecraft.getInstance().player;
        if (now == null || !ClientPlayNetworking.canSend(InputMessage.TYPE)) {
            return false;
        }
        Prediction prediction = of(now);
        int sent = ++number;
        ClientPlayNetworking.send(new InputMessage(sent, kind, held.code()));
        hands.reads(now, kind)
                .ifPresent(input ->
                        prediction.press(input, held, sent, () -> hands.ask(now, input, held)));
        show();
        return true;
    }

    /** See {@link Prediction#roll}. The server is asked with the roll itself. */
    public static OptionalDouble roll() {
        OptionalDouble at = own == null ? OptionalDouble.of(ClientRuns.now()) : own.roll();
        show();
        return at;
    }

    /** Another weapon in the hand, or whatever else ends a move here at once. */
    public static void stop() {
        if (own != null) {
            own.stop();
            show();
        }
    }

    /** The server moved the player some other way. */
    public static void pushed() {
        if (own != null) {
            own.pushed();
        }
    }

    /** Whether a step carries this player in the tick to come, and not the keys. */
    public static boolean carries(@Nullable Object entity) {
        return own != null && entity == player && own.carries();
    }

    /**
     * Before the player's movement in each tick.
     *
     * @return whether a step moved them instead
     */
    public static boolean travel(Object entity) {
        if (own == null || entity != player) {
            return false;
        }
        boolean carried = own.travel();
        if (carried) {
            player.calculateEntityAnimation(false);
        }
        show();
        return carried;
    }

    /** At the end of a tick. */
    static void tick(@Nullable LocalPlayer now, long tick) {
        if (now == null) {
            player = null;
            own = null;
            return;
        }
        Prediction prediction = of(now);
        prediction.tick(tick);
        if (!now.isAlive()) {
            prediction.stop();
        }
        show();
    }

    /** Off the server, which forgets the numbers too. */
    static void forget() {
        player = null;
        own = null;
        shown = null;
        number = 0;
    }

    /** Whether this is the player whose moves are reckoned here. */
    static boolean is(int entity) {
        return player != null && player.getId() == entity;
    }

    static void told(RunMessage message) {
        if (own != null) {
            own.told(message);
            show();
        }
    }

    static void told(EndMessage message) {
        if (own != null) {
            own.told(message);
            show();
        }
    }

    static void met(ContactMessage message) {
        if (own != null) {
            own.met(message.contact(), message.hurt());
            show();
        }
    }

    /** After death and in another dimension the game has a new body. */
    private static Prediction of(LocalPlayer now) {
        if (own == null || player != now) {
            player = now;
            shown = null;
            own =
                    new Prediction(
                            now,
                            Crowd.of(now),
                            id -> MoveData.plan(now.registryAccess(), id),
                            ClientRuns.now());
        }
        return own;
    }

    private static void show() {
        if (own == null || own.run() == shown) {
            return;
        }
        shown = own.run();
        if (shown == null) {
            ClientRuns.end(player.getId());
        } else {
            ClientRuns.set(player.getId(), shown, own.stand());
        }
    }

    @Nullable
    static Prediction prediction() {
        return own;
    }
}
