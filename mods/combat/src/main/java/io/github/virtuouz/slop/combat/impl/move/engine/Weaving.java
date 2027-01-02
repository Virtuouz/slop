package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Combos;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.ability.Ability;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.ability.Deeds;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Result;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.move.travel.WorldRoom;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * A player's abilities among their moves, on the server: when a press counts, when the ability
 * begins, and how the combo goes on after it. See "Abilities" in {@code docs/combat-engine.md}.
 * {@link PlayerMoves} asks here at a few places and knows nothing else of abilities.
 */
final class Weaving {
    /**
     * A press that counted and waits: for the end of the node that runs, or for the hands to be
     * free.
     *
     * @param input the number of its message
     * @param kind the kind of weapon it belongs to
     */
    record Kept(
            int input,
            ResourceLocation id,
            Ability ability,
            ResourceLocation kind,
            Steering held,
            Grip grip,
            int slot,
            Rules.Order order,
            @Nullable Inbox.Receipt receipt) {}

    /**
     * An ability whose move runs.
     *
     * @param left the node it hands back to, as it ended, or null if nothing goes on after it
     * @param action the number of its action
     */
    record Running(
            ResourceLocation id,
            Ability ability,
            ResourceLocation kind,
            @Nullable Run left,
            int action,
            double start,
            @Nullable Rules.Facts facts) {}

    /**
     * An ability's move that is over.
     *
     * @param back what a press goes on from, or null
     */
    record Ended(@Nullable Run back) {}

    private Weaving() {}

    /** A key of an ability was pressed. Returns whether it counted. */
    static boolean press(ServerPlayer player, PlayerMoves.State state, InputMessage message) {
        ResourceLocation id = AbilityData.slot(player, message.slot()).orElse(null);
        if (id == null) return Inbox.refuse(player, "no_ability");
        if (state.ability != null) return Inbox.refuse(player, "ignored");
        if (!PlayerMoves.may(player))
            return Inbox.refuse(player, PlayerMoves.recovering(player) ? "recovery" : "busy");
        Ability ability = AbilityData.ability(player.registryAccess(), id).orElseThrow();
        ResourceLocation kind = AbilityData.kind(player);
        if (Cooldowns.left(player, id, ability) > 0) return Inbox.refuse(player, "cooldown");
        if (!WeaponRule.held(player).canBegin(player, id)) return Inbox.refuse(player, "target");
        if (Cooldowns.locked(player, kind)) return Inbox.refuse(player, "swap_lock");
        Run run = Engine.of(player).orElse(null);
        boolean alone = ability.sort() == Ability.Sort.ALONE;
        if (alone && (run != null || state.last != null)) {
            return false;
        }
        if (ability.move().isEmpty()) {
            if (PlayerMoves.now(player) + PlayerMoves.EPSILON < Rolls.endsAt(player)) {
                return false;
            }
            // It begins at the press, and whatever runs doesn't notice.
            player.resetLastActionTime();
            Deeds.begin(player, id, ability, kind, false);
            Cooldowns.shut(player, kind);
            return true;
        }
        Run from = run == null ? state.last : run;
        boolean trial = from != null && Rules.trial(from);
        double now = PlayerMoves.now(player);
        Rules.Order order =
                new Rules.Order(
                        Profile.Request.ABILITY,
                        Steering.of(message.held()),
                        now,
                        now,
                        ability.move().orElseThrow());
        if (trial && (state.rolling || !Double.isFinite(order.due(from)))) return false;
        if (run != null) {
            if (state.body == null || !state.body.grip.holds(player)) {
                return false;
            }
            // The attack key's press for this node gives way.
            if (!trial) {
                Engine.unpress(player);
                state.counted = null;
            }
        }
        if (trial) state.movement.steer(order.keys());
        else state.forgetKeys();
        state.ability =
                new Kept(
                        message.number(),
                        id,
                        ability,
                        kind,
                        Steering.of(message.held()),
                        Grip.of(player, DualWielding.of(player).isPresent()),
                        message.slot(),
                        order,
                        trial ? Inbox.retain(player) : null);
        player.resetLastActionTime();
        return run != null || go(player, state, true);
    }

