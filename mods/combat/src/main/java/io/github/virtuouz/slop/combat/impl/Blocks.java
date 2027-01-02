package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Guard;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.data.ShieldMove;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.GuardReply;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.travel.HammerStep;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.net.GuardMessage;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server's side of blocking. A weapon's block is raised by the engine's message, a shield's by
 * vanilla's own item use. Both are timed by when the server heard of them, so a changed game gains
 * nothing by what it claims or how fast it clicks.
 */
public final class Blocks {
    /** The speed modifier while blocking with a weapon. */
    public static final ResourceLocation SLOW =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "block");

    /** As long as vanilla protects from a hit, one attacker counts as one hit. */
    private static final int SAME_HIT_TICKS = 10;

    /** More raises and lowerings than this within a second are dropped unread. */
    private static final int MOST_MESSAGES = 60;

    private static final long NEVER = Long.MIN_VALUE / 2;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();

    private Blocks() {}

    /** One player's guard. */
    private static final class State {
        // The player blocking with a weapon, or null while no weapon's block is up.
        @Nullable ServerPlayer weapon;
        int number;
        int slot;
        @Nullable Item item;
        // When the guard, weapon or shield, last went up, and whether that may be perfect.
        long raisedAt = NEVER;
        boolean fresh;
        boolean spent;
        long recover;
        long plateUntil;
        @Nullable ShieldAttack attack;
        @Nullable ShieldRush rush;
        @Nullable net.minecraft.world.phys.Vec3 planted;
        long landing;
        @Nullable ShieldWall wall;
        @Nullable ShieldWall releasing;
        @Nullable ShieldCounter counter;
        StepWay way = StepWay.NONE;
        long loweredAt = NEVER;
        long brokenUntil = NEVER;
        // Who was blocked when, so that one attack counts once.
        final Map<UUID, Long> blocked = new HashMap<>();
        long messagesSince = NEVER;
        int messages;
    }

    public static void register() {
        ServerTickEvents.START_SERVER_TICK.register(
                server -> server.getPlayerList().getPlayers().forEach(ShieldCover::tick));
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.BLOCKS.server(
                        server -> server.getPlayerList().getPlayers().forEach(Blocks::tick)));
        // The state stays, so that leaving neither mends a broken guard nor allows a perfect block.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            GuardReply.cancel(handler.player);
            state(handler.player).attack = null;
            state(handler.player).rush = null;
            state(handler.player).releasing = null;
            endWall(handler.player, state(handler.player), false);
            state(handler.player).counter = null;
            drop(handler.player, false);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYERS.clear());
    }

    private static State state(ServerPlayer player) {
        return PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
    }

    /** Whether a weapon's block is up. */
    public static boolean isUp(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null && state.weapon == player && !Engine.replying(player);
    }

    /** A player's game asks to raise or lower a weapon's block. */
    public static void request(ServerPlayer player, int number, boolean up) {
        Parts.BLOCKS.enter();
        try {
            requestUnmeasured(player, number, up);
        } finally {
            Parts.BLOCKS.exit();
        }
    }

    private static void requestUnmeasured(ServerPlayer player, int number, boolean up) {
        State state = state(player);
        long now = now(player);
        if (now - state.messagesSince >= 20) {
            state.messagesSince = now;
            state.messages = 0;
        }
        // Lowering is always heard: it can only cost the player.
        if (!up) {
            drop(player, false);
        } else if (++state.messages <= MOST_MESSAGES) {
            player.resetLastActionTime();
            raise(player, number);
        } else {
            Inbox.refuse(player, "rate_limit");
        }
    }

    /** Raises a weapon's block, if the player may. Returns whether it is up. */
    public static boolean raise(ServerPlayer player, int number) {
        State state = state(player);
        long now = now(player);
        if (state.weapon == player) {
            // Already up: asking again doesn't time it anew.
            state.number = number;
            return true;
        }
        ItemStack stack = player.getMainHandItem();
        if (!canBlock(player)
                || player.isUsingItem()
                || now < state.brokenUntil
                || guard(player, stack) == null
                || !io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.held(player)
                        .canRaise(
                                player,
                                io.github.virtuouz.slop.combat.impl.move.engine.Engine.of(player)
                                        .orElse(null))) {
            reply(player, number, (int) Math.max(0, state.brokenUntil - now));
            return Inbox.refuse(player, now < state.brokenUntil ? "broken" : "guard_ineligible");
        }
        state.weapon = player;
        state.number = number;
        state.slot = player.getInventory().selected;
        state.item = stack.getItem();
        raised(player);
        slow(player, CombatConfig.get().block().moveSpeed());
        return true;
    }

    /**
     * Ends the player's block, a weapon's or a shield's, for whatever else stops blocking, such as
     * a roll.
     */
    public static void lower(ServerPlayer player) {
        drop(player, true);
        if (player.isUsingItem() && isShield(player.getUseItem())) {
            player.stopUsingItem();
        }
    }

    /**
     * A roll began and has ended any block. One that was up, or only just lowered, counts as
     * lowered when the roll ends: the roll is longer than the rest between blocks, and holding the
     * button through it mustn't give a perfect block.
     */
    static void rolled(ServerPlayer player, long ticks) {
        State state = state(player);
        long now = now(player);
        if (!BlockRules.fresh(now, state.loweredAt, CombatConfig.get().block().rearmSeconds())) {
            state.loweredAt = now + ticks;
        }
    }

    /** Puts a weapon's block down. */
    private static void drop(ServerPlayer player, boolean tell) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null || state.weapon == null) {
            return;
        }
        slow(state.weapon, 1);
        state.weapon = null;
        lowered(player);
        if (tell) {
            reply(player, state.number, (int) Math.max(0, state.brokenUntil - now(player)));
        }
    }

    /** A guard went up: the start of the time in which a block is perfect. */
    public static void raised(ServerPlayer player) {
        PlayerMoves.guarded(player);
        State state = state(player);
        long now = now(player);
        state.raisedAt = now;
        state.spent = false;
        state.way = StepWay.NONE;
        PlayerMoves.guard(player);
        state.fresh =
                BlockRules.fresh(now, state.loweredAt, CombatConfig.get().block().rearmSeconds());
        state.blocked.values().removeIf(at -> now - at >= SAME_HIT_TICKS);
    }

    /** A guard went down. */
    public static void lowered(ServerPlayer player) {
        State state = state(player);
        GuardReply.cancel(player);
        endWall(player, state, true);
        state.rush = null;
        state.planted = null;
        state.landing = 0;
        state.attack = null;
        state.counter = null;
        // Not earlier than a roll has put it.
        state.loweredAt = Math.max(state.loweredAt, now(player));
    }

    public static void steer(ServerPlayer player, Steering keys) {
        state(player).way = HammerStep.choose(keys);
    }

    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.getUseAnimation() == UseAnim.BLOCK;
    }

    public static boolean wall(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        return state != null
                && state.wall != null
                && now(player) < state.wall.until
                && ShieldRules.braced(player);
    }

    private static void endWall(ServerPlayer player, State state, boolean release) {
        if (state.wall == null) return;
        var wall = state.wall;
        state.wall = null;
        slow(player, 1);
        if (release && wall.release(player)) state.releasing = wall;
    }

    public static boolean skill(ServerPlayer player, int slot) {
        if (slot != 2 && slot != 3
                || player.isShiftKeyDown()
                || wall(player)
                || !ShieldAttack.allowed(player)
                || !player.onGround()) return false;
        State state = state(player);
        var id = slot == 2 ? AbilityData.RAM : AbilityData.WALL;
        var skill = AbilityData.ability(player.registryAccess(), id).orElseThrow();
        if (state.rush != null
                || now(player) < state.recover
                || Cooldowns.locked(player, AbilityData.kind(player))
                || Cooldowns.left(player, id, skill) > 0) return false;
        Cooldowns.spend(player, id, skill);
        Cooldowns.shut(player, AbilityData.kind(player));
        KnightCue.play(player, slot == 2 ? "Ram" : "Stand-Behind-Me", 0);
        if (slot == 2) state.rush = new ShieldRush(player, false);
        else {
            state.wall = new ShieldWall(player);
            slow(player, 0);
        }
        return true;
    }

    public static boolean attack(ServerPlayer player, Steering keys) {
        return attack(player, keys, false, false);
    }

    public static boolean attack(ServerPlayer player, Steering keys, boolean sprint, boolean drop) {
        if (wall(player) || state(player).rush != null || state(player).landing != 0) return false;
        if (!ShieldAttack.allowed(player)) return false;
        State state = state(player);
        if (state.counter != null && state.counter.ready() && state.counter.valid(player)) {
            var counter = state.counter;
            state.attack = null;
            state.recover = Math.max(state.recover, now(player) + ShieldRules.ticks(15));
            counter.begin(player);
            return true;
        }
        if (now(player) < state.recover || state.counter != null && !state.counter.ready())
            return false;
        if (drop || sprint || player.isShiftKeyDown()) {
            boolean grounded = player.onGround() || ShieldAttack.supported(player);
            if (drop == grounded || player.isInWater() || player.onClimbable()) return false;
            state.recover = now(player) + ShieldRules.ticks(20);
            player.swing(net.minecraft.world.InteractionHand.OFF_HAND, true);
            if (drop) {
                KnightCue.play(player, "Shield-Drop", 0);
                state.landing = now(player) + KnightClock.delay("Shield-Drop", 0);
                var drive = StepWay.FORWARD.in(player.getYRot()).scale(.32);
                player.setDeltaMovement(drive.x, -1, drive.z);
                player.hurtMarked = true;
            } else if (player.isShiftKeyDown()) {
                KnightCue.play(player, "Set-and-Trip", 0);
                state.attack = ShieldAttack.trip(player);
            } else {
                KnightCue.play(player, "Charge", 0);
                state.rush = new ShieldRush(player, true);
            }
            return true;
        }
        StepWay way = HammerStep.choose(keys);
        var move = ShieldMove.of(player, way).orElse(null);
        if (move == null || way == StepWay.FORWARD && !player.onGround()) return false;
        state.plateUntil =
                now(player) + KnightClock.delay(way == StepWay.NONE ? "Bash" : "Sweep-Left", 0) + 5;
        state.recover = now(player) + ShieldRules.ticks(move.recovery());
        String clip =
                way == StepWay.FORWARD
                        ? "Advance"
                        : way == StepWay.NONE
                                ? "Bash"
                                : "Sweep-" + KnightCue.direction(player, way);
        KnightCue.play(player, clip, 0);
        state.attack = new ShieldAttack(player, move, way, clip);
        if (way == StepWay.FORWARD)
            player.swing(net.minecraft.world.InteractionHand.OFF_HAND, true);
        return true;
    }

    private static void tick(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state != null && state.landing != 0) {
            if (!ShieldAttack.allowed(player) || now(player) > state.landing + 5) state.landing = 0;
            else if (player.onGround() && now(player) >= state.landing) {
                state.landing = 0;
                KnightClock.mark(player, "Shield-Drop");
                for (var mob : ShieldAttack.targets(player, 2.5, 160, player.getYRot()))
                    if (StaggerBars.expose(mob, player, true))
                        io.github.virtuouz.slop.combat.impl.net.OpenMessage.send(mob, 20, true);
            }
        }
        if (state != null) {
            if (player.isShiftKeyDown()
                    && ShieldRules.braced(player)
                    && !player.isPassenger()
                    && state.rush == null) {
                if (state.planted == null && (player.onGround() || ShieldAttack.supported(player)))
                    state.planted = player.position();
                var p = state.planted;
                if (p != null && player.distanceToSqr(p) < 9) {
                    player.setDeltaMovement(ShieldRules.plant(player.getDeltaMovement()));
                    if (player.distanceToSqr(p) > .0001)
                        player.connection.teleport(
                                p.x, p.y, p.z, player.getYRot(), player.getXRot());
                }
            } else state.planted = null;
        }
        if (state != null && state.counter != null) {
            var counter = state.counter;
            if (!counter.valid(player)
                    || !counter.ready() && (!ShieldAttack.allowed(player) || !counter.hit(player)))
                state.counter = null;
        }
        if (state != null && state.wall != null && !state.wall.tick(player))
            endWall(player, state, false);
        if (state != null && state.releasing != null && !state.releasing.bursting(player))
            state.releasing = null;
        if (state == null || state.rush == null)
            ShieldSpace.tick(
                    player,
                    state != null
                            && (state.attack != null
                                    || state.counter != null
                                    || now(player) < state.plateUntil));
        if (state != null && state.rush != null && !state.rush.tick(player)) state.rush = null;
        if (state != null && state.attack != null && !state.attack.step(player))
            state.attack = null;
        if (state != null && state.weapon != null && !holds(state, player)) {
            drop(player, true);
        }
    }

    private static boolean holds(State state, ServerPlayer player) {
        return state.weapon == player
                && canBlock(player)
                && !player.isUsingItem()
                && player.getInventory().selected == state.slot
                && player.getMainHandItem().getItem() == state.item;
    }

    private static boolean canBlock(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping()
                && !Held.is(player)
                && !Knockdown.active(player);
    }

    @Nullable
    private static Guard guard(ServerPlayer player, ItemStack stack) {
        return DualWielding.of(player)
                .map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(player.registryAccess(), stack))
                .flatMap(found -> found.moveset().block())
                .orElse(null);
    }

    /** What one weapon's block does by itself, for its tooltip. */
    public static Optional<WeaponGuard.Block> about(
            RegistryAccess registries, ItemStack stack, WeaponGuard weapon) {
        BlockSettings settings = CombatConfig.get().block();
        return Movesets.of(registries, stack)
                .flatMap(found -> found.moveset().block())
                .map(guard -> {
                    double leak = BlockRules.leak(settings, guard.reduction(), weapon.blockLeak());
                    double stopped = WeaponGuard.Block.HIT * (1 - leak);
                    return new WeaponGuard.Block(
                            stopped, BlockRules.weaponCost(settings, stopped, weapon.blockCost()));
                });
    }

    /**
     * What a block does to a hit, asked where vanilla asks its shield.
     *
     * @param shield whether vanilla's shield takes it
     * @param amount the damage before armor, and after it what a weapon's block leaves
     * @return whether nothing gets through, as for a shield
     */
    public static boolean hit(
            ServerPlayer player, DamageSource source, boolean shield, Amount amount) {
        BlockSettings settings = CombatConfig.get().block();
        if (Knockdown.active(player) || Engine.replying(player)) return false;
        if (!shield
                && WeaponActions.guarding(player)
                && source.getEntity() != null
                && amount.get() > 0
                && eligible(source)
                && stops(player, source, 120)
                && counts(player, source, amount.get(), 0)
                && WeaponActions.catchHit(player, source.getEntity().getUUID())) {
            CombatSignals.BLOCK.invoker().onBlock(player, source, amount.get());
            return true;
        }
        if (!shield && player.isBlocking() && settings.shieldAngle() > 180) {
            shield = stops(player, source, settings.shieldAngle());
        }
        State state = PLAYERS.get(player.getUUID());
        if (shield) {
            Knockdown.guard(player, source, false);
            shieldHit(player, source, amount, state, settings);
            return true;
        }
        if (state == null || state.weapon == null || !holds(state, player)) {
            return false;
        }
        return weaponHit(player, source, amount, state, settings);
    }

    private static void shieldHit(
            ServerPlayer player,
            DamageSource source,
            Amount amount,
            @Nullable State state,
            BlockSettings settings) {
        float damage = amount.get();
        if (state == null) return;
        if (ShieldRules.braced(player)) state.plateUntil = now(player) + 18;
        boolean counts = counts(player, source, damage, 0) && first(player, source, state);
        if (eligible(source)
                && BlockRules.perfect(
                        now(player),
                        state.raisedAt,
                        state.fresh,
                        settings.shieldPerfectSeconds())) {
            if (counts) perfect(player, source, amount, settings, state, true);
            return;
        }
        if (!counts) return;
        if (ShieldRules.braced(player)) {
            var catchPose =
                    state.way == StepWay.NONE
                            ? "Give-and-Rise"
                            : "Brace-" + KnightCue.direction(player, state.way);
            KnightCue.send(player, wall(player) ? "" : catchPose, -1, damage);
            state.counter = new ShieldCounter(player, StepWay.NONE);
        }
        // A shield never breaks, as in vanilla: it takes what stamina there is.
        double cost =
                BlockRules.cost(settings, damage, share(source))
                        * settings.shieldCostFactor()
                        * ArmorWeight.of(player).blockCost();
        Staminas.spend(player, Math.min(cost, Staminas.get(player)));
        Shows.impact(player, ActionMessage.RECOIL, damage);
        CombatSignals.BLOCK.invoker().onBlock(player, source, damage);
    }

    private static boolean weaponHit(
            ServerPlayer player,
            DamageSource source,
            Amount amount,
            State state,
            BlockSettings settings) {
        Guard guard = guard(player, player.getMainHandItem());
        // Weapons don't stop explosions.
        if (guard == null
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || !stops(player, source, guard.angle())) {
            return false;
        }
        Knockdown.guard(player, source, false);
        float damage = amount.get();
        if (eligible(source)
                && BlockRules.perfect(
                        now(player), state.raisedAt, state.fresh, settings.perfectSeconds())) {
            if (counts(player, source, damage, 0) && first(player, source, state)) {
                perfect(player, source, amount, settings, state, false);
            }
            return true;
        }
        ArmorWeight weight = ArmorWeight.of(player);
        WeaponGuard weapon = WeaponGuard.of(player, player.getMainHandItem());
        if (DualWielding.of(player).isPresent()) {
            weapon = weapon.with(WeaponGuard.of(player, player.getOffhandItem()));
        }
        float left =
                (float)
                        (damage
                                * BlockRules.leak(
                                        settings,
                                        guard.reduction(),
                                        weight.blockLeak() * weapon.blockLeak()));
        if (!counts(player, source, damage, left) || !first(player, source, state)) {
            amount.set(left);
            return false;
        }
        float prevented = damage - left;
        double cost =
                BlockRules.weaponCost(
                        settings,
                        prevented,
                        weight.blockCost() * weapon.blockCost(),
                        share(source));
        if (!Staminas.spend(player, cost)) {
            state.brokenUntil = now(player) + BlockRules.ticks(settings.guardBreakSeconds());
            Shows.impact(player, ActionMessage.BROKEN, 0);
            guardBroke(player);
            drop(player, true);
            Knockdown.guard(player, source, true);
            return false;
        }
        amount.set(left);
        sound(player, SoundEvents.SHIELD_BLOCK, 0.8F, 1.4F);
        particles(player, source, ParticleTypes.CRIT, 6, 0.15);
        Shows.impact(player, ActionMessage.RECOIL, prevented);
        CombatSignals.BLOCK.invoker().onBlock(player, source, prevented);
        return false;
    }

    /** A face push can be caught without starting another reply. */
    public static boolean covers(ServerPlayer player, ServerPlayer attacker) {
        var source = player.damageSources().playerAttack(attacker);
        if (player.isBlocking())
            return stops(player, source, CombatConfig.get().block().shieldAngle());
        if (!isUp(player)) return false;
        Guard guard = guard(player, player.getMainHandItem());
        return guard != null && stops(player, source, guard.angle());
    }

    /** What ignores vanilla's shields ignores every block. */
    private static boolean stops(ServerPlayer player, DamageSource source, double angle) {
        Vec3 from = source.getSourcePosition();
        return !source.is(DamageTypeTags.BYPASSES_SHIELD)
                && !(source.getDirectEntity() instanceof AbstractArrow arrow
                        && arrow.getPierceLevel() > 0)
                && from != null
                && BlockRules.inFront(
                        player.calculateViewVector(0, player.getYHeadRot()),
                        player.position(),
                        from,
                        angle);
    }

    /**
     * False for a hit that vanilla ignores anyway, because it follows another too closely: such a
     * hit costs nothing and sets nothing off.
     *
     * @param left what the block would let through
     */
    private static boolean counts(
            ServerPlayer player, DamageSource source, float damage, float left) {
        return player.invulnerableTime <= 10
                || source.is(DamageTypeTags.BYPASSES_COOLDOWN)
                || (left > 0 ? left : damage)
                        > ((LivingEntityAccessor) player).slop_combat$lastHurt();
    }

    /** Whether this attacker wasn't just blocked, noting it for next time. */
    private static boolean first(ServerPlayer player, DamageSource source, State state) {
        Entity by =
                source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();
        if (by == null) {
            return true;
        }
        long now = now(player);
        Long last = state.blocked.get(by.getUUID());
        // The blows of a move come one by one, each only once.
        if (last != null
                && now - last < SAME_HIT_TICKS
                && PlayerStrikes.now(source.getEntity()) == null) {
            return false;
        }
        state.blocked.put(by.getUUID(), now);
        return true;
    }

    /** How much of a whole swing the hit is. */
    private static double share(DamageSource source) {
        var strike = PlayerStrikes.now(source.getEntity());
        return strike != null && strike.deals(source)
                ? strike.guard()
                : HitShare.of(source.getEntity());
    }

    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse("c:bosses"));
    private static final TagKey<DamageType> PARRY =
            TagKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.parse("slop_combat:perfect_blockable"));

    private static boolean eligible(DamageSource source) {
        return source.getEntity() == null
                || !source.getEntity().getType().is(BOSSES)
                || source.is(PARRY);
    }

    /** Close the perfect window after the whole group, even on a held return. */
    public static void spent(ServerPlayer player) {
        state(player).fresh = false;
    }

    private static void perfect(
            ServerPlayer player,
            DamageSource source,
            Amount amount,
            BlockSettings settings,
            State state,
            boolean shield) {
        if (state.spent
                || source.getEntity() instanceof ServerPlayer attacker && Engine.replying(attacker))
            return;
        state.spent = true;
        boolean trial = shield && ShieldRules.braced(player);
        if (trial) {
            spent(player);
            // A fixed target stays in front through the parry. Aim the return at it.
            boolean fixed =
                    source.getDirectEntity() instanceof Mob caught && StaggerBars.anchored(caught);
            state.counter =
                    new ShieldCounter(
                            player,
                            fixed ? StepWay.FORWARD : state.way,
                            fixed ? (Mob) source.getDirectEntity() : null);
            KnightCue.send(
                    player,
                    wall(player)
                            ? ""
                            : source.getDirectEntity()
                                            instanceof
                                            net.minecraft.world.entity.projectile.AbstractArrow
                                    ? "Arrow"
                                    : "Parry-" + KnightCue.direction(player, state.way),
                    -1,
                    amount.get());
            Deflection.catchHit(player, source, state.way);
        } else GuardReply.queue(player, shield ? player.getUsedItemHand() : null);
        float prevented = amount.get();
        sound(player, SoundEvents.ANVIL_LAND, 0.35F, 2F);
        sound(player, SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, 1.6F);
        particles(player, source, ParticleTypes.ELECTRIC_SPARK, 19, 0.4);
        CombatSignals.PERFECT_BLOCK.invoker().onBlock(player, source, prevented);
        // An ordinary shield target receives the shove's points on contact.
        // The weapon counter and dedicated boss bars still pay on the parry.
        if (!trial
                && source.getEntity() instanceof Mob mob
                && settings.perfectStagger() > 0
                && (!shield || !StaggerBars.usesKnockdown(mob))) {
            Stagger.add(mob, player, settings.perfectStagger());
        }
    }

    private static void guardBroke(ServerPlayer player) {
        sound(player, SoundEvents.SHIELD_BREAK, 1F, 0.7F);
        ItemStack weapon = player.getMainHandItem();
        particles(
                player, null, new ItemParticleOption(ParticleTypes.ITEM, weapon.copy()), 16, 0.15);
        particles(player, null, ParticleTypes.LARGE_SMOKE, 6, 0.03);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel()
                .playSound(
                        null,
                        player.getX(),
                        player.getEyeY(),
                        player.getZ(),
                        sound,
                        SoundSource.PLAYERS,
                        volume,
                        pitch);
    }

    /** A burst just in front of the player, toward where the hit came from if it is known. */
    private static void particles(
            ServerPlayer player,
            @Nullable DamageSource source,
            ParticleOptions particle,
            int count,
            double speed) {
        Vec3 from = source == null ? null : source.getSourcePosition();
        Vec3 way =
                from == null
                        ? player.getLookAngle()
                        : from.subtract(player.position()).multiply(1, 0, 1).normalize();
        Vec3 at = player.getEyePosition().add(way.scale(1.3)).add(0, -0.55, 0);
        player.serverLevel().sendParticles(particle, at.x, at.y, at.z, count, 0.1, 0.1, 0.1, speed);
    }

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

    private static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    private static void reply(ServerPlayer player, int number, int brokenTicks) {
        if (ServerPlayNetworking.canSend(player, GuardMessage.TYPE)) {
            ServerPlayNetworking.send(player, new GuardMessage(number, brokenTicks));
        }
    }

    /** The damage of the hit being blocked. */
    public interface Amount {
        float get();

        void set(float amount);
    }
}
