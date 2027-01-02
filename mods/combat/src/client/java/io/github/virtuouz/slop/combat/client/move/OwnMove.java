package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.ClientBlocks;
import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.ability.ClientAbilities;
import io.github.virtuouz.slop.combat.client.mixin.MultiPlayerGameModeAccessor;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.ability.Ability;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Evade;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * This player's own moves: predicts travel and key windows. Charges and air phases also predict the
 * visible cut. {@link Prediction} does the reckoning. Only on the game's main thread.
 */
public final class OwnMove {
    private static final double NEVER = -1.0E9;

    @Nullable private static LocalPlayer player;
    @Nullable private static Prediction own;
    private static int number;
    private static Steering lastKeys;
    private static boolean cutting;
    private static boolean dodging;

    // From when on the hands are free, after a roll or for another weapon.
    private static double rolled = NEVER;
    private static double rollUsed = NEVER;
    private static double blocked = NEVER;
    private static double locked = NEVER;
    private static double guardUntil = NEVER;

    private OwnMove() {}

    public static void shieldAttack(LocalPlayer player) {
        if (!ClientPlayNetworking.canSend(InputMessage.TYPE)) return;
        of(player);
        send(
                player,
                new InputMessage(
                        ++number,
                        InputMessage.Kind.STEER,
                        steering().code(),
                        !player.onGround()
                                ? InputMessage.SHIELD_DROP
                                : Minecraft.getInstance().options.keySprint.isDown()
                                        ? InputMessage.SHIELD_SPRINT
                                        : InputMessage.SHIELD_ATTACK));
    }

    private static void send(LocalPlayer player, InputMessage message) {
        if (Live.on()) ClientTrace.key(player, message);
        ClientPlayNetworking.send(message);
    }

    /**
     * The player pressed, held or let go of the attack key, see {@code MoveKeys}.
     *
     * @return false if the server doesn't know such messages
     */
    public static boolean send(InputMessage.Kind kind, Steering held, int phase) {
        LocalPlayer now = Minecraft.getInstance().player;
        if (now == null || !ClientPlayNetworking.canSend(InputMessage.TYPE)) {
            return false;
        }
        Prediction prediction = of(now);
        int sent = ++number;
        // The server has to know which item is held before it hears of the press.
        ((MultiPlayerGameModeAccessor) Minecraft.getInstance().gameMode)
                .slop_combat$sendCarriedItem();
        InputMessage message = new InputMessage(sent, kind, held.code(), phase);
        send(now, message);
        if (kind == InputMessage.Kind.RELEASE && phase != 0) {
            if (phase < 0) {
                prediction.cancelCharge(sent);
                ClientRuns.end(now.getId());
            } else prediction.release(sent, message.fraction());
            started();
            return true;
        }
        if (kind == InputMessage.Kind.HOLD) prediction.phase(message.fraction());
        lastKeys = held;
        double free = Math.max(rolled, locked);
        if (kind == InputMessage.Kind.PRESS) prediction.down();
        reads(now, kind)
                .ifPresent(input ->
                        prediction.press(input, held, sent, free, () -> ask(now, input, held)));
        started();
        return true;
    }

    /**
     * The player pressed the key of one of the weapon's abilities. Whoever reads the keys asks
     * {@code AbilityData.slot} first: without an ability there, the key does what it always did.
     *
     * @param slot which, from 1
     * @return whether the server was asked. Not while it rests or is locked, or without an ability
     */
    public static boolean ability(int slot, Steering held) {
        LocalPlayer now = Minecraft.getInstance().player;
        if (slot == 1
                && now != null
                && io.github.virtuouz.slop.combat.client.ClientTether.press(now)) return true;
        if (now == null || !ClientPlayNetworking.canSend(InputMessage.TYPE)) {
            return false;
        }
        ResourceLocation id = AbilityData.slot(now, slot).orElse(null);
        if (ClientRuns.now() < guardUntil
                || now.isUsingItem() && !(slot >= 2 && ShieldRules.braced(now))
                || ClientBlocks.isUp()
                || id == null
                || ClientAbilities.left(id) > 0
                || ClientAbilities.lock(AbilityData.kind(now)) > 0) {
            return false;
        }
        Ability ability = AbilityData.ability(now.registryAccess(), id).orElseThrow();
        Prediction prediction = of(now);
        int sent = ++number;
        // The server has to know which item is held before it hears of the press.
        ((MultiPlayerGameModeAccessor) Minecraft.getInstance().gameMode)
                .slop_combat$sendCarriedItem();
        send(now, new InputMessage(sent, InputMessage.Kind.ABILITY, held.code(), slot));
        lastKeys = held;
        prediction.steer(held);
        ability.move()
                .ifPresent(move ->
                        prediction.ability(
                                ability.sort() == Ability.Sort.WOVEN,
                                ability.sort() == Ability.Sort.ALONE,
                                sent,
                                Math.max(rolled, locked),
                                () -> wish(now, move, held)));
        started();
        return true;
    }

