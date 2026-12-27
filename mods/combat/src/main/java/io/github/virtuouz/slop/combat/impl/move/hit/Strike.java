package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Graph;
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
import org.jetbrains.annotations.Nullable;

/**
 * One blow against one victim, while {@code Player.attack} runs for it. The mixins ask here what a
 * blow does of all that vanilla does for a whole attack.
 */
public final class Strike {
    /** For so many ticks after a hit vanilla ignores weaker ones. */
    private static final int PROTECTED = 10;

    private final PlayerStrikes.State state;
    private final Graph.Blow blow;
    private final Graph.Side side;
    private final double damage;
    private final PlayerMoves.Doing action;
    private final double end;
    private final Optional<ItemStack> weapon;

    @Nullable private DamageSource source;
    @Nullable private LivingEntity dealt;

    /**
     * @param damage the factor on the weapon's damage
     * @param end when the blow is over
     * @param weapon that of a pair, if this is one's blow
     */
    Strike(
            PlayerStrikes.State state,
            Graph.Blow blow,
            Graph.Side side,
            double damage,
            PlayerMoves.Doing action,
            double end,
            Optional<ItemStack> weapon) {
        this.state = state;
        this.blow = blow;
        this.side = side;
        this.damage = damage;
        this.action = action;
        this.end = end;
        this.weapon = weapon;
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
        return state.attacked
                .computeIfAbsent(blow.id(), id -> new HashSet<>())
                .add(PlayerStrikes.body(target).getId());
    }

    /** What the blow does of a thing that a whole swing does once, such as pushing: at most all. */
    public double once() {
        return Worth.of(blow.share());
    }

    /** Whether this is the damage of the blow itself, and not of something that it set off. */
    public boolean deals(DamageSource by) {
        return by == source;
    }

    /** Whether the enchantments that act after a hit do so now: once in a whole swing's worth. */
    public boolean enchants(Entity target) {
        return state.enchants(PlayerStrikes.body(target).getUUID(), blow.share());
    }

    /** Instead of wearing the weapon for each enemy: by share, and once the blow is over. */
    public void wearLater(ItemStack stack, LivingEntity target) {
        // Wearing a mace ends its fall, so only one enemy gets the smash. That can't wait.
        if (stack.getItem() instanceof MaceItem && MaceItem.canSmashAttack(player())) {
            player().resetFallDistance();
        }
        if (state.worn.add(blow.id())
                && state.wear.computeIfAbsent(side, hand -> new Worth()).add(blow.share())) {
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
        source = by;
        if (!(PlayerStrikes.body(target) instanceof LivingEntity living)) {
            return call.hurt(part);
        }
        if (target instanceof EnderDragonPart scales && scales != scales.parentMob.head) {
            part = throughScales(part, amount);
        }
        float before = living.getHealth() + living.getAbsorptionAmount();
        float amountDone = part;
        boolean hurt = unprotected(living, () -> call.hurt(amountDone));
        float lost = before - living.getHealth() - living.getAbsorptionAmount();
        if (hurt && lost > 0) {
            dealt = living;
            CombatSignals.HIT
                    .invoker()
                    .onHit(player(), living, lost, action.heavy(), action.click());
            if (living instanceof Mob mob && blow.stagger() > 0) {
                Stagger.add(mob, player(), blow.stagger());
            }
        }
        return hurt;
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
    private static boolean unprotected(LivingEntity target, BooleanSupplier hurt) {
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
