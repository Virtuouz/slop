package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Evade;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage.Protection;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import io.github.virtuouz.slop.combat.impl.net.RollReply;
import io.github.virtuouz.slop.combat.impl.net.RollSettingsMessage;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.RollChange;
import io.github.virtuouz.slop.core.api.combat.RollMotion;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server's side of rolling. It decides when a roll starts, what it costs and what it keeps off.
 * A stock tumble moves as walking does. An authored roll moves through the same server step and
 * collision checks as an attack.
 */
public final class Rolls {
    /** A roll may start this many ticks after the player last stood or swam. */
    private static final int GROUND_GRACE = 4;

    private static final int LOGGED_REFUSALS = 20;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();
    private static final Map<UUID, RollSettingsMessage> SENT = new HashMap<>();

    private Rolls() {}

    private static final class State {
        // The last roll. Without one, the player is null.
        @Nullable ServerPlayer player;
        @Nullable ServerLevel level;
        long start;
        int ticks;
        Protection protection = Protection.NONE;
        int paidNumber;
        @Nullable EvadeGrant grant;
        @Nullable Evade evade;
        boolean spent;
        boolean started;
        int restTicks;
        int recovery;
        boolean linked;
        // Whether the last roll followed another one at once.
        boolean second;
        boolean over = true;
        boolean canceled;
        long groundedAt = Long.MIN_VALUE / 2;
        int lastNumber;
        // A roll that waits until a blow has landed.
        @Nullable Waiting waiting;
        int refused;

        long elapsed(ServerPlayer now) {
            return now.server.getTickCount() - start;
        }

        boolean rolls(ServerPlayer now) {
            return !canceled && !linked && sameLife(now);
        }

        boolean sameLife(ServerPlayer now) {
            return player == now && now.serverLevel() == level && now.isAlive();
        }

        boolean rested(long now) {
            return player == null || now >= start + ticks + restTicks;
        }

        /** Whether a roll may follow the last one at once. There is never a third. */
        boolean allowsSecond(ServerPlayer now) {
            return !second && elapsed(now) >= ticks && RollChange.of(now).second();
        }
    }

    private static TraceEvent.Protection span(State state) {
        return new TraceEvent.Protection(
                state.protection.start(), state.protection.last(), state.start + state.ticks);
    }

    public static void intercepted(ServerPlayer player, String source) {
        if (!Live.on()) return;
        State state = protectedRoll(player);
        if (state != null) Live.server(player).row(TraceEvent.Kind.DEFENSE, source, span(state));
    }

    private record Waiting(int number, Vec3 direction) {}

