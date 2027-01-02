package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.Step;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.StepMotion;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.Carry;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.BodyMotion;
import io.github.virtuouz.slop.combat.impl.pose.Channel;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.GuardPose;
import io.github.virtuouz.slop.combat.impl.pose.HandPose;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.Locomotion.Role;
import io.github.virtuouz.slop.combat.impl.pose.Sway;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import io.github.virtuouz.slop.core.api.gear.Gear;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * What every player in sight is doing with their weapon, as far as this game knows: the own
 * player's from its keys, the others' from the server.
 */
public final class PlayerPoses {
    /**
     * The game's own arm swing takes 6 ticks and is drawn up to 2 late, and a hit may be part of
     * one.
     */
    private static final double ARM = 9;

    private static final double NEVER = -1.0E9;
    // How long legs take to stop walking before a dash and to begin again, and how long they hold
    // still after it, while the weight is caught.
    private static final double PLANT = 3;
    private static final double CATCH = 5;

    private static final Map<Integer, State> PLAYERS = new HashMap<>();
    private static long ticks;

    private PlayerPoses() {}

    /** Whether a weapon's block is up. */
    public enum Guarding {
        DOWN,
        UP,
        /** It just stopped a hit perfectly. */
        PERFECT
    }

    /**
     * One player's pose at one moment.
     *
     * @param frame the weapon and arms, or null for the game's own; early in a roll, what is left
     *     of the movement before it
     * @param twoHanded whether both hands hold the weapon
     * @param off the other hand's own weapon and arm, where a pair's is posed
     * @param roll how far a roll is, 0 to 1, or -1 without one
     * @param rollX the roll's direction in the world, with {@code rollZ}
     * @param flash how bright a perfect block's flash is, 0 to 1
     * @param body the whole body, for a weapon with drawn animations, or null. The frames are then
     *     null
     */
    public record Shown(
            @Nullable Frame frame,
            @Nullable Frame off,
            boolean twoHanded,
            double roll,
            double rollX,
            double rollZ,
            double flash,
            @Nullable Body body) {}

    /**
     * A body that moves as drawn.
     *
     * @param pose the numbers of its pose
     * @param amount how much of it shows, the rest being the game's own pose, 0 to 1
     * @param legs how much of that the hips and legs do
     * @param lowered how far a weapon just taken into the hand is still below one's own view
     * @param holding what the hands do with their weapons
     */
    public record Body(
            double[] pose,
            Gait.Step step,
            double amount,
            double legs,
            double lowered,
            Holding holding,
            boolean contextual) {}

    /**
     * An attack that a player shows.
     *
     * @param hand the hand that strikes
     * @param attack what the attack is by the player's choice
     * @param step the attack's place among those of that hand
     * @param way which choice it is, as drawn for a right-handed player
     * @param length how long it takes, in ticks
     */
    public record Swing(
            Hand hand, Attack attack, int step, StepWay way, boolean heavy, double length) {
        private BodyMotion.Blow blow() {
            return new BodyMotion.Blow(
                    striking(hand), step, way, heavy, attack.hitTick(length), length);
        }

        /** The same one, taking this long. */
        public Swing lasting(double ticks) {
            return new Swing(hand, attack, step, way, heavy, ticks);
        }

        @Nullable
        private SwingPose pose(boolean twoHanded) {
            return SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        }
    }

    @Nullable
    private static BodyMotion.Blow blow(@Nullable Swing swing) {
        return swing == null ? null : swing.blow();
    }

    private static final class State {
        final GuardMotion motion = new GuardMotion();
        final HandPose main = new HandPose();
        final HandPose off = new HandPose();
        long holdStart = -1;
        // Until when the game's own arm swing, which goes with ours, stays out of sight.
        double armUntil;
        boolean guard;
        long guardStart;
        long guardEnd = Long.MIN_VALUE / 2;
        // What the guard looked like when it went down.
        @Nullable Frame lowered;
        long dodgeAt = Long.MIN_VALUE / 2;
        long perfectAt = Long.MIN_VALUE / 2;
        @Nullable Item weapon;
        @Nullable Grip grip;
        boolean twoHanded;
        // Whether the guard is up with both weapons of a pair.
        boolean paired;
        long rollStart;
        double rollTicks;
        double rollX;
        double rollZ;

