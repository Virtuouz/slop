package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/**
 * A titled miniboss's own attacks, used one at a time, and its weak state: an {@link Exposure} that
 * starts after a number of special moves. Neither is saved, so one that was cut short by a restart
 * or an unloaded chunk is simply gone.
 */
class MoveSet implements Behavior {
    private static final AttachmentType<Attack> ATTACK =
            AttachmentRegistry.create(SlopMobAffixes.id("attack"));
    private static final AttachmentType<Boolean> ENRAGED =
            AttachmentRegistry.create(SlopMobAffixes.id("enraged"));
    private static final AttachmentType<Boolean> ROAR_DUE =
            AttachmentRegistry.create(SlopMobAffixes.id("roar_due"));
    private static final AttachmentType<Exposure> EXPOSED =
            AttachmentRegistry.create(SlopMobAffixes.id("exposed"));
    private static final AttachmentType<Integer> SPECIALS_DONE =
            AttachmentRegistry.create(SlopMobAffixes.id("specials_done"));
    private static final AttachmentType<Boolean> EXPOSURE_ASKED =
            AttachmentRegistry.create(SlopMobAffixes.id("exposure_asked"));

    /** Gives one mob another state than its title's, for tests of the engine. */
    static final AttachmentType<Supplier<Exposure>> STAND_IN =
            AttachmentRegistry.create(SlopMobAffixes.id("stand_in_exposure"));

    /** The name that starts the weak state, for the command and tests. */
    static final String VULNERABLE = "vulnerable";

    static final String PAUSE = "move.pause";
    private static final String GAP = "move.exposure_gap";
    private static final float TURN_DEGREES = 12;

    private final Enrage enrage;
    private final List<Move> moves;
    private final AttributeModifier size;
    private final double reference;

