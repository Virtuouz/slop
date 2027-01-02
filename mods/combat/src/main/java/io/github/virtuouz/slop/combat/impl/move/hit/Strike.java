package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Profile.Budget;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.HashSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One blow against one victim, while {@code Player.attack} runs for it. The mixins ask here what a
 * blow does of all that vanilla does for a whole attack.
 */
public final class Strike {
    /** For so many ticks after a hit vanilla ignores weaker ones. */
    private static final int PROTECTED = 10;

    private final PlayerStrikes.State state;
    @Nullable private final Budget credit;
    @Nullable private final ActionCredit ledger;
    private final Entity part;
    private final Entity owner;
    private boolean attacked;
    private boolean forwarded;
    private float loss;
    private double wear;

    double wear() {
        return wear;
    }

    private final Graph.Blow blow;
    private final Graph.Side side;
    private final double damage;
    private final PlayerMoves.Doing action;
    private final double end;
    private final Optional<ItemStack> weapon;

    private final Impacts.Aim aim;
    private final int place;
    private final Vec3 carry;

    @Nullable private DamageSource source;
    // While the game takes health from it, and what it had before.
    @Nullable private LivingEntity hurting;
    private float before;
    @Nullable private LivingEntity dealt;

    /**
     * @param damage the factor on the weapon's damage
     * @param end when the blow is over
     * @param weapon that of a pair, if this is one's blow
     * @param place which of its node's blows it is
     */
    Strike(
            PlayerStrikes.State state,
            @Nullable Budget credit,
            @Nullable ActionCredit ledger,
            Entity part,
            Entity owner,
            Graph.Blow blow,
            Graph.Side side,
            double damage,
            PlayerMoves.Doing action,
            double end,
            Optional<ItemStack> weapon,
            Impacts.Aim aim,
            int place,
            Vec3 carry) {
        this.state = state;
        this.credit = credit;
        this.ledger = ledger;
        this.part = part;
        this.owner = owner;
        this.blow = blow;
        this.side = side;
        this.damage = damage;
        this.action = action;
        this.end = end;
        this.weapon = weapon;
        this.aim = aim;
        this.place = place;
        this.carry = carry;
    }

    ServerPlayer player() {
        return state.player;
    }

    Optional<ItemStack> weapon() {
        return weapon;
    }

    /** Whether somebody lost health, and not only a boat or a stand fell over. */
    boolean harmed() {
        return dealt != null;
    }

    /** Who lost health and lives on, or null. */
    @Nullable
    LivingEntity dealt() {
        return dealt != null && dealt.isAlive() ? dealt : null;
    }

    /**
     * False if this blow already attacked it. The engine knows hitboxes only one by one, and
     * several may stand for one body: a dragon's parts, or a boss's that pass the attack on to it.
     * So this is asked for each attack, also the passed on ones.
     */
    public boolean firstAttack(Entity target) {
        if (credit != null) {
            if (!attacked && target == part) {
                attacked = true;
                return true;
            }
            // Boss parts forward to Player.attack once before vanilla calls hurt.
            if (target == owner && owner != part && !forwarded && source == null) {
                forwarded = true;
                return true;
            }
            return false;
        }
        return state.attacked
                .computeIfAbsent(blow.id(), id -> new HashSet<>())
                .add(PlayerStrikes.body(target).getId());
    }

    float loss() {
        return loss;
    }

    double proc() {
        return credit == null ? blow.share() : credit.proc();
    }

    double resource() {
        return credit == null ? blow.share() : credit.resource();
    }

    public double guard() {
        return credit == null ? blow.share() : credit.damage();
    }

    public double exhaustion() {
        return credit == null ? Worth.of(blow.share()) : harmed() ? credit.exhaustion() : 0;
    }

    public double push() {
        return (credit == null ? Worth.of(blow.share()) : credit.push())
                * blow.impact().pushStrength();
    }

    /** Whether this is the damage of the blow itself, and not of something that it set off. */
    public boolean deals(DamageSource by) {
        return by == source;
    }

    /** Whether the enchantments that act after a hit do so now: once in a whole swing's worth. */
    public boolean enchants(Entity target) {
        if (credit != null && (!harmed() || credit.proc() <= 0)) return false;
        return state.enchants(
                (credit == null ? PlayerStrikes.body(target) : owner).getUUID(), proc());
    }

    /** Instead of wearing the weapon for each enemy: by share, and once the blow is over. */
    public void wearLater(ItemStack stack, LivingEntity target) {
        if (credit != null && !harmed()) return;
        // Wearing a mace ends its fall, so only one enemy gets the smash. That can't wait.
        if (stack.getItem() instanceof MaceItem && MaceItem.canSmashAttack(player())) {
            player().resetFallDistance();
        }
        double share =
                credit == null
                        ? (state.worn.add(blow.id()) ? blow.share() : 0)
                        : ledger.wear(side, blow.id(), credit.wear());
        wear = share;
        if (share > 0 && state.wear.computeIfAbsent(side, hand -> new Worth()).add(share)) {
            state.waiting.add(new PlayerStrikes.Wear(state.action, end, side, stack, target));
        }
    }

    @FunctionalInterface
    public interface Damage {
        boolean hurt(float amount);
    }

