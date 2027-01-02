package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Parts;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Profile.Budget;
import io.github.virtuouz.slop.combat.impl.move.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatEvents;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.OneBlow;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a player's blade does to whom it meets. The damage is vanilla's {@code Player.attack} with
 * the hand that struck, as in today's swings, but for the blow's part of it. Whatever vanilla does
 * once an attack counts by the blow's share, see {@link Strike}.
 */
public final class PlayerStrikes {
    /** As today's swings: a little more than the reach still counts as aimed at. */
    private static final double LENIENCE = 0.75;

    /** After so many ticks without a blow, the next one sets everything off at once again. */
    private static final int FORGET = 200;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();

    /** The blow being done right now, for the mixins. */
    @Nullable private static Strike now;

    private PlayerStrikes() {}

    /** One player's running action, and what small blows have saved up. */
    static final class State {
        final ServerPlayer player;
        int action;
        @Nullable ActionCredit credit;
        private final Map<Integer, Double> stagger = new HashMap<>();
        // Whom each blow of the action attacked, by the entity's number.
        final Map<String, Set<Integer>> attacked = new HashMap<>();
        final Set<String> worn = new HashSet<>();
        // Both begin empty: a weapon wears by one after a whole swing's worth.
        final Map<Graph.Side, Worth> wear = new HashMap<>();
        final Map<UUID, Seen> victims = new HashMap<>();
        final List<Wear> waiting = new ArrayList<>();
        // What was hurt in this tick and isn't shown yet.
        final Map<Met, Impact> impacts = new LinkedHashMap<>();

        private State(ServerPlayer player) {
            this.player = player;
        }

        /** A flurry can earn one hammer heavy, or its strongest blow if a pack gives it more. */
        double stagger(int victim, double points) {
            double paid = stagger.getOrDefault(victim, 0.0);
            double limit = Math.max(40, points);
            if (paid >= limit) {
                return 0;
            }
            double gain = Math.min(points, limit - paid);
            stagger.put(victim, paid + gain);
            return gain;
        }

        /** Whether an enchantment's effect on this victim is due. The first blow sets it off. */
        boolean enchants(UUID victim, double share) {
            Seen seen = victims.computeIfAbsent(victim, id -> new Seen(share));
            seen.at = tick(player);
            return seen.worth.add(share);
        }
    }

    private static final class Seen {
        final Worth worth;
        long at;

        private Seen(double first) {
            worth = Worth.atOnce(first);
        }
    }

    /** A weapon that wears once its blow is over, so that on its last point it hits them all. */
    record Wear(int action, double end, Graph.Side side, ItemStack weapon, LivingEntity first) {}

    /** Somebody whom an action hurt in this tick. */
    record Met(LivingEntity victim, int action) {}

    /** What all blows of the tick did together, as the hardest of them came. */
    record Impact(int blow, float damage, float hardest, Impacts.Aim aim) {
        Impact with(Impact later) {
            boolean harder = later.hardest > hardest;
            return new Impact(
                    Math.max(blow, later.blow),
                    damage + later.damage,
                    Math.max(hardest, later.hardest),
                    harder ? later.aim : aim);
        }
    }

    /** Equal for all hits of one blow. */
    private record Key(int action, @Nullable Visit visit, String blow) {}

    /** Actual loss belongs to this call, even when a HIT listener attacks again. */
    public record Result(Entity owner, float loss, @Nullable Budget credit) {}

    /** Pin the first budget even when the opening node misses. */
    public static void enter(ServerPlayer player, Run run) {
        State state = state(player);
        if (state.action != run.action() || state.credit == null) {
            state.action = run.action();
            var rules = run.plan().profile().rules().orElseThrow();
            state.credit = new ActionCredit(rules.nodes().get(run.node()).budget());
        }
    }