    private static Optional<Ask> wish(LocalPlayer player, ResourceLocation move, Steering held) {
        double now = ClientRuns.now();
        return Wish.of(
                player,
                move,
                held,
                rolled > rollUsed && now - rolled <= PlayerMoves.AFTER_ROLL,
                now - blocked <= PlayerMoves.AFTER_BLOCK);
    }

    /** The attack that the server makes of this, or empty if none is settled by it. */
    private static Optional<Graph.Input> reads(LocalPlayer player, InputMessage.Kind kind) {
        // Range and the last bite are server state. A guessed branch can put the arm on a different
        // path.
        if (io.github.virtuouz.slop.combat.client.effect.DartLine.equipped(player))
            return Optional.empty();
        return Weapon.of(player)
                .flatMap(weapon ->
                        switch (kind) {
                            case PRESS ->
                                    weapon.moves().heavy().isPresent()
                                            ? Optional.empty()
                                            : Optional.of(Graph.Input.LIGHT);
                            case RELEASE -> Optional.of(Graph.Input.LIGHT);
                            case HOLD -> Optional.of(Graph.Input.HEAVY);
                            case ABILITY, STEER -> Optional.empty();
                        });
    }

    private static Optional<Ask> ask(LocalPlayer player, Graph.Input input, Steering held) {
        double now = ClientRuns.now();
        return Wish.of(
                player,
                input,
                held,
                rolled > rollUsed && now - rolled <= PlayerMoves.AFTER_ROLL,
                now - blocked <= PlayerMoves.AFTER_BLOCK);
    }

    /**
     * A roll begins, and calls off the move. The server is asked with the roll itself, and may let
     * it wait for a blow, though this game no longer does.
     *
     * @param ticks how long it takes
     */
    public static void roll(int ticks) {
        dodging = false;
        lastKeys = null;
        rolled = ClientRuns.now() + ticks;
        if (own != null) {
            own.roll();
            ClientRuns.end(player.getId());
        }
    }

    public static boolean airReady(LocalPlayer body, Evade evade) {
        return of(body).airReady(evade);
    }

    public static void dodge(LocalPlayer body, Evade evade, int ticks, int number) {
        var prediction = of(body);
        prediction.dodge(evade, ticks, number);
        // Show a non-striking dodge with its first local step. Cuts still wait for confirmation.
        Run run = prediction.run();
        if (run != null && drawnDodge(run)) ClientRuns.set(body.getId(), run, prediction.stand());
        started();
    }

    static boolean drawnDodge(Run run) {
        return run.dodge() != null && run.dodge().drawn() && run.part().blows().isEmpty();
    }

    private static void dropDodge() {
        var seen = ClientRuns.of(player.getId());
        if (seen != null && seen.run() == own.run() && drawnDodge(seen.run()))
            ClientRuns.end(player.getId());
    }

    public static void exit(Evade evade, int ticks) {
        if (own != null && player != null && !ClientBlocks.isUp()) {
            own.steer(steering());
            own.exit(evade, ticks);
            started();
        }
    }

    public static void correctRoll(int delta) {
        rolled += delta;
    }

    public static void stockRoll() {
        if (own != null && own.run() != null && own.run().dodge() != null) {
            dropDodge();
            own.stop();
            started();
        }
    }

    /** The server didn't let the player roll: the move goes on. */
    public static void rollRefused() {
        dodging = false;
        rolled = NEVER;
        if (own != null) {
            dropDodge();
            own.rollRefused();
            started();
        }
    }

    static void answeredBlock() {
        blocked = NEVER;
    }

    /** Somebody's block stopped a hit perfectly. The next move may come out of that. */
    public static void perfectBlock(Object by) {
        if (by == Minecraft.getInstance().player) {
            blocked = ClientRuns.now();
        }
    }