    /**
     * Begins the ability that waits, if no move runs and the hands are free.
     *
     * @param pressed whether its press is being answered just now
     * @return false if nothing comes of it
     */
    static boolean go(ServerPlayer player, PlayerMoves.State state, boolean pressed) {
        Kept kept = state.ability;
        if (!kept.grip.holds(player) || !PlayerMoves.may(player)) {
            cancel(state, Result.CANCELED);
            return false;
        }
        double now = PlayerMoves.now(player) + PlayerMoves.EPSILON;
        if (Engine.of(player).isPresent()
                || now < Rolls.endsAt(player)
                || now < state.lockedUntil
                || now < Swings.freeAt(player)) {
            return true;
        }
        // In the time after a move it still goes on from that one.
        PlayerMoves.Body body = state.last == null ? null : state.ended;
        if (kept.receipt != null) {
            if (body == null) {
                cancel(state, Result.EXPIRED);
                return false;
            }
            Run next = pick(body, state.last, PlayerMoves.now(player));
            if (next == null) return false;
            state.ended = null;
            state.last = null;
            state.body = body;
            Swings.leave(player);
            if (Engine.start(body, next)) return true;
            state.woven = null;
            return false;
        }
        return start(player, state, body, state.last, PlayerMoves.now(player), pressed);
    }

    static void cancel(PlayerMoves.State state, Result result) {
        Kept kept = state.ability;
        state.ability = null;
        if (kept != null && kept.receipt != null)
            Inbox.complete(state.player, kept.receipt, result);
    }

    /** Only a legal ability displaces the first attack. Recheck the exact slot at yield. */
    @Nullable
    static Run pick(PlayerMoves.Body body, Run from, double at) {
        var player = body.player;
        var state = body.state;
        Kept kept = state.ability;
        if (!Inbox.current(player, kept.receipt)
                || !kept.grip.holds(player)
                || !PlayerMoves.may(player)
                || !AbilityData.slot(player, kept.slot).equals(Optional.of(kept.id))
                || !WeaponRule.held(player).canBegin(player, kept.id)
                || Cooldowns.left(player, kept.id, kept.ability) > 0
                || Cooldowns.locked(player, kept.kind)) {
            cancel(state, Result.REFUSED);
            return null;
        }
        Run next = Rules.link(player, from, kept.order, at, body.facts).orElse(null);
        if (next == null) {
            cancel(state, Result.REFUSED);
            return null;
        }
        cancel(state, Result.ACCEPTED);
        state.answer(Result.SUPERSEDED);
        state.forgetKeys();
        state.counted = null;
        Run left = kept.ability.sort() == Ability.Sort.WOVEN ? from : null;
        state.woven =
                new Running(kept.id, kept.ability, kept.kind, left, next.action(), at, body.facts);
        return next;
    }

    /**
     * Begins the ability's move.
     *
     * @param body the combo it comes out of, or null
     * @param left the node that it hands back to if it is woven, or null
     * @param at when
     * @param pressed whether its press is being answered just now, which says no by itself
     */
    private static boolean start(
            ServerPlayer player,
            PlayerMoves.State state,
            @Nullable PlayerMoves.Body body,
            @Nullable Run left,
            double at,
            boolean pressed) {
        Kept kept = state.ability;
        state.ability = null;
        // Right after switching, the attributes are still the old item's.
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        Run run = begun(player, state, kept, at).orElse(null);
        PlayerMoves.Body with =
                body != null
                        ? body
                        : new PlayerMoves.Body(player, state, weapon(player), kept.grip);
        if (run == null || !with.able(run)) {
            if (!pressed) {
                // Their game may have begun it by itself.
                Sync.send(
                        player,
                        new EndMessage(player.getId(), kept.input, state.action + 1, End.REFUSED));
            }
            return false;
        }
        Swings.leave(player);
        double rolled = Rolls.endsAt(player);
        boolean woven = kept.ability.sort() == Ability.Sort.WOVEN;
        PlayerMoves.Body before = state.body;
        state.woven =
                new Running(
                        kept.id,
                        kept.ability,
                        kept.kind,
                        woven ? left : null,
                        run.action(),
                        at,
                        null);
        state.body = with;
        state.counted = null;
        // A combo that gets its node back goes on after it: nothing tells of its end here.
        PlayerMoves.Body on = woven && left != null ? state.ended : null;
        if (on != null) {
            state.ended = null;
        }
        state.forgetLast();
        if (!Engine.start(with, run)) {
            state.woven = null;
            state.body = before;
            if (on != null) {
                Combos.over(player, on.phrase, false);
            }
            return false;
        }
        state.rollUsed = rolled;
        state.blockedAt = PlayerMoves.NEVER;
        return true;
    }