        final BodyMotion body = new BodyMotion();
        final Gait gait = new Gait();
        final Player actor;
        @Nullable Rules.Movement observer;

        State(Player actor) {
            this.actor = actor;
        }

        void carry(@Nullable Animations.Held held) {
            if (held == null || held.rows().isEmpty()) {
                observer = null;
                if (body.contextual()) body.carry(ticks, gait, null, false);
                return;
            }
            var facts =
                    actor instanceof LocalPlayer local
                            ? OwnMove.visual(local, held.plungeHeight())
                            : null;
            if (facts == null) {
                if (observer == null) observer = new Rules.Movement(actor);
                else observer.observe(actor);
                if (guard || actor.isUsingItem() && Blocks.isShield(actor.getUseItem()))
                    observer.guard(actor);
                facts =
                        observer.visual(
                                actor,
                                actor instanceof LocalPlayer ? OwnMove.steering() : null,
                                held.plungeHeight());
            }
            var role =
                    switch (held.holding()) {
                        case PAIR -> Role.PAIR;
                        case BOTH -> Role.SUPPORT;
                        case ONE ->
                                actor.getOffhandItem().isEmpty()
                                        ? Role.FREE
                                        : Blocks.isShield(actor.getOffhandItem())
                                                ? Role.SHIELD
                                                : Role.OCCUPIED;
                    };
            var name = Carry.select(held.rows(), facts);
            body.carry(
                    ticks,
                    gait,
                    held.set().locomotion().loop(name, role),
                    facts.contains(Profile.Condition.AIR));
        }

        final Sway sway = new Sway();
        Holding holding = Holding.ONE;
        // How firmly the other hand has the weapon that both are to hold.
        double grasp;
        double graspBefore;
        double amount;
        double amountBefore;
        double legs = 1;
        double legsBefore = 1;
        @Nullable Item equipped;
        long equippedAt;
        long holdUntil;
        // When the last swing began, and the dash that it has, if any.
        double swungAt;
        @Nullable Swing striking;
        final Trail mainTrail = new Trail();
        final Trail otherTrail = new Trail();
        double dashFrom;
        double dashTo = NEVER;

        // Turning the body, posing it and holding each item all ask for it, in every frame.
        @Nullable Shown shown;
        double shownAt = Double.NaN;

        /** A swing that began at some time may carry its body in one push. */
        void dash(Swing swing) {
            Step step = swing.attack().step().filter(Step::dash).orElse(null);
            dashTo = NEVER;
            if (step != null) {
                int hit = swing.attack().hitTick(swing.length());
                var window = StepMotion.Window.of(step, hit, swing.length());
                dashFrom = swungAt + window.first();
                dashTo = dashFrom + window.ticks();
            }
        }

        /** How much the legs may walk now, 0 to 1. */
        double walks(double now) {
            double before = (dashFrom - now) / PLANT;
            double after = (now - dashTo - CATCH) / PLANT;
            double part = Math.clamp(Math.max(before, after), 0.0, 1.0);
            return part * part * (3 - 2 * part);
        }

        double partOf(double before, double after, float partialTick) {
            double part = before + (after - before) * partialTick;
            return part * part * (3 - 2 * part);
        }
    }