    /**
     * Another weapon in the hand. It can't strike sooner than the last one could have.
     *
     * @param busy how many ticks that still takes
     */
    public static void changed(double busy) {
        dodging = false;
        locked = Math.max(locked, ClientRuns.now() + busy);
        if (own != null) {
            own.stop();
            ClientRuns.end(player.getId());
        }
    }

    public static void guard(double remaining) {
        dodging = false;
        guardUntil = ClientRuns.now() + remaining;
        rolled = NEVER;
        blocked = NEVER;
        if (own != null) {
            own.guard();
            ClientRuns.end(player.getId());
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
        started();
        return carried;
    }

    /** At the end of a tick. */
    static void tick(@Nullable LocalPlayer now, long tick) {
        if (now == null) {
            player = null;
            own = null;
            LookTurn.tick(null, null);
            return;
        }
        Prediction prediction = of(now);
        Run running = prediction.run();
        if (running != null && Rules.trial(running)
                || ClientRolls.steeringReply()
                || ShieldRules.braced(now)) {
            Steering keys = steering();
            boolean attack =
                    running != null
                            && running.dodge() != null
                            && !running.dodge().optional().isEmpty()
                            && Minecraft.getInstance().options.keyAttack.isDown()
                            && Minecraft.getInstance().screen == null;
            if ((!keys.equals(lastKeys) || attack != cutting)
                    && ClientPlayNetworking.canSend(InputMessage.TYPE)) {
                cutting = attack;
                send(
                        now,
                        new InputMessage(
                                ++number, InputMessage.Kind.STEER, keys.code(), attack ? 1 : 0));
                lastKeys = keys;
            }
            prediction.steer(keys);
        } else lastKeys = null;
        prediction.tick(tick);
        LookTurn.tick(now, prediction);
        if (!now.isAlive()) {
            prediction.stop();
            ClientRuns.end(now.getId());
        }
        started();
    }

    /** Off the server, which forgets the numbers too. */
    static void forget() {
        player = null;
        own = null;
        guardUntil = NEVER;
        number = 0;
        rolled = rollUsed = blocked = locked = NEVER;
    }

    /** Whether this is the player whose moves are reckoned here. */
    static boolean is(int entity) {
        return player != null && player.getId() == entity;
    }

    static void told(EndMessage message) {
        if (own != null) {
            own.told(message);
            started();
        }
    }

    static void met(ContactMessage message) {
        if (own != null) {
            own.met(message.contact(), message.hurt());
            started();
        }
    }

    /** After death and in another dimension the game has a new body. */
    private static Prediction of(LocalPlayer now) {
        if (own == null || player != now) {
            dodging = cutting = false;
            player = now;
            own =
                    new Prediction(
                            now,
                            Crowd.of(now),
                            id -> MoveData.plan(now.registryAccess(), id),
                            ClientRuns.now());
        }
        return own;
    }

    /** Input, jumping and recovery use our movement clock even while the blade waits. */
    public static @Nullable Run predicted(Player body) {
        return player == body && own != null ? own.run() : null;
    }

    public static boolean waiting(Player body) {
        return player == body && own != null && own.waiting();
    }

    private static void started() {
        Run run = own.run();
        var shown = ClientRuns.of(player.getId());
        if (run == null && shown != null && shown.run().airPhase() != null)
            ClientRuns.end(player.getId());
        if (own.showCharge() || run != null && run.airPhase() != null) {
            if (shown == null || shown.run() != run)
                ClientRuns.set(player.getId(), run, own.stand());
        }
        if (dodging && run != null && run.dodge() == null) {
            ClientRolls.linked();
            rolled = run.start();
        }
        dodging = run != null && run.dodge() != null;
        if (own.run() != null && own.run().start() >= Math.max(rolled, blocked)) {
            rollUsed = rolled;
            blocked = NEVER;
        }
    }

    @Nullable
    static Prediction prediction() {
        return own;
    }

    public static Steering steering() {
        var options = Minecraft.getInstance().options;
        return Steering.of(
                (options.keyUp.isDown() ? 1 : 0) - (options.keyDown.isDown() ? 1 : 0),
                (options.keyLeft.isDown() ? 1 : 0) - (options.keyRight.isDown() ? 1 : 0));
    }

    @Nullable
    public static Set<Profile.Condition> visual(LocalPlayer actor, double plungeHeight) {
        return actor == player && own != null ? own.visual(steering(), plungeHeight) : null;
    }
}