    /** The ability's run, if it may still begin and its move has a way in. */
    private static Optional<Run> begun(
            ServerPlayer player, PlayerMoves.State state, Kept kept, double at) {
        if (!kept.grip.holds(player)
                || !PlayerMoves.may(player)
                || Engine.of(player).isPresent()
                || !AbilityData.slots(player).contains(Optional.of(kept.id))
                || !WeaponRule.held(player).canBegin(player, kept.id)
                || Cooldowns.left(player, kept.id, kept.ability) > 0
                || Cooldowns.locked(player, kept.kind)) {
            return Optional.empty();
        }
        ResourceLocation move = kept.ability.move().orElseThrow();
        long now = PlayerMoves.now(player);
        double rolled = Rolls.endsAt(player);
        int action = state.action + 1;
        return Wish.of(
                        player,
                        move,
                        kept.held,
                        rolled > state.rollUsed && now - rolled <= PlayerMoves.AFTER_ROLL,
                        now - state.blockedAt <= PlayerMoves.AFTER_BLOCK)
                .flatMap(ask ->
                        MoveData.plan(player.registryAccess(), move)
                                .flatMap(plan ->
                                        Rules.beginAbility(
                                                player,
                                                action,
                                                plan,
                                                ask,
                                                at,
                                                run ->
                                                        Leap.room(
                                                                run,
                                                                Travel.stand(player),
                                                                new WorldRoom(player)))))
                .filter(Run::entersInTime);
    }

    /** What the player holds, also if it has no moves of its own or isn't a weapon at all. */
    private static Weapon weapon(ServerPlayer player) {
        return Weapon.of(player)
                .orElseGet(() -> {
                    Optional<DualWielding.Pair> pair = DualWielding.of(player);
                    Optional<Movesets.Found> found =
                            pair.map(DualWielding.Pair::weapon)
                                    .or(() ->
                                            Movesets.of(
                                                    player.registryAccess(),
                                                    player.getMainHandItem()));
                    return new Weapon(
                            found.map(Movesets.Found::id).orElseGet(() -> AbilityData.kind(player)),
                            found.map(Movesets.Found::moveset).orElse(null),
                            pair,
                            null);
                });
    }

    /**
     * An action begins. If it is an ability's, the ability begins with it.
     *
     * @return whether it is
     */
    static boolean begins(PlayerMoves.Body body, Run run) {
        Running woven = body.state.woven;
        if (woven == null || woven.action != run.action()) {
            return false;
        }
        Deeds.begin(body.player, woven.id, woven.ability, woven.kind, true);
        return true;
    }

    /** A blow hurt somebody. */
    static void struck(
            PlayerMoves.Body body, Run run, Graph.Blow blow, PlayerStrikes.Result result) {
        Running woven = body.state.woven;
        if (body.borrowed && woven != null && woven.action == run.action()) {
            Runnable effect =
                    () ->
                            Deeds.hit(
                                    body.player,
                                    woven.id,
                                    woven.ability,
                                    woven.kind,
                                    blow.id(),
                                    result.owner(),
                                    result.loss());
            var credit = result.credit();
            if (credit == null) effect.run();
            else if (credit.proc() > 0)
                HitShare.during(body.player, credit.proc(), credit.resource(), effect);
        }
    }

    /**
     * A move is over, however. If it was an ability's, the lock begins and what lasted as long as
     * the move ends.
     *
     * @return what is left of the ability, or null if the move wasn't one's
     */
    @Nullable
    static Ended ended(PlayerMoves.Body body, Run run, End end) {
        Running woven = body.state.woven;
        if (woven == null || woven.action != run.action()) {
            return null;
        }
        body.state.woven = null;
        States.moveOver(body.player.getUUID());
        if (end == End.DONE) {
            Deeds.end(body.player, woven.id, woven.ability, woven.kind);
        }
        Cooldowns.shut(body.player, woven.kind);
        if (end != End.DONE) return new Ended(null);
        if (woven.facts != null) {
            if (woven.left == null) return new Ended(null);
            body.facts = woven.facts;
            return new Ended(Rules.resume(woven.left, run.action(), run.end() - woven.start));
        }
        return new Ended(woven.left == null ? null : Rules.handedBack(woven.left, run));
    }

    /**
     * A move ran its course. If an ability's press waited for that, the ability begins exactly at
     * that moment.
     *
     * @param ability what the move was, if it was an ability's itself
     * @return whether it began
     */
    static boolean follows(PlayerMoves.Body body, Run run, @Nullable Ended ability) {
        if (body.state.ability == null) {
            return false;
        }
        // Several abilities in a row hand the same node on.
        Run left = ability == null ? run : ability.back();
        return start(body.player, body.state, body, left, run.end(), false);
    }
}