    /**
     * Does the damage of {@code Player.attack}: the blow's part of it, past the protection that a
     * blow before or another attacker gave the victim.
     *
     * @param amount that of a whole swing
     * @param call vanilla's damage call, given the amount
     */
    public boolean damage(Entity target, DamageSource by, float amount, Damage call) {
        float part = (float) (amount * damage);
        if (credit != null && part <= 0) return false;
        source = by;
        if (!((credit == null ? PlayerStrikes.body(target) : owner)
                instanceof LivingEntity living)) {
            return call.hurt(part);
        }
        if (target instanceof EnderDragonPart scales && scales != scales.parentMob.head) {
            part = throughScales(part, amount);
        }
        before = living.getHealth() + living.getAbsorptionAmount();
        hurting = living;
        float amountDone = part;
        boolean hurt;
        try {
            hurt = unprotected(living, () -> call.hurt(amountDone));
        } finally {
            hurting = null;
        }
        float lost = lost(living);
        if (hurt && lost > 0) {
            dealt = living;
            loss = lost;
            state.impacts.merge(met(living), impact(lost), PlayerStrikes.Impact::with);
            CombatSignals.HIT
                    .invoker()
                    .onHit(player(), living, lost, action.heavy(), action.click());
            if (living instanceof Mob || living instanceof ServerPlayer) {
                double gain =
                        StaggerBars.usesKnockdown(living)
                                ? StaggerBars.knockPoints(
                                        action.weapon(), blow.impact().knockPoints())
                                : credit == null
                                        ? state.stagger(living.getId(), blow.stagger())
                                        : credit.stagger();
                if (gain > 0) {
                    if (living instanceof Mob mob) Stagger.add(mob, player(), gain);
                    else Stagger.add((ServerPlayer) living, by, gain);
                }
            }
        }
        return hurt;
    }

    private float lost(LivingEntity target) {
        return before - target.getHealth() - target.getAbsorptionAmount();
    }

    private PlayerStrikes.Met met(LivingEntity target) {
        return new PlayerStrikes.Met(target, state.action);
    }

    private PlayerStrikes.Impact impact(float lost) {
        return new PlayerStrikes.Impact(place, lost, lost, aim);
    }

    /**
     * The push of a light blow keeps the feet on the ground. What Knockback or a sprint adds
     * afterwards is vanilla's, hop and all.
     */
    Vec3 push(LivingEntity target, Vec3 motion) {
        if (target != hurting) {
            return motion;
        }
        MobMovement.watch(target);
        if (blow.impact().staggerTicks() > 0) {
            Vec3 base = target.getDeltaMovement().multiply(.5, 1, .5);
            double strength = motion.subtract(base).horizontalDistance();
            Vec3 way =
                    target.position().subtract(player().position()).multiply(1, 0, 1).normalize();
            if (!blow.impact().response().isEmpty()) {
                double tilt = aim.tilt();
                double flat = Math.sqrt(Math.max(0, 1 - tilt * tilt));
                way = new Vec3(-Math.sin(aim.angle()) * flat, -tilt, Math.cos(aim.angle()) * flat);
            }
            if (blow.impact().carryLimit() > 0) {
                Vec3 front = Vec3.directionFromRotation(0, player().getYRot());
                Vec3 offset = target.position().subtract(player().position()).multiply(1, 0, 1);
                Vec3 lateral = offset.subtract(front.scale(offset.dot(front)));
                way = way.multiply(1, 0, 1).normalize().scale(.67).subtract(lateral.scale(.69));
                if (push() > 0) base = base.add(carry.scale(strength / (.4 * push())));
            }
            if (!blow.impact().response().isEmpty() && blow.impact().carryLimit() == 0)
                way = way.multiply(1, 0, 1).normalize().scale(.94).add(0, .35, 0);
            if (blow.impact().lift() > 0 && push() > 0)
                base = base.add(0, blow.impact().lift() * strength / (.4 * push()), 0);
            return base.add(way.scale(strength));
        }
        if (blow.impact().pushDirection().isPresent()) {
            // Redirect only vanilla's impulse, after resistance and blocking. Keep its braking.
            Vec3 before = target.getDeltaMovement();
            Vec3 base = before.multiply(0.5, 1, 0.5);
            double strength = motion.subtract(base).horizontalDistance();
            double flat = strength * Math.sqrt(Math.max(0, 1 - aim.tilt() * aim.tilt()));
            return base.add(
                    -Math.sin(aim.angle()) * flat,
                    -aim.tilt() * strength,
                    Math.cos(aim.angle()) * flat);
        }
        PlayerStrikes.Impact all = impact(lost(target));
        PlayerStrikes.Impact earlier = state.impacts.get(met(target));
        if (earlier != null) {
            all = earlier.with(all);
        }
        return Impacts.keepsFooting(target, all.damage(), all.aim())
                ? Impacts.grounded(target, motion)
                : motion;
    }

    /**
     * Off its head the dragon takes a quarter and up to one point more of every hit. That point
     * would make many small blows far stronger than a large one, so of a part of a swing it takes
     * that part of what the whole one would do.
     */
    static float throughScales(float part, float whole) {
        if (part >= whole || whole <= 0) {
            return part;
        }
        float takes = (whole / 4 + Math.min(whole, 1)) * part / whole;
        return takes <= 1.25F ? takes / 1.25F : (takes - 1) * 4;
    }

    /**
     * Vanilla ignores a second hit for half a second. A blow goes past that, and leaves it running
     * for everybody else: at least as strong as it was.
     */
    public static boolean unprotected(LivingEntity target, BooleanSupplier hurt) {
        LivingEntityAccessor access = (LivingEntityAccessor) target;
        int protection = target.invulnerableTime;
        float last = access.slop_combat$lastHurt();
        target.invulnerableTime = 0;
        boolean done = hurt.getAsBoolean();
        if (!done && target.invulnerableTime == 0) {
            target.invulnerableTime = protection;
        } else if (protection > PROTECTED
                && last > access.slop_combat$lastHurt()
                // A boss keeps such a pause for each player, see HitPauses.
                && !Harm.isBoss(target)) {
            access.slop_combat$setLastHurt(last);
        }
        return done;
    }
}