    /**
     * @param size how much larger than the normal mob it is, to fit its model. Distances in weak
     *     states are meant for this size: see {@link Exposure#grown}.
     * @param enrage plays once when its health falls below the limit
     * @param moves one of those that suit is picked at random. Basic attacks fill the gaps.
     */
    MoveSet(double size, Enrage enrage, List<Move> moves) {
        this.enrage = enrage;
        this.moves = moves;
        this.reference = size;
        this.size =
                new AttributeModifier(
                        SlopMobAffixes.id("boss_size"),
                        size - 1,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    static void register() {
        // Loading the class registers the attachments.
    }

    /** While this is true the mob stands still and its normal AI waits. */
    public static boolean isAttacking(Mob mob) {
        return mob.hasAttached(ATTACK);
    }

    static boolean isEnraged(Mob mob) {
        return mob.hasAttached(ENRAGED);
    }

    static boolean isExposed(Mob mob) {
        return mob.hasAttached(EXPOSED);
    }

    /** It is in a weak state that holds it where it is. */
    static boolean isHeld(Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        return exposure != null && exposure.control() == Exposure.Control.HELD;
    }

    /** It is in a weak state that switches off its own protection. */
    static boolean isUnprotected(Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        return exposure != null && !exposure.keepsProtection();
    }

    /** Its weak state if it is in one of this kind, for code that reacts to the world. */
    static <T extends Exposure> @Nullable T exposure(Mob mob, Class<T> kind) {
        Exposure exposure = mob.getAttached(EXPOSED);
        return kind.isInstance(exposure) ? kind.cast(exposure) : null;
    }

    /** A new weak state of this boss, or null while it has none. */
    @Nullable
    protected Exposure newExposure() {
        return null;
    }

    /** False for a boss that only enters its state when a move asks with {@link Attack#expose}. */
    protected boolean exposesByCount() {
        return true;
    }

    /**
     * A special move ran to its end, for bosses that show how close their weak state is.
     *
     * @param done how many since the last state
     * @param limit how many it takes, which is less when enraged
     */
    protected void specialFinished(Mob mob, Values values, int done, int limit) {}

    /** The boss's own protection or weakness. A weak state may switch it off. */
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        return 1;
    }

    @Override
    public final double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure == null) {
            return ownDamageMultiplier(mob, source, values);
        }
        double own = exposure.keepsProtection() ? ownDamageMultiplier(mob, source, values) : 1;
        return own * exposure.damageMultiplier(source);
    }

    final double growth(Mob mob) {
        return mob.getAttributeValue(Attributes.SCALE) / reference;
    }

    static void hurtWhileExposed(Mob mob, DamageSource source) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null) {
            exposure.wounded(source);
        }
    }

    /** Ends the weak state of a mob that died or is being unloaded. */
    static void release(Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null) {
            unexpose(mob, exposure, Exposure.Ending.CUT_SHORT);
        }
    }

    @Override
    public void tick(Mob mob, Values values) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null && !scale.hasModifier(size.id())) {
            scale.addTransientModifier(size);
        }
        long now = mob.level().getGameTime();
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null && now - exposure.lastTick > 1) {
            unexpose(mob, exposure, Exposure.Ending.CUT_SHORT); // its chunk stopped ticking
            exposure = null;
        }
        // Enraging in the middle of a weak state waits until it is over.
        if (exposure == null) {
            updateRage(mob, values);
        } else {
            Exposure.Ending ending = exposure.advance();
            if (ending != null) {
                unexpose(mob, exposure, ending);
            }
        }

        Attack attack = mob.getAttached(ATTACK);
        if (attack != null && now - attack.lastTick > 1) {
            // Its chunk stopped ticking. Finishing now would strike without a warning.
            end(attack);
            mob.removeAttached(EXPOSURE_ASKED);
            return;
        }
        if (attack != null) {
            attack.lastTick = now;
            advance(attack, (int) (now - attack.start), values);
        } else {
            choose(mob, values);
        }
    }

    private static void updateRage(Mob mob, Values values) {
        boolean enraged = mob.getHealth() < mob.getMaxHealth() * values.get("enrage_health");
        if (enraged == isEnraged(mob)) {
            return;
        }
        mob.setAttached(ENRAGED, enraged ? true : null);
        mob.setAttached(ROAR_DUE, enraged ? true : null);
        if (!isAttacking(mob)) {
            // In the middle of a move this would cut its animation short. Its end sends it too.
            BossPoses.update(mob);
        }
    }

    private void choose(Mob mob, Values values) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure == null) {
            if (mob.removeAttached(EXPOSURE_ASKED) != null && expose(mob, values)) {
                return;
            }
            if (mob.hasAttached(ROAR_DUE) && Cooldowns.ready(mob, PAUSE)) {
                mob.removeAttached(ROAR_DUE);
                if (tryStart(enrage, mob, values)) {
                    return;
                }
            }
            if (exposureDue(mob, values) && Cooldowns.ready(mob, PAUSE) && expose(mob, values)) {
                return;
            }
        } else if (!exposure.mayUseBasics()) {
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target == null
                || target.level() != mob.level()
                || !Effects.canAffect(target)
                || !Cooldowns.ready(mob, PAUSE)) {
            return;
        }
        List<Move> special = new ArrayList<>();
        List<Move> basic = new ArrayList<>();
        for (Move move : moves) {
            if ((exposure == null || move.isBasic())
                    && Cooldowns.ready(mob, key(move))
                    && move.suits(mob, target, values)) {
                (move.isBasic() ? basic : special).add(move);
            }
        }
        List<Move> best = special.isEmpty() ? basic : special;
        if (!best.isEmpty() && mob.hasLineOfSight(target)) {
            start(best.get(mob.getRandom().nextInt(best.size())), mob, values, target);
        }
    }

    private boolean exposureDue(Mob mob, Values values) {
        return exposesByCount()
                && mob.getAttachedOrElse(SPECIALS_DONE, 0) >= exposureLimit(mob, values)
                && Cooldowns.ready(mob, GAP);
    }

    private static int exposureLimit(Mob mob, Values values) {
        return values.whole(
                isEnraged(mob) ? "vulnerable_enraged_after_moves" : "vulnerable_after_moves");
    }

    /** Starts the weak state, if this boss has one. */
    private boolean expose(Mob mob, Values values) {
        Supplier<Exposure> standIn = mob.getAttached(STAND_IN);
        Exposure exposure = standIn != null ? standIn.get() : newExposure();
        if (exposure == null) {
            return false;
        }
        mob.removeAttached(SPECIALS_DONE);
        mob.removeAttached(EXPOSURE_ASKED);
        mob.getNavigation().stop();
        mob.setAttached(EXPOSED, exposure);
        exposure.start(this, mob, values);
        return true;
    }

    private static void unexpose(Mob mob, Exposure exposure, Exposure.Ending ending) {
        mob.removeAttached(EXPOSED);
        Values values = exposure.values;
        Cooldowns.start(mob, GAP, values.ticks("vulnerable_min_gap_seconds"));
        // Before its end, which may skip the rest.
        rest(mob, values);
        exposure.finish(ending);
    }

    private static void rest(Mob mob, Values values) {
        Cooldowns.start(mob, PAUSE, Math.max(20, values.ticks("pause_seconds")));
    }

    /** The names of its moves, without the enrage. */
    final List<String> moveNames() {
        return moves.stream().map(Move::name).toList();
    }

    /** Starts a move by name even if it is resting, for tests and the command. */
    final boolean force(String name, Mob mob, Values values) {
        if (isAttacking(mob)) {
            return false;
        }
        if (name.equals(VULNERABLE)) {
            return !isExposed(mob) && expose(mob, values);
        }
        for (Move move : name.equals(Enrage.NAME) ? List.of(enrage) : moves) {
            if (move.name().equals(name) && (!isExposed(mob) || mayUse(move, mob))) {
                start(move, mob, values, mob.getTarget());
                return true;
            }
        }
        return false;
    }

    /** Starts a move if the mob is free and the move is ready. */
    final boolean tryStart(Move move, Mob mob, Values values) {
        if (isAttacking(mob) || !Cooldowns.ready(mob, PAUSE) || !Cooldowns.ready(mob, key(move))) {
            return false;
        }
        // No special moves in a weak state, or once one is due.
        if (isExposed(mob)
                ? !mayUse(move, mob)
                : !move.isBasic()
                        && move != enrage
                        && exposureDue(mob, values)
                        && (mob.hasAttached(STAND_IN) || newExposure() != null)) {
            return false;
        }
        start(move, mob, values, mob.getTarget());
        return true;
    }

    private static boolean mayUse(Move move, Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        return exposure != null && exposure.mayUseBasics() && move.isBasic();
    }

    /** For a weak state that picks the moment of a basic attack itself. */
    final boolean useBasic(String name, Mob mob, Values values, @Nullable LivingEntity target) {
        for (Move move : moves) {
            if (move.name().equals(name)
                    && move.isBasic()
                    && !isAttacking(mob)
                    && Cooldowns.ready(mob, key(move))) {
                start(move, mob, values, target);
                return true;
            }
        }
        return false;
    }

    private static void start(Move move, Mob mob, Values values, @Nullable LivingEntity target) {
        Exposure exposure = mob.getAttached(EXPOSED);
        double speed = exposure != null && move.isBasic() ? exposure.basicSpeed() : 1;
        Attack attack = new Attack(move, mob, values, target, speed);
        mob.setAttached(ATTACK, attack);
        mob.getNavigation().stop();
        int cooldown = values.ticks(move.name() + "_cooldown_seconds");
        Cooldowns.start(mob, key(move), (int) Math.round(cooldown / speed));
        BossPoses.play(mob, move.name(), attack.windUp);
        move.begin(attack);
    }

    static String key(Move move) {
        return "move." + move.name();
    }

    private void advance(Attack attack, int tick, Values values) {
        if (attack.reachable() && attack.move.facesTarget(attack, tick)) {
            face(attack.mob, attack.target);
        }
        if (tick < attack.windUp) {
            attack.move.warn(attack, tick);
        } else if (tick == attack.windUp) {
            attack.move.strike(attack);
        } else {
            attack.move.follow(attack, tick - attack.windUp);
        }
        if (tick >= attack.windUp + attack.move.recovery(attack)) {
            end(attack);
            count(attack.move, attack.mob, values);
        }
    }

    static void countMoves(Mob mob, int done) {
        mob.setAttached(SPECIALS_DONE, done);
    }

    private void count(Move move, Mob mob, Values values) {
        if (move.isBasic() || move == enrage) {
            return;
        }
        int done = mob.getAttachedOrElse(SPECIALS_DONE, 0) + 1;
        countMoves(mob, done);
        specialFinished(mob, values, done, exposureLimit(mob, values));
    }

    private static void end(Attack attack) {
        Mob mob = attack.mob;
        mob.removeAttached(ATTACK);
        attack.move.end(attack);
        BossPoses.stop(mob);
        rest(mob, attack.values);
    }

    @Override
    public void onDeath(Mob mob, DamageSource source, Values values) {
        Attack attack = mob.removeAttached(ATTACK);
        if (attack != null) {
            attack.move.end(attack);
        }
        BossPoses.stop(mob);
    }

    /** A move asks for the weak state to start as soon as the move is over. */
    static void askForExposure(Mob mob) {
        mob.setAttached(EXPOSURE_ASKED, true);
    }

    private static void face(Mob mob, LivingEntity target) {
        mob.lookAt(target, TURN_DEGREES, 30);
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
    }
}