    public static void register() {
        Trail.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && !client.isPaused()) {
                ticks++;
                PLAYERS.values().removeIf(s -> client.level.getEntity(s.actor.getId()) != s.actor);
                Bodies.tick(client.level);
                client.level.players().forEach(BowMotion::tick);
                client.level.players().forEach(PlayerPoses::tick);
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> PLAYERS.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> PLAYERS.clear());
        ClientPlayNetworking.registerGlobalReceiver(
                ActionMessage.TYPE, (message, context) -> seen(context.client(), message));
    }

    private static void seen(Minecraft client, ActionMessage message) {
        if (client.level == null
                || !(client.level.getEntity(message.entity()) instanceof Player p)) {
            return;
        }
        String impact =
                switch (message.kind()) {
                    case ActionMessage.PERFECT, ActionMessage.SHIELD_PERFECT -> "perfect";
                    case ActionMessage.BROKEN -> "broken";
                    case ActionMessage.RECOIL ->
                            message.step() == 1 ? "recoil_heavy" : "recoil_light";
                    default -> null;
                };
        if (impact != null) {
            var current = PLAYERS.get(p.getId());
            if (current != null) current.motion.hit(impact, ticks);
            if (message.kind() != ActionMessage.PERFECT) return;
            guard(p, Guarding.PERFECT, twoHanded(p));
            OwnMove.perfectBlock(p);
            return;
        }
        if (message.kind() == ActionMessage.BLOCK) {
            guard(p, message.step() > 0 ? Guarding.UP : Guarding.DOWN, twoHanded(p));
            return;
        }
        if (message.kind() == ActionMessage.ROLL) {
            roll(p, message.x(), message.z(), message.length());
            return;
        }
        Optional<DualWielding.Pair> pair = DualWielding.of(p);
        pair.map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(client.level.registryAccess(), p.getMainHandItem()))
                .ifPresent(found -> {
                    var moveset = found.moveset();
                    boolean heavy = message.kind() == ActionMessage.HEAVY;
                    if (heavy && moveset.heavy().isEmpty()) {
                        return;
                    }
                    StepWay way = message.way();
                    Attack attack = heavy ? moveset.heavy().get() : light(moveset, message.step());
                    attack = attack.toward(way);
                    // How long an attack takes that lasts as long as the item's speed says.
                    double whole = message.length() / attack.duration();
                    // Where they will go next, nobody knows yet.
                    int then = message.step() + 1;
                    StepWay usual = light(moveset, then).choose(Steering.NONE);
                    swing(
                            p,
                            swing(p, moveset, pair, message.step(), heavy, way, whole),
                            heavy ? null : swing(p, moveset, pair, then, false, usual, whole),
                            moveset.twoHanded());
                });
    }

    private static Attack light(Moveset moveset, int step) {
        return moveset.light().get(Math.floorMod(step, moveset.light().size()));
    }

    /**
     * An attack of a moveset or a pair.
     *
     * @param step its place in the combo, which starts over after its end
     * @param way which of its choices it is, or none
     * @param whole how long an attack with the duration 1 takes, in ticks
     */
    public static Swing swing(
            Player player,
            Moveset moveset,
            Optional<DualWielding.Pair> pair,
            int step,
            boolean heavy,
            StepWay way,
            double whole) {
        Attack attack = heavy ? moveset.heavy().orElseThrow() : light(moveset, step);
        attack = attack.toward(way);
        int at = Math.floorMod(step, moveset.light().size());
        return new Swing(
                pair.map(both -> both.hand(at, heavy)).orElse(Hand.MAIN),
                attack,
                pair.map(both -> both.handStep(at, heavy)).orElse(at),
                player.getMainArm() == HumanoidArm.RIGHT ? way : way.mirrored(),
                heavy,
                Math.max(SwingTimer.SHORTEST, attack.duration() * whole));
    }

    /** Every player who holds a weapon with drawn animations stands and walks with it. */
    private static void tick(Player player) {
        Animations.Held held = Animations.of(player);
        AnimationSet set = held == null ? null : held.set();
        State state = PLAYERS.get(player.getId());
        if (state == null) {
            if (set == null) {
                return;
            }
            state = state(player);
        }
        if (state.grip != null && !state.grip.holds(player)) {
            cancel(player);
            state.guard = false;
            state.paired = false;
            state.grip = null;
        }
        state.motion.tick(player, set, state.guard, ticks);
        if (state.holdUntil > 0 && ticks > state.holdUntil) {
            release(player);
        }
        Item item = player.getMainHandItem().getItem();
        if (item != state.equipped) {
            state.equipped = item;
            state.equippedAt = ticks;
        }
        state.amountBefore = state.amount;
        state.legsBefore = state.legs;
        boolean shows =
                set != null
                        && !player.isUsingItem()
                        && !player.isVisuallySwimming()
                        && !player.isFallFlying()
                        && !player.isAutoSpinAttack();
        if (set != null || state.amount == 0) {
            state.body.eyes(player instanceof LocalPlayer);
            state.body.use(ticks, set);
        }
        Holding holding = held == null ? state.holding : held.holding();
        state.graspBefore = state.grasp;
        boolean occupied =
                held != null && !held.rows().isEmpty() && !player.getOffhandItem().isEmpty();
        if (occupied || state.holding == Holding.PAIR || holding == Holding.PAIR) {
            // Weapons were drawn or put away: there is no hand to move from one to the other.
            state.grasp = holding == Holding.BOTH ? 1 : 0;
            state.graspBefore = state.grasp;
        }
        state.grasp = Math.clamp(state.grasp + (holding == Holding.BOTH ? 0.25 : -0.25), 0.0, 1.0);
        state.holding = holding;
        state.amount = Math.clamp(state.amount + (shows ? 0.25 : -0.25), 0.0, 1.0);
        boolean stands = !player.isPassenger() && !player.onClimbable();
        state.legs = Math.clamp(state.legs + (stands ? 0.25 : -0.25), 0.0, 1.0);
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        double yaw = Math.toRadians(player.yBodyRot);
        double x = player.getX() - player.xo;
        double z = player.getZ() - player.zo;
        state.gait.tick(
                side * (-x * Math.cos(yaw) - z * Math.sin(yaw)),
                -x * Math.sin(yaw) + z * Math.cos(yaw),
                player.getY() - player.yo,
                side * player.yBodyRot,
                player.onGround(),
                player.isCrouching(),
                player.isSprinting());
        if (player.hurtTime > 0 && player.hurtTime == player.hurtDuration) {
            state.body.fight(ticks);
        }
        state.body.tick(ticks, player.isSprinting() && !player.isCrouching());
        state.carry(held);
        if (player == Minecraft.getInstance().player && state.body.set() != null) {
            state.sway.tick(
                    side * player.getYRot(),
                    player.getXRot(),
                    player.getY() - player.yo,
                    state.body.set().weight());
        }
    }

    private static boolean twoHanded(Player player) {
        return DualWielding.of(player).isEmpty()
                && Movesets.of(player.level().registryAccess(), player.getMainHandItem())
                        .map(found -> found.moveset().twoHanded())
                        .orElse(false);
    }

    private static State state(Player player) {
        State state =
                PLAYERS.compute(
                        player.getId(),
                        (id, old) -> old == null || old.actor != player ? new State(player) : old);
        forgetChanged(player, state);
        state.weapon = player.getMainHandItem().getItem();
        state.grip = Grip.of(player, DualWielding.of(player).isPresent());
        return state;
    }

    // Another item in a hand: what was done with the last one is over.
    private static void forgetChanged(Player player, State state) {
        if (player.getMainHandItem().getItem() != state.weapon) {
            state.main.stop(ticks);
            state.off.stop(ticks);
            state.body.stop(ticks);
            state.striking = null;
            state.guard = false;
        }
    }

    private static AnimationSet.Hands striking(Hand hand) {
        return switch (hand) {
            case MAIN -> AnimationSet.Hands.MAIN;
            case OFF -> AnimationSet.Hands.OTHER;
            case BOTH -> AnimationSet.Hands.BOTH;
        };
    }

    private static List<HandPose> hands(State state, Hand hand) {
        return switch (hand) {
            case MAIN -> List.of(state.main);
            case OFF -> List.of(state.off);
            case BOTH -> List.of(state.main, state.off);
        };
    }

    /** What the attacks of the weapon now held were last worked out for. */
    private record Prepared(
            AnimationSet set,
            List<List<BodyMotion.Blow>> combo,
            BodyMotion.Blow heavy,
            double hold) {}

    @Nullable private static Prepared prepared;

    /**
     * Works out in the background how the own player's attacks will move, so that the first one
     * doesn't make the picture stop. Called every tick.
     *
     * @param combo the light attacks in their order, each in all the ways it can go
     */
    public static void prepare(
            Player player, List<List<Swing>> combo, @Nullable Swing heavy, double holdTicks) {
        Animations.Held held = Animations.of(player);
        if (held == null) {
            return;
        }
        List<List<BodyMotion.Blow>> blows =
                combo.stream().map(ways -> ways.stream().map(Swing::blow).toList()).toList();
        Prepared now = new Prepared(held.set(), blows, blow(heavy), holdTicks);
        if (!now.equals(prepared)) {
            prepared = now;
            Util.backgroundExecutor()
                    .execute(() -> BodyMotion.prepare(now.set, blows, now.heavy, holdTicks));
        }
    }

    /**
     * A swing begins now.
     *
     * @param after the one that would follow it, or null
     */
    public static void swing(Player player, Swing swing, @Nullable Swing after, boolean twoHanded) {
        State state = state(player);
        double end = state.striking == null ? ticks : state.swungAt + state.striking.length();
        swing(player, swing, after, twoHanded, ticks - end);
    }

    /** The whole tick delivered the swing. Its drawing already crossed the seam. */
    public static void swing(
            Player player,
            Swing swing,
            @Nullable Swing after,
            boolean twoHanded,
            double remainder) {
        double start = ticks - (remainder > 0 && remainder < 1 ? remainder : 0);
        Shown before = of(player, 0);
        State state = state(player);
        state.twoHanded = twoHanded;
        SwingPose pose = swing.pose(twoHanded);
        for (HandPose one : hands(state, swing.hand())) {
            one.swing(
                    start,
                    before == null ? null : one == state.main ? before.frame() : before.off(),
                    pose,
                    swing.heavy());
        }
        state.holdStart = -1;
        for (HandPose one : hands(state, Hand.BOTH)) {
            one.release(ticks);
        }
        BodyMotion.Blow blow = swing.blow();
        state.body.swing(start, blow, blow(after));
        state.swungAt = start;
        state.striking = swing;
        state.dash(swing);
        // A light attack swings the game's arm as it begins, a heavy one as it hits.
        state.armUntil =
                pose == null && state.body.set() == null
                        ? 0
                        : ticks + (swing.heavy() ? blow.hit() : 0) + ARM;
    }

    /** The running swing hits something, which stops the weapon for a moment. */
    public static void bite(Player player, float partial, double amount) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.body.bite(ticks + partial, amount);
        }
        MovePoses.bite(player, partial, amount);
    }

    /** The running swing turned out to be another attack of the combo, or to take longer. */
    public static void correct(
            Player player, Swing swing, @Nullable Swing after, boolean twoHanded) {
        State state = PLAYERS.get(player.getId());
        if (state == null) {
            return;
        }
        state.body.correct(ticks, swing.blow(), blow(after));
        state.striking = swing;
        state.dash(swing);
        // The one that started last is the one corrected. The server may give it the other hand.
        HandPose running =
                state.off.swinging(ticks)
                                && (!state.main.swinging(ticks)
                                        || state.off.swingStart() > state.main.swingStart())
                        ? state.off
                        : state.main;
        if (!running.swinging(ticks)) {
            return;
        }
        SwingPose pose = swing.pose(twoHanded);
        double start = running.swingStart();
        List<HandPose> hands = hands(state, swing.hand());
        if (!hands.contains(running)) {
            running.stop(ticks);
        }
        for (HandPose one : hands) {
            one.correct(ticks, start, pose);
        }
    }

    /** The running swing is over before its time. */
    public static void cancel(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.main.stop(ticks);
            state.off.stop(ticks);
            state.body.stop(ticks);
            state.striking = null;
            state.dashTo = NEVER;
        }
    }

    /**
     * How much of the game's own walking a player shows, 0 to 1. A dash is one push, in which
     * nobody takes a step.
     */
    public static float walks(Player player, float partialTick) {
        State state = PLAYERS.get(player.getId());
        return state == null ? 1 : (float) state.walks(ticks + partialTick);
    }

    /**
     * The attack key is down and may become a light or a heavy attack: the weapon goes back for the
     * light one at once, and on into the heavy one, fully after {@code holdTicks}. Called every
     * tick while it is down, or once for a player whose key has been down longer than for a tap.
     *
     * @param ago how long the key has been down, at the first call
     * @param light the light attack that letting go would start
     * @param heavy the heavy one that holding on becomes, or null
     */
    public static void hold(
            Player player,
            int ago,
            Swing light,
            @Nullable Swing heavy,
            double holdTicks,
            boolean both) {
        State state = state(player);
        if (state.holdStart < 0) {
            state.holdStart = ticks - ago;
        }
        // Whoever goes out of sight and comes back may have let go unseen.
        state.holdUntil = ticks + (long) holdTicks + 20;
        state.twoHanded = both;
        state.body.hold(ticks, state.holdStart, light.blow(), blow(heavy), holdTicks);
        List<HandPose> lights = hands(state, light.hand());
        List<HandPose> heavies = heavy == null ? List.of() : hands(state, heavy.hand());
        SwingPose tapped = light.pose(both);
        SwingPose held = heavy == null ? null : heavy.pose(both);
        for (HandPose one : hands(state, Hand.BOTH)) {
            one.hold(
                    ticks,
                    state.holdStart,
                    lights.contains(one) ? tapped : null,
                    heavies.contains(one) ? held : null,
                    holdTicks);
        }
    }

    /** The attack key is no longer waiting to become an attack. */
    public static void release(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.holdStart = -1;
            state.holdUntil = 0;
            state.body.release(ticks);
            state.main.release(ticks);
            state.off.release(ticks);
        }
    }

    /**
     * Whether the game's own arm swing is to stay out of sight, because the player's pose is what
     * it belongs to.
     */
    public static boolean hidesArm(Player player) {
        if (MovePoses.shows(player)) {
            return true;
        }
        State state = PLAYERS.get(player.getId());
        return state != null
                && (ticks < state.armUntil
                        || state.main.swinging(ticks)
                        || state.off.swinging(ticks));
    }

    @Nullable
    static GuardMotion.Frame guardFrame(Player player, float partial) {
        var state = PLAYERS.get(player.getId());
        if (state == null
                || state.rollTicks > 0
                || state.equipped != player.getMainHandItem().getItem()) return null;
        return state.motion.at(player, ticks, partial);
    }

    /** Whether a player rolls or blocks with a weapon. */
    static boolean busy(Player player) {
        State state = PLAYERS.get(player.getId());
        return state != null && (state.guard || state.rollTicks > 0);
    }

    /** Placeholder until the dagger clips land. Reuse the parry sparkle without raising guard. */
    public static void dodge(Player player) {
        state(player).dodgeAt = ticks;
        player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, 1.6F);
    }

    /** A roll begins now, toward {@code x, z}. */
    public static void roll(Player player, double x, double z, double length) {
        Falls.roll(player, x, z, length);
        State state = state(player);
        state.main.stop(ticks);
        state.off.stop(ticks);
        state.body.stop(ticks);
        state.striking = null;
        state.dashTo = NEVER;
        state.rollStart = ticks;
        state.rollTicks = length;
        state.rollX = x;
        state.rollZ = z;
    }

    /** The server didn't allow the roll. */
    public static void stopRoll(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.rollTicks = 0;
        }
    }

    /**
     * Shows a weapon's block: call it whenever a player's block goes up, down or stops a hit
     * perfectly.
     */
    public static void guard(Player player, Guarding guarding, boolean twoHanded) {
        State state = state(player);
        boolean paired = DualWielding.of(player).isPresent();
        switch (guarding) {
            case UP -> {
                state.body.block(ticks, true);
                if (!state.guard) {
                    state.guardStart = ticks;
                }
                state.guard = true;
                state.twoHanded = twoHanded;
                state.paired = paired;
            }
            case DOWN -> {
                state.body.block(ticks, false);
                if (state.guard) {
                    state.guardEnd = ticks;
                    state.lowered = GuardPose.at(ticks - state.guardStart, ticks - state.perfectAt);
                }
                state.guard = false;
            }
            case PERFECT -> {
                state.body.perfect(ticks);
                state.perfectAt = ticks;
            }
        }
    }

    /** The player's pose now, or null where the game's own pose is all there is. */
    @Nullable
    public static Shown of(Player player, float partialTick) {
        State state = PLAYERS.get(player.getId());
        if (state == null) {
            return null;
        }
        if (state.actor != player || !player.isAlive() || player.isSleeping()) {
            PLAYERS.remove(player.getId());
            return null;
        }
        double now = ticks + partialTick;
        // The game tells the part of a tick a little differently from place to place.
        if (!(Math.abs(now - state.shownAt) < 0.01)) {
            state.shownAt = now;
            state.shown = shown(player, state, now, partialTick);
        }
        return state.shown;
    }

    @Nullable
    private static Shown shown(Player player, State state, double now, float partialTick) {
        double roll = state.rollTicks > 0 ? (now - state.rollStart) / state.rollTicks : -1;
        if (roll >= 1) {
            state.rollTicks = 0;
            roll = -1;
        }
        boolean same = player.getMainHandItem().getItem() == state.weapon;
        forgetChanged(player, state);
        Frame frame = null;
        Frame off = null;
        double flash = Math.clamp(1 - (now - state.dodgeAt) / GuardPose.FLASH, 0, 1);
        if (state.guard) {
            double since = now - state.perfectAt;
            frame = GuardPose.at(now - state.guardStart, since);
            off = state.paired ? frame : null;
            flash = since >= 0 && since < GuardPose.FLASH ? 1 - since / GuardPose.FLASH : 0;
        } else {
            frame = state.main.at(now);
            off = state.off.at(now);
            // Lowering takes as long as raising.
            double lowered = (now - state.guardEnd) / HandPose.BLEND;
            if (frame == null && same && state.lowered != null && lowered < 1) {
                frame = state.lowered.weighted(state.lowered.weight() * (1 - lowered));
                off = state.paired && off == null ? frame : off;
            }
        }
        Body body = state.body.set() == null ? null : body(player, state, now, partialTick);
        if (body != null) {
            frame = null;
            off = null;
        }
        return frame == null && off == null && roll < 0 && body == null
                ? null
                : new Shown(
                        frame, off, state.twoHanded, roll, state.rollX, state.rollZ, flash, body);
    }

    /**
     * The trail of the weapon that is being drawn, if its hand is striking.
     *
     * @param own whether it is the player's own in first person
     * @param stack where the weapon is drawn
     * @param local the same by the pose alone
     */
    static void trail(
            Player player,
            boolean main,
            boolean own,
            ItemGrip item,
            PoseStack stack,
            MultiBufferSource buffers,
            Function<Body, Matrix4f> local) {
        State state = PLAYERS.get(player.getId());
        if (state == null
                || state.striking == null
                || state.guard
                || state.body.set() == null
                || item.edge().isEmpty()) return;
        Swing swing = state.striking;
        if ((main ? Hand.MAIN : Hand.OFF).share(swing.hand()) <= 0) return;
        double hit = state.swungAt + swing.attack().hitTick(swing.length());
        double now = state.shownAt;
        if (now < hit - Trail.BEFORE || now >= state.swungAt + swing.length()) return;
        if (own ? ClientSettings.get().trail() <= 0 : !Trail.shows(player)) return;
        Trail trail = main ? state.mainTrail : state.otherTrail;
        Trail.Stroke stroke =
                new Trail.Stroke(
                        trail.style(
                                (long) Math.ceil(state.swungAt),
                                () ->
                                        TrailFiles.styles()
                                                .player(
                                                        Gear.identity(
                                                                main
                                                                        ? player.getMainHandItem()
                                                                        : player
                                                                                .getOffhandItem()))),
                        item.edge().get().family(),
                        (long) Math.ceil(state.swungAt),
                        now,
                        hit,
                        own,
                        own || Trail.near(player));
        trail.draw(
                stroke,
                new DrawnEdge(
                        own ? Vec3.ZERO : Trail.eye(),
                        now,
                        new Matrix4f(stack.last().pose()),
                        time ->
                                local.apply(
                                        body(
                                                player,
                                                state,
                                                time,
                                                (float) Math.clamp(time - ticks, 0, 1))),
                        item,
                        item.edge().get()),
                buffers);
    }

    private static Body body(Player player, State state, double now, float partialTick) {
        double[] pose = state.body.at(now);
        float tap = player.getAttackAnim(partialTick);
        if (tap > 0) {
            BodyMotion.tap(pose, tap);
        }
        double grasp = state.partOf(state.graspBefore, state.grasp, partialTick);
        for (int i = 0; i < Channel.HOLD.size(); i++) {
            pose[Channel.HOLD.at() + i] *= grasp;
        }
        double walk = Math.clamp(pose[Channel.WALK.at()], 0.0, 1.0);
        Gait.Step step = state.gait.at(partialTick).walking(walk * state.walks(now));
        if (player == Minecraft.getInstance().player) {
            state.sway.apply(
                    pose,
                    state.body.contextual() ? step.walking(0) : step,
                    state.body.set().weight(),
                    partialTick);
        }
        // The game takes this long to lower the last item.
        double raised = Math.clamp((now - state.equippedAt - 2.5) / 5, 0.0, 1.0);
        return new Body(
                pose,
                step,
                state.partOf(state.amountBefore, state.amount, partialTick),
                state.partOf(state.legsBefore, state.legs, partialTick),
                (1 - raised) * (1 - raised),
                grasp > 0 ? Holding.BOTH : state.holding,
                state.body.contextual());
    }
}
