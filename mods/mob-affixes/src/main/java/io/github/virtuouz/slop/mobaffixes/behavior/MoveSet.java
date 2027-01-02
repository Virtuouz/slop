package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.Pick;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
    private static final AttachmentType<Boolean> STAGGERED =
            AttachmentRegistry.create(SlopMobAffixes.id("staggered"));

    /** Gives one mob another state than its title's, for tests of the engine. */
    static final AttachmentType<Supplier<Exposure>> STAND_IN =
            AttachmentRegistry.create(SlopMobAffixes.id("stand_in_exposure"));

    /** The name that starts the weak state, for the command and tests. */
    static final String VULNERABLE = "vulnerable";

    static final String PAUSE = "move.pause";
    private static final String GAP = "move.exposure_gap";

    private final Enrage enrage;
    private final List<Move> moves;
    private final double reference;

    /**
     * @param size how much larger than the normal mob the one was that its distances are meant for,
     *     which is also the size its model is drawn at. They grow from there with the boss: see
     *     {@link Reach} and {@link Exposure#grown}.
     * @param enrage plays once when its health falls below the limit
     * @param moves one of those that suit is picked at random. Basic attacks fill the gaps.
     */
    MoveSet(double size, Enrage enrage, List<Move> moves) {
        this.enrage = enrage;
        this.moves = moves;
        this.reference = size;
    }

    /** Until when it is still arriving. {@link #DUE} from its spawn to its first tick. */
    private static final AttachmentType<Long> ARRIVING =
            AttachmentRegistry.create(SlopMobAffixes.id("arriving"));

    private static final long DUE = -1;

    static void register() {
        // Loading the class registers the attachments.
    }

    /** While this is true the mob stands still and its normal AI waits. */
    public static boolean isAttacking(Mob mob) {
        return mob.hasAttached(ATTACK);
    }

    /** The move that is running, for tests. */
    static @Nullable Attack running(Mob mob) {
        return mob.getAttached(ATTACK);
    }

    static boolean isEnraged(Mob mob) {
        return mob.hasAttached(ENRAGED);
    }

    static boolean isExposed(Mob mob) {
        return mob.hasAttached(EXPOSED);
    }

    /** It is in a weak state that holds it where it is, or has yet to finish arriving. */
    static boolean isHeld(Mob mob) {
        if (mob.hasAttached(ARRIVING)) {
            return true;
        }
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
     * For a boss that doesn't count: the move that brings its state, used next when its stagger bar
     * is full.
     */
    @Nullable
    protected Move exposingMove() {
        return null;
    }

    /**
     * A special move ran to its end, for bosses that show how close their weak state is.
     *
     * @param done how many since the last state
     * @param limit how many it takes, which is less when enraged
     */
    protected void specialFinished(Mob mob, Values values, int done, int limit) {}

    /**
     * How long one that has just appeared takes to arrive. Meanwhile it plays {@code spawn}, stands
     * where it is, uses no move and can't be hurt.
     */
    protected int arrivalTicks(Mob mob) {
        return 0;
    }

    /** It has started to arrive, for its sounds. */
    protected void arriving(Mob mob) {}

    /** It has just appeared in the world, as opposed to having been loaded again. */
    final void arrive(Mob mob) {
        if (arrivalTicks(mob) > 0) {
            mob.setAttached(ARRIVING, DUE);
        }
    }

    /** Whether it is arriving, which is all it does then. */
    private boolean stillArriving(Mob mob) {
        Long until = mob.getAttached(ARRIVING);
        if (until == null) {
            return false;
        }
        long now = mob.level().getGameTime();
        if (until == DUE) {
            int ticks = arrivalTicks(mob);
            mob.setAttached(ARRIVING, now + ticks);
            BossPoses.play(mob, "spawn", ticks);
            arriving(mob);
        } else if (now >= until) {
            mob.removeAttached(ARRIVING);
            BossPoses.stop(mob);
            return false;
        }
        return true;
    }

    /** The boss's own protection or weakness. A weak state may switch it off. */
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        return 1;
    }

    @Override
    public final double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
        // Nothing but what kills outright.
        if (mob.hasAttached(ARRIVING) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return 0;
        }
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure == null) {
            return ownDamageMultiplier(mob, source, values);
        }
        double own = exposure.keepsProtection() ? ownDamageMultiplier(mob, source, values) : 1;
        return own * exposure.damageMultiplier(source);
    }

    final double designSize() {
        return reference;
    }

    final double growth(Mob mob) {
        double scale = mob.getAttributeValue(Attributes.SCALE);
        // Down to its skull it is as large a boss as before, or its guards' leash would shrink.
        AttributeModifier skull =
                mob.getAttribute(Attributes.SCALE).getModifier(Behaviors.UNSTRUNG_SIZE);
        return (skull == null ? scale : scale / (1 + skull.amount())) / reference;
    }

    static void hurtWhileExposed(Mob mob, DamageSource source) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null) {
            exposure.wounded(source);
        }
    }

    /** The fight is over: no move goes on, and the count towards its weak state starts again. */
    void calm(Mob mob) {
        Attack attack = mob.getAttached(ATTACK);
        if (attack != null) {
            end(attack);
        }
        mob.removeAttached(SPECIALS_DONE);
        mob.removeAttached(EXPOSURE_ASKED);
        mob.removeAttached(STAGGERED);
        mob.removeAttached(ROAR_DUE);
    }

    /** Ends the weak state of a mob that is leaving the world: see {@link Exposure#isLeaving}. */
    static void unload(Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null) {
            exposure.leave();
            unexpose(mob, exposure, Exposure.Ending.CUT_SHORT);
        }
    }

    /** Ends the weak state of a mob that died. */
    static void release(Mob mob) {
        Exposure exposure = mob.getAttached(EXPOSED);
        if (exposure != null) {
            unexpose(mob, exposure, Exposure.Ending.CUT_SHORT);
        }
    }

    @Override
    public void tick(Mob mob, Values values) {
        if (stillArriving(mob)) {
            return;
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
        Giants.closeIn(mob, exposure == null && attack == null);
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
        Move exposing = exposingDue(mob);
        if (exposing != null) {
            // Though it is resting, and whether or not anybody is near.
            startNow(exposing, mob, values);
            return;
        }
        List<Move> special = new ArrayList<>();
        List<Move> basic = new ArrayList<>();
        // Whom each move that could be used would be aimed at.
        Map<Move, List<LivingEntity>> aims = new HashMap<>();
        List<LivingEntity> fighters =
                Picks.fighters(mob).stream().filter(BossBlows::mayTarget).toList();
        if (!BossBlows.mayTarget(target)) {
            if (fighters.isEmpty()) return;
            target = fighters.getFirst();
        }
        for (Move move : moves) {
            if ((exposure == null || move.isBasic()) && Cooldowns.ready(mob, key(move))) {
                List<LivingEntity> aim = aims(mob, target, move, values, fighters);
                if (!aim.isEmpty()) {
                    aims.put(move, aim);
                    (move.isBasic() ? basic : special).add(move);
                }
            }
        }
        List<Move> best = special.isEmpty() ? basic : special;
        if (!best.isEmpty()) {
            Move move = best.get(mob.getRandom().nextInt(best.size()));
            startAt(move, mob, values, target, aims.get(move));
        }
    }

    /** Those a move could be aimed at, best first. See {@link Picks#candidates}. */
    private List<LivingEntity> aims(
            Mob mob, LivingEntity main, Move move, Values values, List<LivingEntity> fighters) {
        return Picks.candidates(
                mob,
                main,
                pick(mob, move, values),
                fighters,
                foe -> move.suits(mob, foe, values),
                foe -> mark(mob, foe, values),
                prefersMarked(move),
                move.name(),
                values);
    }

    /** A weak state decides for itself whom it turns to. */
    private static Pick pick(Mob mob, Move move, Values values) {
        return isExposed(mob) ? Pick.MAIN : Picks.of(values, move.name());
    }

    /** Starts a move aimed as its setting says, at one of those it could be aimed at. */
    private void startAt(
            Move move,
            Mob mob,
            Values values,
            @Nullable LivingEntity main,
            List<LivingEntity> aims) {
        Pick pick = pick(mob, move, values);
        LivingEntity aim = Picks.draw(mob, pick, aims);
        start(move, mob, values, aim != null ? aim : main, main, aims);
    }

    /**
     * For a move that is used whether anybody suits it or not: the mob's target, if nobody does.
     */
    private void startNow(Move move, Mob mob, Values values) {
        LivingEntity main = mob.getTarget();
        List<LivingEntity> aims =
                main == null || isExposed(mob)
                        ? List.of()
                        : aims(mob, main, move, values, Picks.fighters(mob));
        startAt(move, mob, values, main, aims);
    }

    /** How much the boss has marked this one, above 0 if it has. */
    protected double mark(Mob mob, LivingEntity foe, Values values) {
        return 0;
    }

    /** Whether a move goes for someone marked whatever its setting says. */
    protected boolean prefersMarked(Move move) {
        return false;
    }

    private boolean exposureDue(Mob mob, Values values) {
        return exposesByCount()
                && (mob.hasAttached(STAGGERED)
                        || mob.getAttachedOrElse(SPECIALS_DONE, 0) >= exposureLimit(mob, values))
                && Cooldowns.ready(mob, GAP);
    }

    /** The move a full stagger bar has made due, or null. */
    private @Nullable Move exposingDue(Mob mob) {
        return !isExposed(mob) && mob.hasAttached(STAGGERED) && Cooldowns.ready(mob, GAP)
                ? exposingMove()
                : null;
    }

    /** Whether this boss has a weak state at all. */
    final boolean hasState(Mob mob) {
        Supplier<Exposure> standIn = mob.getAttached(STAND_IN);
        return (standIn != null ? standIn.get() : newExposure()) != null;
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
        mob.removeAttached(STAGGERED);
        mob.getNavigation().stop();
        mob.setAttached(EXPOSED, exposure);
        exposure.start(this, mob, values);
        WeakStates.STARTED.invoker().onChange(mob);
        return true;
    }

    private static void unexpose(Mob mob, Exposure exposure, Exposure.Ending ending) {
        mob.removeAttached(EXPOSED);
        Values values = exposure.values;
        Cooldowns.start(mob, GAP, values.ticks("vulnerable_min_gap_seconds"));
        // Before its end, which may skip the rest.
        rest(mob, values);
        exposure.finish(ending);
        WeakStates.ENDED.invoker().onChange(mob);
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
                startNow(move, mob, values);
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
        Move exposing = exposingDue(mob);
        if (isExposed(mob)
                ? !mayUse(move, mob)
                : !move.isBasic()
                        && move != enrage
                        && move != exposing
                        && (exposing != null || exposureDue(mob, values) && hasState(mob))) {
            return false;
        }
        startNow(move, mob, values);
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
                start(move, mob, values, target, target, List.of());
                return true;
            }
        }
        return false;
    }

    private static void start(
            Move move,
            Mob mob,
            Values values,
            @Nullable LivingEntity target,
            @Nullable LivingEntity main,
            List<LivingEntity> aims) {
        Exposure exposure = mob.getAttached(EXPOSED);
        double speed = exposure != null && move.isBasic() ? exposure.basicSpeed() : 1;
        Attack attack = new Attack(move, mob, values, target, speed);
        mob.setAttached(ATTACK, attack);
        Giants.busy(mob);
        mob.getNavigation().stop();
        int cooldown = values.ticks(move.name() + "_cooldown_seconds");
        Cooldowns.start(mob, key(move), (int) Math.round(cooldown / speed));
        if (pick(mob, move, values) == Pick.ALL) {
            attack.spread = aims;
        }
        attack.start(main);
    }

    static String key(Move move) {
        return "move." + move.name();
    }

    private void advance(Attack attack, int tick, Values values) {
        if (attack.step(tick)) {
            end(attack);
            count(attack.move, attack.mob, values);
        }
    }

    static int movesDone(Mob mob) {
        return mob.getAttachedOrElse(SPECIALS_DONE, 0);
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
        attack.end();
        BossPoses.stop(mob);
        rest(mob, attack.values);
    }

    @Override
    public void onDeath(Mob mob, DamageSource source, Values values) {
        Attack attack = mob.removeAttached(ATTACK);
        if (attack != null) {
            attack.end();
        }
        BossPoses.stop(mob);
    }

    /**
     * Its stagger bar is full, which makes its weak state due: after the move it is making and no
     * sooner than the usual time after the last one. A boss that doesn't count moves uses its
     * {@link #exposingMove} next.
     */
    static void staggered(Mob mob) {
        if (!isExposed(mob)) {
            mob.setAttached(STAGGERED, true);
        }
    }

    /** A move asks for the weak state to start as soon as the move is over. */
    static void askForExposure(Mob mob) {
        mob.setAttached(EXPOSURE_ASKED, true);
    }
}