    public static void register() {
        Rolling.provide(player -> player instanceof ServerPlayer server && busy(server));
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.ROLLS.server(
                        server -> server.getPlayerList().getPlayers().forEach(Rolls::tick)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PLAYERS.remove(handler.player.getUUID());
            SENT.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLAYERS.clear();
            SENT.clear();
        });
    }

    /** Whether the player is in a roll. Only the server knows: false in the player's own game. */
    public static boolean isRolling(Player player) {
        State state = player instanceof ServerPlayer server ? PLAYERS.get(server.getUUID()) : null;
        return state != null
                && state.rolls((ServerPlayer) player)
                && state.elapsed((ServerPlayer) player) < state.ticks;
    }

    /**
     * For swings: rolling, but for the last tick, so that an attack sent as the roll ended isn't
     * turned down for arriving a little early.
     */
    static boolean busy(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null
                && state.rolls(player)
                && state.elapsed(player) < state.ticks + state.recovery - 1;
    }

    /**
     * When the last roll is over, also one that still runs, or long ago. One that ended with a
     * death or in another world doesn't count.
     */
    public static double endsAt(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null && state.rolls(player) ? state.start + state.ticks : -1.0E9;
    }

    /** Whether a roll keeps damage and everything that comes with a hit off this entity now. */
    public static boolean protects(Entity entity) {
        if (entity instanceof LivingEntity living && States.untouchable(living)) {
            return true;
        }
        return entity instanceof ServerPlayer player && protectedRoll(player) != null;
    }

    /** Keep the last paid span for snapshots, including a late observer. */
    public static Protection protection(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null && state.sameLife(player) ? state.protection : Protection.NONE;
    }

    private static @Nullable State protectedRoll(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null
                        && state.rolls(player)
                        && state.protection.covers(player.server.getTickCount())
                ? state
                : null;
    }

    static void intercepted(ServerPlayer player, Entity attacker) {
        State state = protectedRoll(player);
        if (state == null || state.grant != null) {
            return;
        }
        state.grant =
                new EvadeGrant(
                        state.paidNumber,
                        attacker.getId(),
                        Math.max(state.ticks, (int) (state.protection.last() - state.start)));
        if (Live.on())
            Live.server(player).row(TraceEvent.Kind.GRANT, "perfect_dodge", state.grant.detail());
        if (ServerPlayNetworking.canSend(player, EvadeGrant.TYPE)) {
            ServerPlayNetworking.send(player, state.grant);
        }
    }

    /** Keep the interception even after spending so later blows cannot rearm it. */
    public static @Nullable EvadeGrant perfectDodge(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null
                        && state.sameLife(player)
                        && !state.spent
                        && state.grant != null
                        && state.grant.live(state.paidNumber, state.elapsed(player))
                ? state.grant
                : null;
    }

    /**
     * The player's roll: what it costs, how long it takes, how far it goes and how long it
     * protects. Whatever changes a roll for one player belongs here.
     */
    private static RollConfig of(ServerPlayer player, @Nullable Evade evade) {
        var move = evade == null ? null : evade.dodge();
        RollConfig base =
                move == null
                        ? CombatConfig.get().roll()
                        : new RollConfig(
                                move.cost(),
                                move.protectThrough() / 20.0,
                                move.ticks() / 20.0,
                                0,
                                move.rest() / 20.0);
        double cost = ArmorWeight.of(player).rollCost() * RollChange.of(player).cost();
        return base.costing(cost);
    }

    private static @Nullable Evade select(ServerPlayer player, Vec3 direction) {
        var movement = PlayerMoves.movement(player);
        boolean air =
                !Knockdown.active(player)
                        && !player.isInWater()
                        && !player.isInLava()
                        && (movement == null ? !grounded(player) : !movement.supported(player));
        return Evade.select(player, direction, air);
    }

    private static boolean allowed(ServerPlayer player, State state, @Nullable Evade evade) {
        if (evade != null && evade.selected().air()) {
            var movement = PlayerMoves.movement(player);
            return movement == null
                    || movement.ready(evade.bundle().root().profile().rules().orElseThrow());
        }
        return grounded(player) || player.server.getTickCount() - state.groundedAt <= GROUND_GRACE;
    }

    /**
     * A request to roll toward {@code x, z}. Returns whether it was accepted. The protection runs
     * from this moment.
     */
    public static boolean roll(ServerPlayer player, int number, float x, float z) {
        Parts.ROLLS.enter();
        try {
            return rollUnmeasured(player, number, x, z);
        } finally {
            Parts.ROLLS.exit();
        }
    }

    private static boolean rollUnmeasured(ServerPlayer player, int number, float x, float z) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        Vec3 direction = new Vec3(x, 0, z);
        long now = player.server.getTickCount();
        String reason = null;
        if (number <= state.lastNumber) reason = "ignored";
        else if (!Float.isFinite(x) || !Float.isFinite(z) || direction.lengthSqr() < 1.0E-4)
            reason = "invalid_steering";
        else if (!mayRoll(player)) reason = "inactive";
        else if (!Knockdown.active(player) && !state.rested(now) && !state.allowsSecond(player))
            reason = "recovery";
        else if (state.waiting != null) reason = "ignored";
        else if (Swings.committed(player) || PlayerMoves.mayRoll(player).isEmpty())
            reason = "committed";
        if (reason != null) {
            refused(player, state);
            reply(player, new RollReply(number, false, false));
            return Inbox.refuse(player, reason);
        }
        if (PlayerMoves.mayRoll(player).getAsDouble() > now) {
            var evade = select(player, direction);
            if (!allowed(player, state, evade)) {
                reply(player, new RollReply(number, false, false));
                return Inbox.refuse(player, "airborne");
            }
            // The move must not end for a roll that can't be paid.
            if (Staminas.get(player) < of(player, evade).cost()) {
                reply(player, new RollReply(number, false, true));
                return Inbox.refuse(player, "stamina");
            }
            state.lastNumber = number;
            state.waiting = new Waiting(number, direction);
            PlayerMoves.roll(player);
            return true;
        }
        return begin(player, state, number, direction);
    }

    /** End protection and the dash. Keep the rest clock and any dodge already earned. */
    public static void guard(ServerPlayer player) {
        if (Live.on()) {
            State before = PLAYERS.get(player.getUUID());
            if (before != null && before.waiting != null)
                Live.server(player)
                        .row(TraceEvent.Kind.CANCEL, "waiting_roll", new TraceEvent.Marker());
            if (isRolling(player))
                Live.server(player).row(TraceEvent.Kind.CANCEL, "roll", span(before));
        }
        moveOver(player, false);
        State state = PLAYERS.get(player.getUUID());
        if (state == null || !state.rolls(player)) return;
        if (isRolling(player)) Sync.rollEvent(player, state.paidNumber, "guard");
        state.canceled = true;
        stopProtection(player, state);
        end(player, state);
        RollMotion.route(player, (body, blocks) -> RollMotion.Result.DECLINED);
    }

    private static void stopProtection(ServerPlayer player, State state) {
        state.protection =
                new Protection(
                        state.protection.start(),
                        Math.min(state.protection.last(), player.server.getTickCount() - 1L));
    }

    /** A move is over, and a roll may have waited for that. */
    public static void moveOver(ServerPlayer player, boolean rolled) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null || state.waiting == null) {
            return;
        }
        Waiting waiting = state.waiting;
        state.waiting = null;
        if (rolled && mayRoll(player)) {
            begin(player, state, waiting.number, waiting.direction);
        } else {
            reply(player, new RollReply(waiting.number, false, false));
        }
    }

    private static boolean begin(ServerPlayer player, State state, int number, Vec3 direction) {
        // Recovery from a fall starts a fresh roll even if the previous roll's
        // vulnerable tail was what got caught. It still pays the full cost.
        boolean second = !Knockdown.active(player) && !state.rested(player.server.getTickCount());
        if (second && !state.allowsSecond(player)) {
            // It waited for a blow, and the weapon that allowed it is gone.
            reply(player, new RollReply(number, false, false));
            return false;
        }
        var evade = select(player, direction);
        if (!allowed(player, state, evade)) {
            reply(player, new RollReply(number, false, false));
            return Inbox.refuse(player, "airborne");
        }
        RollConfig config = of(player, evade);
        if (!Staminas.spend(player, config.cost())) {
            // Not counted as odd: the player's bar may have been a moment ahead.
            reply(player, new RollReply(number, false, true));
            return Inbox.refuse(player, "stamina");
        }
        Knockdown.rolled(player);
        player.resetLastActionTime();
        Swings.cancelForRoll(player);
        if (player.getUseItem().getItem() instanceof DrawnBow) {
            player.stopUsingItem();
        }
        PlayerMoves.roll(player);
        // A roll ends a block, a weapon's or a shield's.
        Blocks.lower(player);
        Blocks.rolled(player, config.ticks());
        direction = direction.normalize();
        end(player, state);
        state.lastNumber = number;
        state.refused = 0;
        state.player = player;
        state.level = player.serverLevel();
        state.start = player.server.getTickCount();
        state.ticks = config.ticks();
        state.linked = false;
        state.recovery = evade != null && evade.dodge() != null ? evade.dodge().after() : 0;
        state.paidNumber = number;
        state.grant = null;
        state.spent = state.started = false;
        state.evade = evade;
        int protectFrom = evade != null && evade.dodge() != null ? evade.dodge().protectFrom() : 0;
        Sync.rollDirection(player, (float) direction.x, (float) direction.z);
        // Half the protection and the rest of both: whoever rolled too early is still caught.
        int duration = (config.protectedTicks() - protectFrom) / (second ? 2 : 1);
        // Zero disables protection only when the final age itself is zero.
        int last = RollCurve.lastAge(protectFrom + duration);
        state.protection = new Protection(state.start + protectFrom, state.start + last);
        state.restTicks = config.restTicks() * (second ? 2 : 1);
        state.second = second;
        state.over = false;
        state.canceled = false;
        if (Live.on()) Live.server(player).row(TraceEvent.Kind.ROLL, "", span(state));
        reply(
                player,
                new RollReply(
                        number,
                        true,
                        false,
                        config.ticks(),
                        config.restTicks(),
                        evade != null && evade.dodge() != null,
                        state.recovery,
                        comparison(player, state, config)));
        if (!player.isInvisible()) {
            player.serverLevel()
                    .playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                            SoundSource.PLAYERS,
                            0.9F,
                            0.8F);
            dust(player, 8);
        }
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), direction);
        RollMotion.route(player, Rolls::trim);
        if (evade != null && evade.has(evade.selected())) Engine.finishRoll(player);
        stroke(player);
        return true;
    }

    private static String comparison(ServerPlayer player, State state, RollConfig active) {
        var base = of(player, null);
        double distance = active.distance();
        var evade = state.evade;
        if (evade != null && evade.dodge() != null) {
            var target =
                    evade.bundle()
                            .root()
                            .profile()
                            .rules()
                            .orElseThrow()
                            .binding()
                            .responses()
                            .get(evade.selected());
            var part = evade.bundle().plans().get(target.graph()).node(target.node());
            distance =
                    io.github.virtuouz.slop.combat.impl.move.Dodge.distance(
                            part.steer().getOrDefault(evade.direction(), part.step()));
        }
        return String.format(
                java.util.Locale.ROOT,
                "Roll %dt %.2fm %d-%d %.1f SP +%d / %d  |  Base %dt %.2fm 0-%d %.1f SP +0 / %d",
                state.ticks,
                distance,
                state.protection.start() - state.start,
                state.protection.last() - state.start,
                active.cost(),
                state.recovery,
                state.restTicks,
                base.ticks(),
                base.distance(),
                base.protectedTicks(),
                base.cost(),
                base.restTicks());
    }

    /** A predecessor can release the slot after the paid roll has started. */
    public static void stroke(ServerPlayer player) {
        State s = PLAYERS.get(player.getUUID());
        if (s == null
                || s.started
                || !s.rolls(player)
                || s.evade == null
                || !s.evade.has(s.evade.selected())
                || s.elapsed(player) != 0
                || Engine.of(player).isPresent()) return;
        s.started = true;
        PlayerMoves.respond(player, s.evade, s.evade.selected(), s.ticks);
    }

    public static double freeAt(ServerPlayer player) {
        var state = PLAYERS.get(player.getUUID());
        return state != null && state.rolls(player)
                ? state.start + state.ticks + state.recovery
                : -1e9;
    }

    public static void linked(ServerPlayer player) {
        var state = PLAYERS.get(player.getUUID());
        if (state != null && state.rolls(player)) {
            state.linked = true;
            stopProtection(player, state);
            end(player, state);
        }
    }

    public static void exit(ServerPlayer player, Evade evade) {
        State s = PLAYERS.get(player.getUUID());
        if (s == null
                || s.evade != evade
                || !s.rolls(player)
                || s.elapsed(player) != s.ticks
                || perfectDodge(player) == null
                || !evade.has(Response.PERFECT_DODGE)
                || !evade.grip().holds(player)) return;
        s.spent = true;
        PlayerMoves.respond(player, evade, Response.PERFECT_DODGE, s.ticks);
    }

    /** Take one bounded alternative to the drawn step, before any of it moves. */
    private static RollMotion.Result trim(ServerPlayer player, double blocks) {
        Run move = Engine.of(player).orElse(null);
        if (move == null || !Rules.trial(move)) return RollMotion.Result.DEFAULT;
        double limit =
                move.plan()
                        .profile()
                        .rules()
                        .orElseThrow()
                        .nodes()
                        .get(move.node())
                        .motion()
                        .trim();
        double distance = Math.min(blocks, limit);
        if (distance <= 0
                || !Steps.may(player)
                || move.part().flight().isPresent()
                || move.part().pass().isPresent()) return RollMotion.Result.DECLINED;
        double length = 0;
        Vec3 previous = move.stepped(move.start());
        for (var key : move.step()) {
            double at = move.time(key.tick());
            if (at <= move.start()) continue;
            Vec3 next = move.stepped(at);
            length += next.subtract(previous).horizontalDistance();
            previous = next;
        }
        if (length < 1e-6 || length >= distance) return RollMotion.Result.DECLINED;
        Walk.trim(player, move, distance / length);
        return RollMotion.Result.TAKEN;
    }

    private static boolean mayRoll(ServerPlayer player) {
        if (Rolling.replaced(player)) return false;
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping()
                && !Held.is(player)
                && Knockdown.mayRoll(player)
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isAutoSpinAttack()
                && !player.getAbilities().flying
                && player.containerMenu == player.inventoryMenu
                && (!player.isUsingItem()
                        || player.getUseItem().getItem() instanceof DrawnBow
                        || player.getUseItem().getUseAnimation() == UseAnim.BLOCK);
    }

    /** Whether the player stands, or did a moment ago, give or take what messages take. */
    static boolean stoodLately(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return player.onGround()
                || state != null && player.server.getTickCount() - state.groundedAt <= GROUND_GRACE;
    }

    private static boolean grounded(ServerPlayer player) {
        return Knockdown.active(player)
                || player.onGround()
                || player.isInWater()
                || player.isInLava();
    }

    private static void tick(ServerPlayer player) {
        settings(player);
        State state = PLAYERS.get(player.getUUID());
        if (grounded(player)) {
            if (state == null) {
                state = new State();
                PLAYERS.put(player.getUUID(), state);
            }
            state.groundedAt = player.server.getTickCount();
        }
        if (state != null && state.evade != null && !state.evade.grip().holds(player)) {
            state.evade = null;
        }
        if (Live.on()
                && state != null
                && state.grant != null
                && state.sameLife(player)
                && state.elapsed(player) == state.grant.lastAge() + 1L) {
            Live.server(player).row(TraceEvent.Kind.EXPIRE, "perfect_dodge", state.grant.detail());
        }
        if (state != null && (!state.rolls(player) || state.elapsed(player) >= state.ticks)) {
            end(player, state);
        }
        if (state == null || !state.rolls(player)) {
            return;
        }
        // Drags and pulls move players by setting their speed, which is sent next tick. Dropped
        // here, it never reaches the player's game.
        if (player.hurtMarked && protects(player)) {
            player.hurtMarked = false;
            player.setDeltaMovement(Vec3.ZERO);
        }
        long elapsed = state.elapsed(player);
        if (elapsed > 0 && elapsed < state.ticks && elapsed % 2 == 0 && !player.isInvisible()) {
            dust(player, 3);
        }
    }

    private static void end(ServerPlayer player, State state) {
        if (!state.over) {
            state.over = true;
            CombatSignals.ROLL_END.invoker().onRollEnd(player);
            if (state.evade != null && !state.evade.has(state.evade.selected()))
                exit(player, state.evade);
        }
    }

    /** What others see: dust from the ground, or a splash. */
    private static void dust(ServerPlayer player, int count) {
        // Authored lift and aerial dodges should not throw up clouds in midair.
        if (!grounded(player)) {
            State state = PLAYERS.get(player.getUUID());
            if (state != null && state.evade != null && state.evade.dodge() != null) return;
        }
        ServerLevel level = player.serverLevel();
        ParticleOptions particle = ParticleTypes.POOF;
        if (player.isInWater()) {
            particle = ParticleTypes.SPLASH;
        } else if (player.onGround()) {
            BlockState ground = level.getBlockState(player.getOnPos());
            if (!ground.isAir()) {
                particle = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            }
        }
        level.sendParticles(
                particle,
                player.getX(),
                player.getY() + 0.1,
                player.getZ(),
                count,
                0.25,
                0.05,
                0.25,
                0.02);
    }

    private static void settings(ServerPlayer player) {
        RollConfig config = of(player, null);
        RollSettingsMessage now =
                new RollSettingsMessage(
                        (float) config.cost(),
                        config.ticks(),
                        config.restTicks(),
                        (float) config.distance(),
                        RollChange.of(player).second(),
                        (float) (ArmorWeight.of(player).rollCost() * RollChange.of(player).cost()));
        if (!now.equals(SENT.get(player.getUUID()))
                && ServerPlayNetworking.canSend(player, RollSettingsMessage.TYPE)) {
            ServerPlayNetworking.send(player, now);
            SENT.put(player.getUUID(), now);
        }
    }

    private static void refused(ServerPlayer player, State state) {
        if (++state.refused % LOGGED_REFUSALS == 0 && state.refused <= 5 * LOGGED_REFUSALS) {
            SlopCombat.LOGGER.warn(
                    "Refused {} roll messages in a row from {}",
                    state.refused,
                    player.getGameProfile().getName());
        }
    }

    private static void reply(ServerPlayer player, RollReply reply) {
        if (ServerPlayNetworking.canSend(player, RollReply.TYPE)) {
            ServerPlayNetworking.send(player, reply);
        }
    }
}