    public static void register() {
        MobMovement.register();
        ServerTickEvents.END_SERVER_TICK.register(Parts.STRIKES.server(PlayerStrikes::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            State state = PLAYERS.remove(handler.player.getUUID());
            if (state != null) {
                List.copyOf(state.waiting).forEach(wear -> wear(state.player, wear));
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYERS.clear());
    }

    /**
     * Whether a player's blade may meet this at all: enemies always, and anything else that can be
     * attacked, such as animals, villagers and boats, only while the player looks at it.
     */
    public static boolean aims(ServerPlayer player, Entity target) {
        return (Targets.sweptUp(player, target)
                        || Targets.attackable(player, target) && looksAt(player, target))
                && player.level().getWorldBorder().isWithinBounds(target.blockPosition());
    }

    private static boolean looksAt(ServerPlayer player, Entity target) {
        Vec3 eyes = player.getEyePosition();
        double far = player.entityInteractionRange() + LENIENCE;
        return Recovery.parts(target).stream()
                .map(part -> part.inflate(.3))
                .anyMatch(box ->
                        box.contains(eyes)
                                || box.clip(eyes, eyes.add(player.getLookAngle().scale(far)))
                                        .isPresent());
    }

    /**
     * Guard, roll, the damage of the hand that struck, and what a hit sets off, which counts by
     * {@link Graph.Blow#share}. Returns whether somebody was really hurt by it.
     */
    public static boolean strike(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        return resolve(player, run, blow, contact, victim) != null;
    }

    /** Only the defending hand's face. A displacement never emits a damaging HIT. */
    public static void shove(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        Entity owner = EnemyHitboxes.owner(victim);
        if (!Engine.replying(player)
                || !(owner instanceof LivingEntity living)
                || Immovable.is(living)
                || Rolls.protects(living)
                || living.isInvulnerable()
                || living instanceof ServerPlayer defender
                        && (!player.server.isPvpAllowed()
                                || defender.getAbilities().invulnerable
                                || Blocks.covers(defender, player))
                || !Targets.sweptUp(player, victim)
                || player.isAlliedTo(owner)) return;
        var ledger = state(player).credit;
        if (ledger == null || !ledger.attempt(Sync.visit(player, run), run, blow, owner.getId()))
            return;
        var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
        var paid =
                ledger.take(
                        owner.getId(),
                        node.budget(),
                        node.blows().get(blow.id()).share(),
                        contact.power());
        Vec3 away = living.position().subtract(player.position());
        if (away.horizontalDistanceSqr() < 1e-5 || paid.push() <= 0) return;
        var trace =
                CombatEvents.observed()
                        ? StrikeTrace.begin(player, run, blow, contact, victim, living, 0)
                        : null;
        if (StaggerBars.usesKnockdown(living)) {
            double points = blow.impact().knockPoints();
            if (points < 0) points = 15;
            if (points > 0) {
                if (living instanceof Mob mob) Stagger.add(mob, player, points);
                else if (living instanceof ServerPlayer defender)
                    Stagger.add(defender, player.damageSources().playerAttack(player), points);
            }
        }
        var beforePush = living.getDeltaMovement();
        double rise = beforePush.y;
        if (!Knockdown.active(living)) living.knockback(paid.push(), -away.x, -away.z);
        // Keep existing vertical motion. A face push adds at most a small hop.
        var pushed = living.getDeltaMovement();
        if (pushed.y > rise + 0.10) living.setDeltaMovement(pushed.x, rise + 0.10, pushed.z);
        if (!beforePush.equals(living.getDeltaMovement())) MobMovement.watch(living);

        if (living instanceof ServerPlayer) living.hurtMarked = true;
        boolean opened =
                blow.interrupts()
                        && living instanceof Mob mob
                        && StaggerBars.interrupt(mob, player);
        if (opened) Engine.stop(living);
        if (trace != null) trace.result("", "shove", opened, blow);
    }

    @Nullable
    public static Result resolve(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        Parts.STRIKES.enter();
        try {
            return strikeUnmeasured(player, run, blow, contact, victim);
        } finally {
            Parts.STRIKES.exit();
        }
    }

    @Nullable
    private static Result strikeUnmeasured(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        boolean trial = run.plan().profile().rules().isPresent();
        Entity owner = trial ? EnemyHitboxes.owner(victim) : body(victim);
        Visit visit = trial ? Sync.visit(player, run) : null;
        ActionCredit ledger = null;
        if (trial) {
            enter(player, run);
            ledger = state(player).credit;
            if (!ledger.attempt(visit, run, blow, owner.getId())) return null;
        }
        // A blow before may have killed it, or made it a friend.
        if (!Targets.attackable(player, victim)) {
            return null;
        }
        PlayerMoves.Doing action = doing(player, run);
        boolean off = contact.side() == Graph.Side.OFF;
        // A weapon of a pair that broke strikes no more, and nobody hits with a bare hand instead.
        if (action.pair().isPresent() ? hand(player, off).isEmpty() : off) {
            return null;
        }
        State state = state(player);
        if (!trial && (state.action != run.action() || state.credit != null)) {
            state.credit = null;
            state.action = run.action();
            state.attacked.clear();
            state.stagger.clear();
            state.worn.clear();
        }
        var stand = Engine.standing(player).orElseGet(() -> Travel.stand(player));
        double ticks = blow.impact().staggerTicks();
        double carryPush = 0;
        var curve = blow.impact().response();
        boolean traceHead = trial && CombatEvents.observed() && blow.edge().equals("head");
        Vec3 speed =
                traceHead || !curve.isEmpty()
                        ? Cut.velocity(run, blow, stand, contact.time())
                        : Vec3.ZERO;
        Budget credit = null;
        if (trial) {
            var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
            var share = node.blows().get(blow.id()).share();
            if (!curve.isEmpty()) {
                var response = Response.at(curve, speed.length());
                var cap = node.budget();
                ticks = Math.min(ticks, response.ticks());
                carryPush = Math.min(cap.push() * share.push(), response.push());
                share =
                        new Budget(
                                share.damage(),
                                cap.stagger() == 0
                                        ? 0
                                        : Math.min(
                                                share.stagger(), response.points() / cap.stagger()),
                                cap.push() == 0
                                        ? 0
                                        : Math.min(share.push(), response.push() / cap.push()),
                                share.exhaustion(),
                                share.proc(),
                                share.resource(),
                                share.wear());
            }
            credit =
                    ledger.take(
                            owner.getId(),
                            node.budget(),
                            share,
                            contact.power(),
                            run.plan().id().toString().equals("sketch:scythe")
                                    ? contact.power()
                                    : 1);
        }
        double damage =
                (trial ? credit.damage() : blow.damage())
                        * action.factor()
                        * io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.of(run)
                                .force(player, run, owner)
                        * ofPair(action.pair(), off)
                        * Walk.multiplier(player, run, contact.time());
        Strike strike =
                new Strike(
                        state,
                        credit,
                        ledger,
                        victim,
                        owner,
                        blow,
                        contact.side(),
                        damage,
                        action,
                        run.time(blow.at().end()),
                        action.pair().isPresent()
                                ? Optional.of(hand(player, off))
                                : Optional.empty(),
                        !curve.isEmpty() && speed.lengthSqr() > 1e-8
                                ? Impacts.Aim.along(speed, true)
                                : Cut.aim(
                                        run,
                                        blow,
                                        stand,
                                        contact.time(),
                                        contact.place(),
                                        // A last blow that interrupts comes down as hard.
                                        action.heavy() || blow.interrupts()),
                        run.part().blows().indexOf(blow),
                        carry(
                                player,
                                run,
                                blow,
                                stand,
                                contact,
                                owner.position().subtract(player.position()),
                                owner.getDeltaMovement(),
                                ticks,
                                carryPush));
        LivingEntityAccessor access = (LivingEntityAccessor) player;
        // Right after switching, the attributes are still the old item's.
        access.slop_combat$updateEquipment();
        // The file says how strong it is, not vanilla's own cooldown.
        access.slop_combat$setAttackStrengthTicker(10_000);
        if (run.part().stride().fallBonus().isPresent()) player.resetFallDistance();
        else softLanding(player, run, contact.time());
        Runnable attack = () -> player.attack(victim);
        Runnable hit =
                () ->
                        HitShare.during(
                                player,
                                strike.proc(),
                                strike.resource(),
                                () ->
                                        OneBlow.during(
                                                new Key(
                                                        run.action(),
                                                        visit,
                                                        trial
                                                                ? Late.Visit.key(run, blow)
                                                                : blow.id()),
                                                off ? () -> HandSwap.run(player, attack) : attack));
        StrikeTrace trace =
                trial && CombatEvents.observed() && owner instanceof LivingEntity living
                        ? StrikeTrace.begin(
                                player, run, blow, contact, victim, living, speed.length())
                        : null;
        Strike before = now;
        now = strike;
        try {
            hit.run();
        } finally {
            now = before;
            if (trial && !strike.harmed()) ledger.denied(owner.getId(), credit);
        }
        boolean interrupted = false;
        if ((blow.interrupts() || blow.impact().staggerTicks() > 0)
                && strike.dealt() instanceof Mob mob
                && (blow.impact().staggerTicks() > 0
                        ? StaggerBars.stumble(
                                mob,
                                player,
                                ticks * contact.power(),
                                curve.isEmpty() ? null : ledger,
                                blow.impact().carryLimit() > 0)
                        : StaggerBars.interrupt(mob, player))) {
            interrupted = true;
            Engine.stop(mob);
        }
        if (trial
                && strike.harmed()
                && blow.id().equals("scythe_harvest_1")
                && run.plan().id().toString().equals("sketch:scythe_harvest")
                && owner instanceof LivingEntity mob
                && !(mob instanceof Player)
                && mob.getBbWidth() < 1.25
                && mob.getBbHeight() < 3
                && !Immovable.is(mob)) {
            var pull = player.position().subtract(mob.position()).multiply(1, 0, 1);
            mob.setDeltaMovement(
                    pull.normalize().scale(Math.min(.88, pull.length() * .35)).add(0, .14, 0));
            mob.hurtMarked = true;
        }
        if (trace != null) trace.end(strike, interrupted, blow);
        return strike.harmed() ? new Result(trial ? owner : victim, strike.loss(), credit) : null;
    }

    // Leave room for the next pass as the fighter advances and the victim recovers.
    // On a normal floor horizontal motion decays by .91 * .6 per tick, so a kick of
    // (1 - .546) blocks/tick carries a grounded target about one block.
    private static Vec3 carry(
            ServerPlayer player,
            Run run,
            Graph.Blow blow,
            Stand stand,
            Contact contact,
            Vec3 relative,
            Vec3 motion,
            double ticks,
            double carryPush) {
        double carryLimit = blow.impact().carryLimit();
        if (carryLimit <= 0 || carryPush <= 0) return Vec3.ZERO;
        for (var next : run.part().blows()) {
            if (next.at().first() < blow.at().end()) continue;
            double until = run.time(next.contact().orElse(next.at().first()));
            Vec3 drift = run.stepped(until).subtract(run.stepped(contact.time()));
            Vec3 forward = Vec3.directionFromRotation(0, (float) stand.yaw());
            double gap = relative.dot(forward);
            double chase = Math.clamp(-motion.dot(forward) * 2, 0, .12);
            double pursuit = chase * Math.max(0, until - contact.time() - ticks);
            // A straggler inside the spin can stop the final stride. The outside
            // targets should only ride as far as the fighter can follow.
            double travel = drift.z;
            if (next.id().equals("rise") && gap > 1.5) {
                var lane =
                        player.getBoundingBox()
                                .expandTowards(forward.scale(1.2))
                                .inflate(.08, 0, .08);
                for (var other :
                        player.level()
                                .getEntities(
                                        player,
                                        lane,
                                        e -> e instanceof LivingEntity && e.isAlive())) {
                    Vec3 delta = other.position().subtract(player.position());
                    double ahead = delta.dot(forward);
                    if (ahead > 0
                            && ahead < 1.35
                            && delta.subtract(forward.scale(ahead)).horizontalDistance() < .68)
                        travel = Math.min(travel, Math.max(0, ahead - .7));
                }
            }
            double room = travel + 2.16 - gap + pursuit;
            // Carry at most the next step and the distance earned by speed. A victim
            // already inside the ring needs the shortfall to the near rim as well.
            double shortfall = Math.max(0, 2.08 - gap + pursuit * .45);
            double allowance = travel + .4 * carryPush / .454 + shortfall;
            return forward.scale(Math.clamp(Math.min(room, allowance), 0, carryLimit) * .454);
        }
        return Vec3.ZERO;
    }

    /** What the action is. A move that no key began is one light click with what the hands hold. */
    private static PlayerMoves.Doing doing(ServerPlayer player, Run run) {
        if (Engine.replying(player))
            return new PlayerMoves.Doing(run.plan().id(), Optional.empty(), false, 1, 1);
        return PlayerMoves.doing(player, run)
                .orElseGet(() ->
                        new PlayerMoves.Doing(
                                run.plan().id(), DualWielding.of(player), false, 1, 1));
    }

    /**
     * What the hand's weapon adds to a pair's blow: the pair's bonus, and less for the slower
     * weapon, as in today's swings. The hands share the move's damage in its file already.
     */
    static double ofPair(Optional<DualWielding.Pair> pair, boolean off) {
        return pair.map(two ->
                        Overrides.settings().damageBonus()
                                * (off ? two.offSpeed() : two.mainSpeed())
                                / two.speed())
                .orElse(1.0);
    }

    // The real hands, whichever way round a hit reads them.
    private static ItemStack hand(Player player, boolean off) {
        var inventory = player.getInventory();
        return off ? inventory.offhand.getFirst() : inventory.items.get(inventory.selected);
    }

    /**
     * A hop or leap that belongs to the move is no jump: coming down from it makes no hit critical.
     * A deeper fall counts as ever.
     */
    private static void softLanding(ServerPlayer player, Run run, double time) {
        double top = 0;
        for (Graph.Place place : run.step()) {
            top = Math.max(top, place.at().y);
        }
        if (run.lifts()) {
            var lift = run.part().stride().lift();
            for (Graph.Height key : lift) {
                if (key.tick() > run.tick(time)) break;
                if (key.blocks() == 0 && key.tick() < run.tick(time)) top = 0;
                top = Math.max(top, key.blocks());
            }
            top -= lift.getFirst().blocks();
        }
        var arc = run.ballistic();
        if (arc != null) top = arc.position(arc.peak()).y;
        double fell = top - run.stepped(time).y;
        // The node before this one was the flight, and it is over.
        boolean landed = run.before() > 0;
        if (landed || fell > 0 && player.fallDistance <= fell + 0.1) {
            player.resetFallDistance();
        }
    }

    /** What a knockback makes of its target's motion, as {@code Swings.push} does for swings. */
    public static Vec3 push(LivingEntity target, Vec3 motion) {
        return now == null ? motion : now.push(target, motion);
    }

    /** The blow that the attacker is doing right now, or null. */
    @Nullable
    public static Strike now(@Nullable Entity attacker) {
        return now != null && now.player() == attacker ? now : null;
    }

    /** The weapon of a pair whose blow this is, as {@code Swings.striking} says it for swings. */
    public static Optional<ItemStack> striking(Player player) {
        Strike strike = now(player);
        return strike == null ? Optional.empty() : strike.weapon();
    }

    static Entity body(Entity target) {
        return target instanceof EnderDragonPart part ? part.parentMob : target;
    }

    private static State state(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        // Another body after a death.
        if (state == null || state.player != player) {
            if (state != null) {
                List.copyOf(state.waiting).forEach(wear -> wear(player, wear));
            }
            state = new State(player);
            PLAYERS.put(player.getUUID(), state);
        }
        return state;
    }

    private static long tick(ServerPlayer player) {
        return player.server.getTickCount();
    }

    private static void tick(MinecraftServer server) {
        long tick = server.getTickCount();
        for (State state : PLAYERS.values()) {
            state.impacts.forEach((met, hit) ->
                    Impacts.send(
                            state.player, met.action, hit.blow, met.victim, hit.damage, hit.aim));
            state.impacts.clear();
            if (!state.waiting.isEmpty()) {
                int running = Engine.of(state.player).map(Run::action).orElse(-1);
                List<Wear> due =
                        state.waiting.stream()
                                .filter(wear -> wear.end <= tick || wear.action != running)
                                .toList();
                state.waiting.removeAll(due);
                due.forEach(wear -> wear(state.player, wear));
            }
            state.victims.values().removeIf(seen -> tick - seen.at > FORGET);
        }
    }

    private static void wear(ServerPlayer player, Wear wear) {
        Runnable wears =
                () -> {
                    wear.weapon.postHurtEnemy(wear.first, player);
                    if (wear.weapon.isEmpty() && wear.weapon == player.getMainHandItem()) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    }
                };
        if (wear.side == Graph.Side.OFF) {
            HandSwap.run(player, wears);
        } else {
            wears.run();
        }
    }
}
