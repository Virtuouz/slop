package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.item.Item;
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
                server -> server.getPlayerList().getPlayers().forEach(Swings::tick));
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
        int lastNumber;
        @Nullable Swing swing;
        @Nullable Swing previous;
        long messagesSince;
        int messages;
        int refused;
    }

    private static final class Swing {
        int number;
        int step;
        Attack attack;
        double length;
        long start;
        int slot;
        boolean heavy;
        Item item;
        ResourceLocation moveset;
        ServerLevel level;
        ServerPlayer player;
        double moveSpeed;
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
    }

    /** A request to swing. Returns whether it was accepted. */
    public static boolean attack(ServerPlayer player, int number, int kind) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (flooded(player, state)) {
            return false;
        }
        player.resetLastActionTime();
        boolean heavy = kind == AttackMessage.HEAVY;
        ItemStack stack = player.getMainHandItem();
        Optional<Movesets.Found> weapon = Movesets.of(player.registryAccess(), stack);
        if (!canFight(player)
                || player.isUsingItem()
                || Blocks.isUp(player)
                || Rolls.busy(player)
                || (kind != AttackMessage.LIGHT && !heavy)
                || number <= state.lastNumber
                || weapon.isEmpty()
                || (heavy && weapon.get().moveset().heavy().isEmpty())
                || !stack.isItemEnabled(player.serverLevel().enabledFeatures())) {
            return refuse(player, state, number, "not allowed");
        }
        Swing last = state.swing;
        if (last != null && !holds(player, last)) {
            state.timer.resetCombo();
        }
        // Right after switching, the attributes are still the old item's.
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        long now = now(player);
        if (!state.timer.free(now, EARLY)) {
            return refuse(player, state, number, "before the last swing ended");
        }
        // Paid as it starts: a swing that is cut short gives nothing back.
        if (heavy && !Staminas.spend(player, CombatConfig.get().heavyCost())) {
            // Not counted as odd: the player's bar may have been a moment ahead.
            reply(player, new SwingReply(number, false, 0, 0, true));
            return false;
        }
        double speed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        SwingTimer.Swing started =
                (heavy
                                ? state.timer.startHeavy(now, EARLY, weapon.get().moveset(), speed)
                                : state.timer.start(
                                        now,
                                        EARLY,
                                        weapon.get().id(),
                                        weapon.get().moveset(),
                                        speed))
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
        swing.slot = player.getInventory().selected;
        swing.item = stack.getItem();
        swing.moveset = weapon.get().id();
        swing.level = player.serverLevel();
        swing.player = player;
        swing.moveSpeed = weapon.get().moveset().moveSpeed();
        state.previous = last;
        state.swing = swing;
        slow(player, swing.moveSpeed);
        reply(player, new SwingReply(number, true, swing.step, (float) swing.length, false));
        ActionMessage.showOthers(
                player,
                new ActionMessage(
                        player.getId(),
                        heavy ? ActionMessage.HEAVY : ActionMessage.LIGHT,
                        swing.step,
                        (float) swing.length,
                        0,
                        0));
        return true;
    }

    /**
     * What a swing hit, as the player's game saw it. Returns whether the suggestion was taken up;
     * each entity is still checked on its own.
     */
    public static boolean hits(ServerPlayer player, int number, List<Integer> entities) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (flooded(player, state)) {
            return false;
        }
        Swing swing =
                state.swing != null && state.swing.number == number
                        ? state.swing
                        : state.previous != null && state.previous.number == number
                                ? state.previous
                                : null;
        if (swing == null || swing.answered || swing.over || !stillSwinging(player, swing)) {
            refused(player, state, "hits without a swing");
            return false;
        }
        long now = now(player);
        int window = Math.min(HIT_WINDOW + pingTicks(player), WIDEST_HIT_WINDOW);
        if (Math.abs(now - swing.hitsAt()) > window) {
            refused(player, state, "hits too early or too late");
            return false;
        }
        swing.answered = true;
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

    /** Whether the player is in the middle of a swing, and so can't block. */
    static boolean swinging(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null
                && state.swing != null
                && !state.swing.over
                && !state.timer.free(now(player), EARLY);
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
        for (Swing swing : new Swing[] {state.previous, state.swing}) {
            if (swing == null || swing.over) {
                continue;
            }
            if (!stillSwinging(player, swing)) {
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
        state.mayHurtAgain.values().removeIf(at -> at <= now);
    }

    private static boolean canFight(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping();
    }

    private static boolean holds(ServerPlayer player, Swing swing) {
        return player.getInventory().selected == swing.slot
                && player.getMainHandItem().is(swing.item);
    }

    /** Whether nothing happened that ends the swing early. */
    private static boolean stillSwinging(ServerPlayer player, Swing swing) {
        return canFight(player)
                && player == swing.player
                && player.serverLevel() == swing.level
                && holds(player, swing);
    }

    // getEntityOrPart is how vanilla's own attack message finds its target.
    @SuppressWarnings("deprecation")
    private static void land(State state, Swing swing) {
        List<Integer> ids = swing.waiting;
        swing.waiting = null;
        ServerPlayer player = swing.player;
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        HitShape shape = Targets.reaching(player, swing.attack.shape());
        Set<Entity> enemies = new HashSet<>();
        Blow now = new Blow(state, swing);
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

    private static boolean canHit(ServerPlayer player, Swing swing, HitShape shape, Entity target) {
        if (!Targets.attackable(player, target)
                || !swing.level.getWorldBorder().isWithinBounds(target.blockPosition())) {
            return false;
        }
        AABB box = target.getBoundingBox();
        double moved =
                Math.min(
                        MOST_MOVED,
                        target.position()
                                        .distanceTo(new Vec3(target.xOld, target.yOld, target.zOld))
                                * pingTicks(player));
        AABB lenient = box.inflate(LENIENCE + moved);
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
    private static void slow(ServerPlayer player, double speed) {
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
        reply(player, new SwingReply(number, false, 0, 0, false));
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

    /** The hit of the engine's that the attacker is doing right now, or null for vanilla's. */
    @Nullable
    public static Blow blow(Entity attacker) {
        return blow != null && blow.swing.player == attacker ? blow : null;
    }

    /** One swing's hits, while {@code Player.attack} runs for them. */
    public static final class Blow {
        private final State state;
        private final Swing swing;
        private final Set<Entity> attacked;
        private final Set<Entity> hurt;

        // The weapon and the first enemy that was really hurt, to wear it for.
        @Nullable private ItemStack weapon;
        @Nullable private LivingEntity first;

        private Blow(State state, Swing swing) {
            this.state = state;
            this.swing = swing;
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
        public boolean damage(Entity target, float amount, Damage hurt) {
            float damage = (float) (amount * swing.attack.damage());
            if (!(body(target) instanceof LivingEntity living)) {
                return hurt.hurt(damage);
            }
            long now = now(swing.player);
            if (state.mayHurtAgain.getOrDefault(living.getUUID(), 0.0) > now
                    || !this.hurt.add(living)) {
                return false;
            }
            float before = living.getHealth() + living.getAbsorptionAmount();
            boolean done = unprotected(living, () -> hurt.hurt(damage));
            if (done) {
                // What is left of this swing after its hit, less a little for the clock.
                state.mayHurtAgain.put(
                        living.getUUID(),
                        now + swing.length - swing.attack.hitTick(swing.length) - 2);
                float dealt = before - living.getHealth() - living.getAbsorptionAmount();
                if (dealt > 0) {
                    CombatSignals.HIT
                            .invoker()
                            .onHit(swing.player, living, dealt, swing.heavy, swing.step + 1);
                    // Which attacks stagger, and how much, is the moveset's.
                    if (living instanceof Mob mob && swing.attack.stagger() > 0) {
                        Stagger.add(mob, swing.player, swing.attack.stagger());
                    }
                }
            }
            return done;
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
