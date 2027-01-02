package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.FullCombo;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.Step;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.hit.MobMovement;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.HoldMessage;
import io.github.virtuouz.slop.combat.impl.net.StacksMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server's side of attacking. It decides everything: a player's game only asks to swing and
 * suggests what was hit. The damage itself is vanilla's {@code Player.attack}.
 */
public final class Swings {
    /** The speed modifier while swinging. */
    public static final ResourceLocation SLOW =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "swing");

    /** Enemies one swing hits at most. */
    private static final int MOST_ENEMIES = 16;

    /** A swing may start this many ticks before the last one ended. */
    private static final double EARLY = 1;

    /** A roll cancels a swing up to this many ticks before its hit. */
    public static final int CANCEL_TICKS = 2;

    /** Hits may arrive this many ticks around the hit moment, plus the ping, up to the second. */
    private static final int HIT_WINDOW = 3;

    private static final int WIDEST_HIT_WINDOW = 5;

    /** A target may be this far outside the shape, plus what it moved in the ping time. */
    private static final double LENIENCE = 0.75;

    private static final int MOST_PING_TICKS = 5;

    /** No entity's movement counts for more than this, however it moved. */
    private static final double MOST_MOVED = 3;

    /** More messages than this within a second are dropped unread. */
    private static final int MOST_MESSAGES = 60;

    private static final int LOGGED_REFUSALS = 20;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();

    /** The hit being done right now, for {@code PlayerMixin}. */
    @Nullable private static Blow blow;

    private Swings() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.SWINGS.server(
                        server -> server.getPlayerList().getPlayers().forEach(Swings::tick)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            slow(handler.player, 1);
            PLAYERS.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYERS.clear());
    }

    /** One player's fighting. */
    private static final class State {
        final SwingTimer timer = new SwingTimer();
        final Map<UUID, Double> mayHurtAgain = new HashMap<>();
        final Stacks stacks = new Stacks();
        int lastNumber;
        @Nullable Swing swing;
        @Nullable Swing previous;
        long messagesSince;
        int messages;
        int refused;
        // Whether the others see this player holding a heavy attack.
        boolean holding;
    }

    private static final class Swing {
        int number;
        int step;
        Attack attack;
        double length;
        long start;
        Grip grip;
        boolean heavy;
        Steering keys;
        ResourceLocation moveset;
        // With a weapon in each hand: the pair and whom the swing has hurt.
        @Nullable DualWielding.Pair pair;
        final Set<UUID> hurt = new HashSet<>();
        // What each enemy lost. Both weapons of a pair may hit the same one.
        final Map<LivingEntity, Float> impacts = new HashMap<>();
        @Nullable private Impacts.Aim aim;
        ServerLevel level;
        ServerPlayer player;
        double moveSpeed;
        // The step that carries the player, if it does: from where, and where to.
        @Nullable Step carries;
        Vec3 from;
        Vec3 way;
        // Whether something else moved the player meanwhile.
        boolean pushed;
        // This time through the light combo, and what a full one earns, if anything.
        @Nullable Stacks.Run run;
        @Nullable FullCombo reward;
        // Whether it hit an enemy.
        boolean struck;
        // Whether it is known that it hit none.
        boolean missed;
        boolean answered;
        boolean over;
        // The hits waiting for the hit moment, and where the attacker stood and looked.
        @Nullable List<Integer> waiting;
        Vec3 eyes;
        float yRot;
        float xRot;

        double hitsAt() {
            return start + attack.hitTick(length);
        }

        /** Asked for once the attacker's look at the hit moment is known. */
        Impacts.Aim aim() {
            if (aim == null) {
                int hand = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
                int shown = step;
                if (pair != null) {
                    hand *=
                            switch (pair.hand(step, heavy)) {
                                case OFF -> -1;
                                case MAIN -> 1;
                                case BOTH -> 0;
                            };
                    shown = pair.handStep(step, heavy);
                }
                aim =
                        Impacts.Aim.of(
                                yRot,
                                xRot,
                                SwingPose.of(attack, shown, heavy, length, false).orElse(null),
                                hand);
            }
            return aim;
        }
    }

    /** A request to swing without a movement key held. Returns whether it was accepted. */
    public static boolean attack(ServerPlayer player, int number, int kind) {
        return attack(player, number, kind, Steering.NONE);
    }

    /** A request to swing. Returns whether it was accepted. */
    public static boolean attack(ServerPlayer player, int number, int kind, Steering held) {
        Parts.SWINGS.enter();
        try {
            return attackUnmeasured(player, number, kind, held);
        } finally {
            Parts.SWINGS.exit();
        }
    }

    private static boolean attackUnmeasured(
            ServerPlayer player, int number, int kind, Steering held) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (flooded(player, state)) {
            return Inbox.refuse(player, "rate_limit");
        }
        player.resetLastActionTime();
        boolean heavy = kind == AttackMessage.HEAVY;
        ItemStack stack = player.getMainHandItem();
        // Right after switching, the attributes are still the old item's.
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        Optional<DualWielding.Pair> pair = DualWielding.of(player);
        Optional<Movesets.Found> weapon =
                pair.map(DualWielding.Pair::weapon)
                        .or(() -> Movesets.of(player.registryAccess(), stack));
        if (!canFight(player)
                || player.isUsingItem()
                || Blocks.isUp(player)
                || Rolls.busy(player)
                || (kind != AttackMessage.LIGHT && !heavy)
                || number <= state.lastNumber
                || weapon.isEmpty()
                || (heavy && weapon.get().moveset().heavy().isEmpty())
                || !stack.isItemEnabled(player.serverLevel().enabledFeatures())
                // Its presses go to its moves, never here too.
                || Weapon.of(player).isPresent()) {
            if (number <= state.lastNumber) Inbox.refuse(player, "ignored");
            else if (weapon.isEmpty()) Inbox.refuse(player, "no_weapon");
            else if (Blocks.isUp(player) || Rolls.busy(player) || player.isUsingItem())
                Inbox.refuse(player, "busy");
            return refuse(player, state, number, "not allowed");
        }
        Swing last = state.swing;
        if (last != null && !holds(player, last)) {
            state.timer.resetCombo();
        }
        long now = now(player);
        if (!state.timer.free(now, EARLY) || !PlayerMoves.free(player, EARLY)) {
            Inbox.refuse(player, "recovery");
            return refuse(player, state, number, "before the last swing ended");
        }
        // Paid as it starts: a swing that is cut short gives nothing back.
        if (heavy && !Staminas.spend(player, CombatConfig.get().heavyCost())) {
            // Not counted as odd: the player's bar may have been a moment ahead.
            reply(player, new SwingReply(number, false, 0, 0, true, false));
            return Inbox.refuse(player, "stamina");
        }
        double speed =
                pair.map(DualWielding.Pair::speed)
                        .orElseGet(() -> player.getAttributeValue(Attributes.ATTACK_SPEED));
        SwingTimer.Swing started =
                (heavy
                                ? state.timer.startHeavy(
                                        now, EARLY, weapon.get().moveset(), speed, held)
                                : state.timer.start(
                                        now,
                                        EARLY,
                                        weapon.get().id(),
                                        weapon.get().moveset(),
                                        speed,
                                        held))
                        .orElseThrow();
        state.lastNumber = number;
        state.refused = 0;
        Swing swing = new Swing();
        swing.number = number;
        swing.heavy = heavy;
        swing.step = started.step();
        swing.attack = started.attack();
        swing.length = started.length();
        swing.start = now;
        swing.grip = Grip.of(player, pair.isPresent());
        swing.keys = held;
        swing.pair = pair.orElse(null);
        swing.moveset = weapon.get().id();
        swing.level = player.serverLevel();
        swing.player = player;
        swing.moveSpeed = weapon.get().moveset().moveSpeed();
        if (!heavy) {
            swing.reward = weapon.get().moveset().fullCombo().orElse(null);
        }
        if (heavy) {
            Combos.breaks(player);
        } else if (swing.step > 0 && last != null && last.run != null) {
            // Later than the first only without a pause and with the same weapon.
            swing.run = last.run;
        } else {
            swing.run = new Stacks.Run(weapon.get().moveset().light().size());
            Combos.begins(player, swing.run);
        }
        if (swing.attack.step().isPresent() && Steps.may(player) && Rolls.stoodLately(player)) {
            swing.carries = swing.attack.step().get();
            swing.from = player.position();
            swing.way = swing.carries.goes().in(player.getYRot());
        }
        state.previous = last;
        state.swing = swing;
        slow(player, swing.moveSpeed);
        CombatSignals.SWING.invoker().onSwing(player, heavy);
        reply(player, accepted(swing, swing.carries != null));
        ActionMessage.showOthers(
                player,
                new ActionMessage(
                        player.getId(),
                        heavy ? ActionMessage.HEAVY : ActionMessage.LIGHT,
                        swing.step,
                        (float) swing.length,
                        started.way(),
                        0,
                        0));
        return true;
    }

    private static SwingReply accepted(Swing swing, boolean carries) {
        return new SwingReply(swing.number, true, swing.step, (float) swing.length, false, carries);
    }

    /**
     * A player draws back for a heavy attack, or stops it. The others get to see it, and nothing
     * else comes of it. Returns whether they are told.
     */
    public static boolean hold(ServerPlayer player, boolean down) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (flooded(player, state)) return Inbox.refuse(player, "rate_limit");
        if (down == state.holding) return Inbox.refuse(player, "ignored");
        if (down
                && (!canFight(player)
                        || player.isUsingItem()
                        || Blocks.isUp(player)
                        || Rolls.busy(player)
                        || !state.timer.free(now(player), EARLY + AttackKey.GRACE)
                        || !PlayerMoves.free(player, EARLY + AttackKey.GRACE)
                        || !hasHeavy(player))) {
            return false;
        }
        state.holding = down;
        ActionMessage.showOthers(player, new HoldMessage(player.getId(), down));
        return true;
    }

    private static boolean hasHeavy(ServerPlayer player) {
        return Weapon.of(player)
                .map(weapon -> weapon.moves().heavy().isPresent())
                .orElseGet(() ->
                        Movesets.of(player.registryAccess(), player.getMainHandItem())
                                .filter(found -> found.moveset().heavy().isPresent())
                                .isPresent());
    }

    /**
     * What a swing hit, as the player's game saw it. Returns whether the suggestion was taken up;
     * each entity is still checked on its own.
     */
    public static boolean hits(ServerPlayer player, int number, List<Integer> entities) {
        Parts.SWINGS.enter();
        try {
            return hitsUnmeasured(player, number, entities);
        } finally {
            Parts.SWINGS.exit();
        }
    }

    private static boolean hitsUnmeasured(ServerPlayer player, int number, List<Integer> entities) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (flooded(player, state)) {
            return Inbox.refuse(player, "rate_limit");
        }
        Swing swing =
                state.swing != null && state.swing.number == number
                        ? state.swing
                        : state.previous != null && state.previous.number == number
                                ? state.previous
                                : null;
        if (swing == null || swing.answered || swing.over || !stillSwinging(player, swing)) {
            refused(player, state, "hits without a swing");
            return Inbox.refuse(player, "no_swing");
        }
        long now = now(player);
        int window = Math.min(HIT_WINDOW + pingTicks(player), WIDEST_HIT_WINDOW);
        if (Math.abs(now - swing.hitsAt()) > window) {
            refused(player, state, "hits too early or too late");
            return Inbox.refuse(player, "outside_window");
        }
        swing.answered = true;
        if (!arrived(player, swing, now)) {
            refused(player, state, "moved further than the attack's step goes");
            return Inbox.refuse(player, "travel");
        }
        swing.waiting =
                List.copyOf(entities.subList(0, Math.min(entities.size(), HitsMessage.MOST)));
        swing.eyes = player.getEyePosition();
        swing.yRot = player.getYRot();
        swing.xRot = player.getXRot();
        // The player's game has drawn the hit by now. Waiting for the server's clock to say the
        // same tick would add one more.
        if (now >= swing.hitsAt() - EARLY) {
            land(state, swing);
        }
        return true;
    }

    /**
     * Whether the player is where the attack's step can have taken them. The movement itself is
     * their own game's, as a roll's is. If it doesn't fit, only the hits are lost: nobody is thrown
     * back for a bad connection.
     */
    private static boolean arrived(ServerPlayer player, Swing swing, long now) {
        return swing.carries == null
                || swing.pushed
                || player.hurtTime > 0
                || Steps.fits(
                        swing.carries,
                        swing.from,
                        swing.way,
                        player.position(),
                        now - swing.start + pingTicks(player) + EARLY,
                        player.getAttributeValue(Attributes.MOVEMENT_SPEED));
    }

    /** When the time of the last swing is over, also of one that another weapon began. */
    public static double freeAt(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state == null ? -1.0E9 : state.timer.freeAt();
    }

    /** A move begins: what is left of the last swing doesn't touch it. */
    public static void leave(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null) {
            return;
        }
        for (Swing swing : new Swing[] {state.previous, state.swing}) {
            if (swing != null) {
                swing.over = true;
                swing.waiting = null;
            }
        }
        state.timer.resetCombo();
    }

    public static void guard(ServerPlayer player) {
        if (Live.on()) {
            State before = PLAYERS.get(player.getUUID());
            if (before != null && before.holding)
                Live.server(player).row(TraceEvent.Kind.CANCEL, "wind_up", new TraceEvent.Marker());
            if (before != null && before.swing != null && !before.swing.over)
                Live.server(player).row(TraceEvent.Kind.CANCEL, "swing", new TraceEvent.Marker());
        }
        leave(player);
        State state = PLAYERS.get(player.getUUID());
        if (state == null) return;
        slow(player, 1);
        if (state.swing != null) Combos.over(player, state.swing.run, false);
        if (state.holding) {
            state.holding = false;
            ActionMessage.showOthers(player, new HoldMessage(player.getId(), false));
        }
    }

    /** The factor on this weapon's damage that full combos have earned. */
    public static double fullCombos(ServerPlayer player, ResourceLocation weapon) {
        State state = PLAYERS.get(player.getUUID());
        return state == null ? 1 : state.stacks.factor(weapon, now(player));
    }

    /** A combo in which everything hit. */
    public static void earn(ServerPlayer player, ResourceLocation weapon, FullCombo reward) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        long now = now(player);
        state.stacks.add(weapon, reward, now);
        tellStacks(player, weapon, state.stacks.count(weapon, now), reward);
    }

    /**
     * Whether the running swing is so near its hit that a roll can't call it off any more, while
     * the hit is still to come. A player's game waits with the roll until it has sent its hits.
     */
    static boolean committed(ServerPlayer player) {
        Swing swing = running(player);
        if (swing == null || swing.answered) {
            return false;
        }
        double left = swing.hitsAt() - now(player);
        // A player's game sends what it hit, if only nothing, before it rolls. Long after the hit
        // moment, nothing is coming any more.
        return left < CANCEL_TICKS && left > -HIT_WINDOW;
    }

    /** A roll begins. A swing that is early enough loses its hit, a later one keeps it. */
    static void cancelForRoll(ServerPlayer player) {
        Swing swing = running(player);
        if (swing == null) {
            return;
        }
        slow(player, 1);
        if (!swing.answered && swing.hitsAt() - now(player) >= CANCEL_TICKS) {
            swing.over = true;
            swing.waiting = null;
            PLAYERS.get(player.getUUID()).timer.cancel();
        }
    }

    @Nullable
    private static Swing running(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state == null || state.swing == null || state.swing.over ? null : state.swing;
    }

    private static void tick(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null) {
            return;
        }
        long now = now(player);
        if (!player.isAlive()) {
            state.stacks.clear().ifPresent(reward -> tellStacks(player, SLOW, 0, reward));
        }
        for (Swing swing : new Swing[] {state.previous, state.swing}) {
            if (swing == null || swing.over) {
                continue;
            }
            // Knockbacks and pulls are on their way to the player's game.
            swing.pushed |= player.hurtMarked || player.hurtTime > 0;
            if (!stillSwinging(player, swing)) {
                if (swing == state.swing && swing.carries != null && Held.is(player)) {
                    // Their own game can't know that something else moves them now.
                    reply(player, accepted(swing, false));
                }
                swing.over = true;
                swing.waiting = null;
                if (swing == state.swing) {
                    slow(player, 1);
                    state.timer.resetCombo();
                }
                continue;
            }
            if (swing.waiting != null && now >= swing.hitsAt() - EARLY) {
                land(state, swing);
            }
            if (swing == state.swing && now >= swing.start + swing.length) {
                slow(player, 1);
            }
        }
        combo(player, state, now);
        state.mayHurtAgain.values().removeIf(at -> at <= now);
    }

    /** Whether the combo has broken: a swing hit no enemy, or the next one would begin anew. */
    private static void combo(ServerPlayer player, State state, long now) {
        Swing swing = state.swing;
        if (swing == null || swing.run == null) {
            return;
        }
        boolean broken = !player.isAlive() || !holds(player, swing) || !state.timer.going(now);
        for (Swing each : new Swing[] {state.previous, swing}) {
            if (each != null && each.run == swing.run && !each.struck && !each.missed) {
                boolean landed = each.answered && each.waiting == null;
                each.missed = each.over || landed || now > each.hitsAt() + WIDEST_HIT_WINDOW;
                broken |= each.missed;
            }
        }
        if (broken) {
            Combos.over(player, swing.run, false);
        }
    }

    /** Whether the player is in a state to attack at all. */
    public static boolean canFight(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping()
                && !Held.is(player)
                && !Knockdown.active(player);
    }

    private static boolean holds(ServerPlayer player, Swing swing) {
        return swing.grip.holds(player);
    }

    /** Whether nothing happened that ends the swing early. */
    private static boolean stillSwinging(ServerPlayer player, Swing swing) {
        return canFight(player)
                && player == swing.player
                && player.serverLevel() == swing.level
                && holds(player, swing);
    }

    private static void land(State state, Swing swing) {
        ServerPlayer player = swing.player;
        long now = now(player);
        // What this swing earns counts from the next one on.
        strikeAll(state, swing, state.stacks.factor(swing.moveset, now));
        swing.impacts.forEach((target, damage) ->
                Impacts.send(player, swing.number, 0, target, damage, swing.aim()));
        swing.impacts.clear();
        if (swing.struck && swing.run != null && player.isAlive() && swing.run.hit(swing.step)) {
            if (swing.reward != null) {
                earn(player, swing.moveset, swing.reward);
            }
            Combos.over(player, swing.run, true);
        }
    }

    /**
     * @param stacks the factor of full combos on the damage
     */
    private static void strikeAll(State state, Swing swing, double stacks) {
        List<Integer> ids = swing.waiting;
        swing.waiting = null;
        ServerPlayer player = swing.player;
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        Set<Entity> enemies = new HashSet<>();
        DualWielding.Pair pair = swing.pair;
        if (pair == null) {
            strike(state, swing, ids, enemies, swing.attack, swing.attack.damage() * stacks, 1);
            return;
        }
        Hand struck = pair.hand(swing.step, swing.heavy);
        double bonus = Overrides.settings().damageBonus();
        for (Hand hand : new Hand[] {Hand.MAIN, Hand.OFF}) {
            double share = hand.share(struck);
            // The first hand's hit may have left the second without its weapon.
            if (share == 0 || !holds(player, swing) || !canFight(player)) {
                continue;
            }
            double factor =
                    swing.heavy
                            ? Dual.heavyFactor(bonus, pair, hand)
                            : Dual.lightFactor(bonus, pair, hand) * share;
            Attack attack =
                    hand == Hand.OFF
                            ? pair.offAttack(swing.step, swing.heavy, swing.keys, swing.attack)
                            : swing.attack;
            Runnable strike =
                    () ->
                            strike(
                                    state,
                                    swing,
                                    ids,
                                    enemies,
                                    attack,
                                    attack.damage() * factor * stacks,
                                    share);
            if (hand == Hand.OFF) {
                HandSwap.run(player, strike);
            } else {
                strike.run();
            }
        }
    }

    /**
     * One weapon's hits.
     *
     * @param damage the factor on the weapon's damage
     * @param stagger the factor on the attack's stagger
     */
    // getEntityOrPart is how vanilla's own attack message finds its target.
    @SuppressWarnings("deprecation")
    private static void strike(
            State state,
            Swing swing,
            List<Integer> ids,
            Set<Entity> enemies,
            Attack attack,
            double damage,
            double stagger) {
        ServerPlayer player = swing.player;
        HitShape shape = Targets.reaching(player, attack.shape());
        Blow now =
                new Blow(
                        state,
                        swing,
                        damage,
                        attack.stagger() * stagger,
                        StaggerBars.knockPoints(swing.moveset, attack.knockPoints()) * stagger);
        try {
            for (int id : ids) {
                Entity target = swing.level.getEntityOrPart(id);
                if (target == null || !canHit(player, swing, shape, target)) {
                    continue;
                }
                if (enemies.size() >= MOST_ENEMIES && !enemies.contains(body(target))) {
                    continue;
                }
                enemies.add(body(target));
                // Vanilla weakens attacks that follow quickly. The swing's own length is the limit
                // here.
                ((LivingEntityAccessor) player).slop_combat$setAttackStrengthTicker(10_000);
                Blow before = blow;
                blow = now;
                now.enemy = Targets.sweptUp(player, target);
                softLanding(swing);
                try {
                    player.attack(target);
                } finally {
                    blow = before;
                }
                // Something the hit set off may have taken the weapon or the attacker.
                if (!holds(player, swing) || !canFight(player)) {
                    return;
                }
            }
        } finally {
            now.wear();
        }
    }

    /**
     * A hop that belongs to the attack is no jump: coming down from it makes no hit critical. A
     * deeper fall counts as ever.
     */
    private static void softLanding(Swing swing) {
        if (swing.carries != null
                && swing.carries.jump() > 0
                && swing.player.fallDistance <= swing.carries.jump() + 0.1) {
            swing.player.resetFallDistance();
        }
    }

    private static boolean canHit(ServerPlayer player, Swing swing, HitShape shape, Entity target) {
        if (!Targets.attackable(player, target)
                || !swing.level.getWorldBorder().isWithinBounds(target.blockPosition())) {
            return false;
        }
        var parts = Recovery.parts(target);
        return parts.stream()
                .anyMatch(box -> canHit(player, swing, shape, target, box, parts.size() == 1));
    }

    private static boolean canHit(
            ServerPlayer player,
            Swing swing,
            HitShape shape,
            Entity target,
            AABB box,
            boolean legacy) {
        double moved =
                Math.min(
                        MOST_MOVED,
                        target.position()
                                        .distanceTo(new Vec3(target.xOld, target.yOld, target.zOld))
                                * pingTicks(player));
        // Expanding the small moving parts by a whole step fills the empty space again.
        AABB lenient = legacy ? box.inflate(LENIENCE + moved) : box;
        if (!shape.hits(swing.eyes, swing.yRot, swing.xRot, lenient)
                || !Targets.visible(player, swing.eyes, box)) {
            return false;
        }
        if (Targets.sweptUp(player, target)) {
            return true;
        }
        Vec3 end =
                swing.eyes.add(
                        Vec3.directionFromRotation(swing.xRot, swing.yRot)
                                .scale(shape.range() + LENIENCE));
        return box.inflate(0.3).clip(swing.eyes, end).isPresent();
    }

    private static int pingTicks(ServerPlayer player) {
        return Math.clamp((player.connection.latency() + 49) / 50, 0, MOST_PING_TICKS);
    }

    private static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    private static Entity body(Entity target) {
        return target instanceof EnderDragonPart part ? part.parentMob : target;
    }

    /** Slows the player to this part of the normal speed, or not at all for 1. */
    public static void slow(ServerPlayer player, double speed) {
        AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute == null) {
            return;
        }
        if (speed >= 1) {
            attribute.removeModifier(SLOW);
        } else {
            attribute.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            SLOW, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static boolean flooded(ServerPlayer player, State state) {
        long now = now(player);
        if (now - state.messagesSince >= 20) {
            state.messagesSince = now;
            state.messages = 0;
        }
        if (++state.messages <= MOST_MESSAGES) {
            return false;
        }
        refused(player, state, "too many messages");
        return true;
    }

    private static boolean refuse(ServerPlayer player, State state, int number, String why) {
        refused(player, state, why);
        reply(player, new SwingReply(number, false, 0, 0, false, false));
        return false;
    }

    private static void refused(ServerPlayer player, State state, String why) {
        // Once when it starts to look odd, then rarely, so that a flood doesn't flood the log.
        if (++state.refused == LOGGED_REFUSALS || state.refused % (50 * LOGGED_REFUSALS) == 0) {
            SlopCombat.LOGGER.warn(
                    "Refused {} attack messages in a row from {}, the last one: {}",
                    state.refused,
                    player.getGameProfile().getName(),
                    why);
        }
    }

    private static void reply(ServerPlayer player, SwingReply reply) {
        if (ServerPlayNetworking.canSend(player, SwingReply.TYPE)) {
            ServerPlayNetworking.send(player, reply);
        }
    }

    private static void tellStacks(
            ServerPlayer player, ResourceLocation weapon, int stacks, FullCombo reward) {
        if (ServerPlayNetworking.canSend(player, StacksMessage.TYPE)) {
            ServerPlayNetworking.send(
                    player, new StacksMessage(weapon, stacks, reward.stacks(), reward.ticks()));
        }
    }

    /** How many stacks of full combos count for the weapon in the player's hand. */
    public static int stacks(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null) {
            return 0;
        }
        return DualWielding.of(player)
                .map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(player.registryAccess(), player.getMainHandItem()))
                .map(found -> state.stacks.count(found.id(), now(player)))
                .orElse(0);
    }

    /** The hit of the engine's that the attacker is doing right now, or null for vanilla's. */
    @Nullable
    public static Blow blow(Entity attacker) {
        return blow != null && blow.swing.player == attacker ? blow : null;
    }

    /**
     * What a knockback makes of its target's motion. The push of a light hit keeps the feet on the
     * ground. What Knockback or a sprint adds afterwards is vanilla's, hop and all.
     */
    public static Vec3 push(LivingEntity target, Vec3 motion) {
        if (blow == null || blow.hurting != target) {
            return motion;
        }
        MobMovement.watch(target);
        float lost = blow.lost(target) + blow.swing.impacts.getOrDefault(target, 0F);
        return Impacts.keepsFooting(target, lost, blow.swing.aim())
                ? Impacts.grounded(target, motion)
                : motion;
    }

    /**
     * The weapon of a pair whose hit this is: during it that is the main hand's item, as far as the
     * game is concerned.
     */
    public static Optional<ItemStack> striking(Player player) {
        Blow now = blow(player);
        return now == null || now.swing.pair == null
                ? Optional.empty()
                : Optional.of(player.getMainHandItem());
    }

    /** One weapon's hits of a swing, while {@code Player.attack} runs for them. */
    public static final class Blow {
        private final State state;
        private final Swing swing;
        private final Set<Entity> attacked;
        private final Set<Entity> hurt;
        private final double damage;
        private final double stagger, knock;

        // Whether what is being attacked is one, and not something only aimed at.
        private boolean enemy;

        // The weapon and the first enemy that was really hurt, to wear it for.
        @Nullable private ItemStack weapon;
        @Nullable private LivingEntity first;

        // While the game takes health from it, and what it had before.
        @Nullable private LivingEntity hurting;
        private float before;

        private Blow(State state, Swing swing, double damage, double stagger, double knock) {
            this.state = state;
            this.swing = swing;
            this.damage = damage;
            this.stagger = stagger;
            this.knock = knock;
            this.attacked = new HashSet<>();
            this.hurt = new HashSet<>();
        }

        /**
         * False if this swing already attacked it. Mods make one mob of several hitboxes by passing
         * the attack on to the mob, so this is asked for each attack, also the passed on ones.
         */
        public boolean firstAttack(Entity target) {
            return attacked.add(body(target));
        }

        /**
         * Instead of wearing the weapon for each enemy. It waits until all are hit, so that a
         * weapon on its last point still hits them all and then breaks.
         */
        public void wearLater(ItemStack weapon, LivingEntity target) {
            if (first != null) {
                return;
            }
            this.weapon = weapon;
            first = target;
            // Wearing a mace ends its fall, so only one enemy gets the smash. That can't wait.
            if (weapon.getItem() instanceof MaceItem && MaceItem.canSmashAttack(swing.player)) {
                swing.player.resetFallDistance();
            }
        }

        private void wear() {
            if (first == null) {
                return;
            }
            ServerPlayer player = swing.player;
            weapon.postHurtEnemy(first, player);
            if (weapon.isEmpty() && weapon == player.getMainHandItem()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        }

        /**
         * Does the damage of {@code Player.attack}: this attack's share of it, past the protection
         * that another attacker's hit gave the target.
         *
         * @param hurt vanilla's damage call, given the amount
         */
        public boolean damage(Entity target, DamageSource source, float amount, Damage hurt) {
            float damage = (float) (amount * this.damage);
            if (!(body(target) instanceof LivingEntity living)) {
                return hurt.hurt(damage);
            }
            long now = now(swing.player);
            // The other hand's hit of the same swing doesn't count against this one.
            if (state.mayHurtAgain.getOrDefault(living.getUUID(), 0.0) > now
                            && !swing.hurt.contains(living.getUUID())
                    || !this.hurt.add(living)) {
                return false;
            }
            before = living.getHealth() + living.getAbsorptionAmount();
            hurting = living;
            boolean done;
            try {
                done = unprotected(living, () -> hurt.hurt(damage));
            } finally {
                hurting = null;
            }
            if (done) {
                swing.struck |= enemy;
                if (enemy && swing.run != null) {
                    Combos.hits(swing.player, swing.run, living);
                }
                swing.hurt.add(living.getUUID());
                // What is left of this swing after its hit, less a little for the clock.
                state.mayHurtAgain.put(
                        living.getUUID(),
                        now + swing.length - swing.attack.hitTick(swing.length) - 2);
                float dealt = lost(living);
                if (dealt > 0) {
                    swing.impacts.merge(living, dealt, Float::sum);
                    CombatSignals.HIT
                            .invoker()
                            .onHit(swing.player, living, dealt, swing.heavy, swing.step + 1);
                    double stagger = StaggerBars.usesKnockdown(living) ? knock : this.stagger;
                    if (living instanceof Mob mob && stagger > 0) {
                        Stagger.add(mob, swing.player, stagger);
                    } else if (living instanceof ServerPlayer victim && stagger > 0)
                        Stagger.add(victim, source, stagger);
                }
            }
            return done;
        }

        private float lost(LivingEntity target) {
            return before - target.getHealth() - target.getAbsorptionAmount();
        }

        private static boolean unprotected(LivingEntity target, BooleanSupplier hurt) {
            int protection = target.invulnerableTime;
            target.invulnerableTime = 0;
            boolean done = hurt.getAsBoolean();
            if (!done && target.invulnerableTime == 0) {
                target.invulnerableTime = protection;
            }
            return done;
        }
    }

    @FunctionalInterface
    public interface Damage {
        boolean hurt(float amount);
    }
}
