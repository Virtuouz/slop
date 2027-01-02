package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beast.BeastBehavior;
import io.github.virtuouz.slop.bosses.bula.GazeAttack;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The attacks of one boss: what goes on, and what comes next by its {@link FightRules}. The boss
 * tells it of everything that breaks an attack off.
 */
public final class Attacks {
    /** The second of a pair is given up if it can't begin for so long. */
    private static final int PAIR_TICKS = 100;

    /** What a landmark calls is asked again so much later if it found no way. */
    private static final int CALL_RETRY = 100;

    /** An operator who isn't in the fight can still try an attack from this near. */
    private static final double WATCHED_FROM = 64;

    private final Boss boss;
    private final ResourceLocation fight;
    private final AttackMemory memory;
    private final List<Attack<?>> running = new ArrayList<>();
    private final Situation situation = new Situation();
    @Nullable private Next next;
    private boolean awaited;

    /** What was drawn before the pause was over, and waits for its time. */
    @Nullable private Choice.Pick drawn;

    /** A command is about to begin one. */
    private boolean ordering;

    private final Watch watch = new Watch();
    private final Threats threats = new Threats();

    /** Whom the next attack is for. */
    @Nullable private LivingEntity focus;

    /** How much further round the body stands than it faces, by the last move it did. */
    double stands;

    // Until when attacks of a sort are held back.
    private final Map<String, Long> heldBack = new HashMap<>();

    // The last move of the combat engine that it began, and when.
    @Nullable private ResourceLocation move;
    private long moveBegan;

    /** What a landmark began last, and which one it was. */
    @Nullable private Attack<?> called;

    private String calledBy = "";
    private boolean hadTarget;
    private List<String> why = List.of();
    private IntUnaryOperator chance;
    @Nullable private FightRules testRules;

    // From before a restart: whether an attack was cut short, and those that begin again.
    private boolean interrupted;
    private ListTag resumed = new ListTag();
    private boolean loaded;

    /** The second of a pair, which begins when the first has let go. */
    private static final class Next {
        final PairEntry pair;
        final Attack<?> first;
        int gap;
        int patience = PAIR_TICKS;

        Next(PairEntry pair, Attack<?> first) {
            this.pair = pair;
            this.first = first;
            gap = pair.gap();
        }
    }

    /**
     * @param fight the id of its file
     */
    public Attacks(Boss boss, ResourceLocation fight) {
        this(boss, fight, new AttackMemory());
    }

    private Attacks(Boss boss, ResourceLocation fight, AttackMemory memory) {
        this.boss = boss;
        this.fight = fight;
        this.memory = memory;
        chance = most -> boss.getRandom().nextInt(most);
    }

    /**
     * The same fight with the attacks of another file. What already came, rests or was reached
     * stays so. End those of this file first.
     */
    public Attacks with(ResourceLocation other) {
        Attacks next = new Attacks(boss, other, memory);
        next.hadTarget = hadTarget;
        next.chance = chance;
        return next;
    }

    public Boss boss() {
        return boss;
    }

    /** Other rules than the files', for this one boss. For tests. See {@link FightFiles#with}. */
    public void setRules(@Nullable FightRules rules) {
        testRules = rules;
    }

    /** What draws among the possible attacks: a number from 0 to the given one, without it. */
    public void setChance(IntUnaryOperator draw) {
        chance = draw;
    }

    @Nullable
    private FightRules rules() {
        return testRules != null ? testRules : FightFiles.get(fight);
    }

    @Nullable
    private FightTable table() {
        FightRules rules = rules();
        return rules == null ? null : rules.table(boss.level().getDifficulty(), boss.phase() + 1);
    }

    /**
     * The boss's own numbers from its file, at this difficulty.
     *
     * @param type what its {@link BossNumbers} are read into
     * @return null if there is no file for it that can be read, or none of these in it
     */
    @Nullable
    public <N> N numbers(Class<N> type) {
        FightTable table = table();
        return table != null && type.isInstance(table.boss()) ? type.cast(table.boss()) : null;
    }

    // What goes on

    boolean clear(Object settings, Vec3 from, LivingEntity target) {
        return settings instanceof GazeAttack.Numbers
                ? GazeAttack.clear(boss, from, target)
                : boss.terrain().clear(boss, from, target);
    }

    public boolean resting() {
        // The first pause starts later in this tick, when the draw sees the new target.
        if (!hadTarget && boss.getTarget() != null) {
            FightTable table = table();
            if (table != null && !table.steady() && !table.fromReady() && table.firstPause() > 0) {
                return true;
            }
        }
        return memory.opening > 0 || memory.pause > 0 || next != null;
    }

    /** Test the same hard limits as the draw, without drawing or changing its focus. */
    public boolean reaches(Vec3 from, LivingEntity target) {
        FightTable table = table();
        if (table == null || resting()) {
            return false;
        }
        Situation probe = new Situation();
        probe.origin = from;
        probe.opponent = target;
        probe.collect();
        for (AttackEntry entry : table.attacks()) {
            if ((entry.weight() > 0 || entry.first())
                    && Choice.hard(entry, table, memory, probe) == null) {
                return true;
            }
        }
        return false;
    }

    /** The names of those that go on, also those of which only something is left. */
    public List<String> running() {
        return running.stream().map(attack -> attack.entry().name()).toList();
    }

    void beginsMove(ResourceLocation began) {
        move = began;
        moveBegan = boss.level().getGameTime();
    }

    /** For so many ticks attacks of this sort are held back, for {@code held_back} to measure. */
    void holdBack(String sort, int ticks) {
        heldBack.put(sort, boss.level().getGameTime() + ticks);
    }

    boolean isHeldBack(String sort) {
        return heldBack.getOrDefault(sort, 0L) > boss.level().getGameTime();
    }

    /** The move of the combat engine that it does right now, or null. */
    @Nullable
    public ResourceLocation move() {
        return move != null && MoveDriver.busy(boss) ? move : null;
    }

    /** How many ticks ago that began. */
    public int moveAge() {
        return (int) (boss.level().getGameTime() - moveBegan);
    }

    /** One of them hasn't let go of the boss. */
    public boolean isBusy() {
        for (Attack<?> attack : running) {
            if (!attack.isFree()) {
                return true;
            }
        }
        return false;
    }

    /** Whether it stays where it is, for an attack. */
    public boolean still() {
        return running.stream().anyMatch(attack -> !attack.isFree() && attack.still());
    }

    /** Whether it may turn to its target. */
    public boolean turns() {
        return running.stream().allMatch(attack -> attack.isFree() || attack.turns());
    }

    /**
     * Another attack waits until those that go on are over. One that could go on for as long as it
     * likes should come to its end.
     */
    public boolean isAwaited() {
        return awaited || next != null;
    }

    /** Whether a full stagger bar brings it down now. */
    public boolean staggers() {
        return running.stream().noneMatch(attack -> attack.entry().kind().isSteadfast());
    }

    /**
     * Whether a full stagger bar has to wait: its file lets it end its attack first, as long as
     * that one has hold of it.
     */
    public boolean kneelsLater() {
        FightTable table = table();
        return table != null && table.kneelsAfterMove() && isBusy();
    }

    private boolean free() {
        return boss.isAlive()
                && !boss.isArriving()
                && !boss.isWeak()
                && !boss.isGone()
                && !boss.isChanging();
    }

    public void tick() {
        Parts.ATTACKS.enter();
        try {
            tickMeasured();
        } finally {
            Parts.ATTACKS.exit();
        }
    }

    private void tickMeasured() {
        if (interrupted) {
            interrupted = false;
            boss.behavior().tidy(boss);
        }
        FightTable table = table();
        if (table != null && !resumed.isEmpty()) {
            resume(table);
        }
        for (Attack<?> attack : List.copyOf(running)) {
            if (attack.isOver()) {
                continue;
            }
            boolean finished = attack.step();
            int limit = attack.entry().kind().limit();
            if (finished) {
                end(attack, Ending.WHOLE);
            } else if (limit > 0 && attack.tick >= limit && !attack.isOver()) {
                SlopBosses.LOGGER.error(
                        "{} of {} didn't end by itself", attack.entry().name(), fight);
                end(attack, Ending.STOPPED);
            } else if (attack.entry().kind().isHoldingFollowers() && !attack.isFree()) {
                boss.followers().hold(2);
            }
        }
        boolean steady = table != null && table.steady();
        if (boss.isAlive() && !boss.isArriving()) {
            boss.behavior().beforeChoice(boss);
            if (steady) {
                if (memory.fresh) {
                    memory.pause = table.firstPause();
                }
                memory.fresh = false;
                memory.rest();
                shortenPause();
            }
        }
        if (table != null && boss.isAlive() && boss.fight().engaged()) {
            memory.reached(table, health());
            if (boss.tickCount % Threats.EVERY == 0) {
                threats.look(prey(Fight.Pick.ALL));
            }
            if (boss.tickCount % Watch.LOOK_TICKS == 0 && table.watches()) {
                watch.look(
                        boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL),
                        boss.level().getGameTime());
            }
        }
        // One of them may have brought the boss down.
        if (table == null || !free() || boss.terrain().committed()) {
            awaited = false;
            return;
        }
        if (steady) {
            if (boss.fight().engaged()) {
                memory.fought();
            }
        } else if (table.fromReady()) {
            restWhenReady(table);
        } else {
            restWhileFighting(table);
        }
        if (next != null) {
            second(table);
        }
        goOn(table);
        if (boss.getTarget() != null && next == null && !isBusy()) {
            boss.behavior().waits(boss);
        }
        if (table.fromReady() && boss.fight().engaged()) {
            // After the choice, so that a rest of so many ticks has as many between.
            memory.tick();
        }
    }

    private void goOn(FightTable table) {
        // What brings it down comes before anything new.
        if (!boss.isBroughtDown() && (!boss.isNoAi() || boss.behavior().attacksWithoutAi())) {
            awaited = false;
            if (!landmark(table)) {
                choose(table);
            }
        }
    }

    /**
     * It has run its course, maybe between two ticks. If there is no pause after it, the next one
     * begins right here.
     */
    void goOnFrom(Attack<?> attack) {
        if (attack.isOver()) {
            return;
        }
        end(attack, Ending.WHOLE);
        FightTable table = table();
        if (table == null || !free() || boss.terrain().committed()) {
            return;
        }
        if (next != null) {
            second(table);
        }
        goOn(table);
    }

    /** With {@code first_pause_from} ready. */
    private void restWhenReady(FightTable table) {
        // What it was about to do before a restart is forgotten.
        memory.fresh |= loaded;
        loaded = false;
        if (memory.fresh && !boss.behavior().isOccupied(boss)) {
            memory.pause = table.firstPause();
            memory.fresh = false;
        }
        shortenPause();
    }

    /** Without {@code steady_pauses}: they only run while the boss could attack. */
    private void restWhileFighting(FightTable table) {
        if (boss.fight().engaged()) {
            memory.tick();
        }
        boolean target = boss.getTarget() != null;
        if (target && !hadTarget) {
            memory.opening = Math.max(memory.opening, table.firstPause());
        } else if (memory.opening > 0) {
            memory.opening--;
        }
        hadTarget = target;
        shortenPause();
    }

    private void shortenPause() {
        if (memory.pause > 0 && next == null && !isBusy() && !boss.behavior().isOccupied(boss)) {
            memory.pause--;
        }
    }

    private float health() {
        return boss.getHealth() / boss.getMaxHealth();
    }

    /**
     * What belongs to this moment of the fight goes before everything else, once nothing has hold
     * of the boss.
     *
     * @return whether it began, or nothing else may begin before it
     */
    private boolean landmark(FightTable table) {
        // Its moments are for somebody to see.
        if (table.landmarks().isEmpty() || memory.opening > 0 || boss.getTarget() == null) {
            return false;
        }
        for (Landmark due : Landmark.due(table, memory, health())) {
            if (landmark(table, due)) {
                return true;
            }
        }
        return false;
    }

    /** The same for one of them. One that isn't possible now leaves the turn to the next. */
    private boolean landmark(FightTable table, Landmark due) {
        AttackEntry entry = due.attack() == null ? null : table.attack(due.attack());
        if (entry != null) {
            situation.refresh();
            Block block = Choice.beside(entry, table, situation);
            if (block == Block.RUNNING || !situation.wants(entry)) {
                return false;
            }
            awaited = block != null;
        }
        awaited |= next != null || isBusy();
        // A new phase cries out first.
        if (awaited || boss.animation().equals("phase")) {
            return true;
        }
        AttackMemory.Mark mark = memory.mark(due.name());
        List<String> reasons = new ArrayList<>();
        reasons.add(
                due.what()
                        + ": chosen, landmark "
                        + due.name()
                        + " at "
                        + Choice.number(due.at() * 100)
                        + " % of its health");
        if (entry != null) {
            Attack<?> begun = begin(table, entry, null);
            if (begun == null) {
                mark.wait = Math.max(1, entry.retry());
                return false;
            }
            called = begun;
            calledBy = due.name();
        } else if (!due.call().begin(this, due.settings())) {
            mark.wait = CALL_RETRY;
            return false;
        }
        mark.came = true;
        mark.wait = due.every();
        why = List.copyOf(reasons);
        return true;
    }

    /** As if it had just arrived: the first pause of its file begins, if that is for then. */
    public void beginAfresh() {
        memory.fresh = true;
    }

    /** The boss chooses nothing for so many ticks. What goes before all others still can come. */
    public void rest(int ticks) {
        memory.pause = Math.max(memory.pause, ticks);
    }

    /**
     * The shares of health at which its phases from the second on begin, or null if its file leaves
     * that to the config.
     */
    @Nullable
    public List<Double> phaseStarts() {
        FightTable table = table();
        return table == null || table.phaseStarts().isEmpty() ? null : table.phaseStarts();
    }

    /** Before dropping a group rule, see whether its move can reach another fighter. */
    private void seekFocus(FightTable table) {
        if (focus == null
                || table.rules().isEmpty()
                || table.nobodyAlone() == 0
                || drawn != null
                || resting()
                || situation.busy()
                || situation.players() < 2) {
            return;
        }
        for (SortRule rule : table.rules()) {
            if (!rule.forPlayers(situation.players()) || !rule.presses(table, memory.recent)) {
                continue;
            }
            if (canOffer(table, rule)) {
                return;
            }
            LivingEntity original = focus;
            for (LivingEntity other : others(table)) {
                situation.refresh();
                focus = other;
                if (canOffer(table, rule)) {
                    return;
                }
            }
            situation.refresh();
            focus = original;
        }
    }

    private boolean canOffer(FightTable table, SortRule rule) {
        for (AttackEntry entry : table.attacks()) {
            if (entry.sorts().contains(rule.sort())
                    && Choice.drawable(entry, table, memory, situation)) {
                return true;
            }
        }
        return false;
    }

    private void choose(FightTable table) {
        // Each that finds no way to begin leaves the turn to another.
        for (int i = 0; i <= table.attacks().size(); i++) {
            situation.refresh();
            // While a second one waits for its turn, only what goes first may come before it.
            if (drawn != null && drawn.attack() != table.attack(drawn.attack().name())) {
                // Its numbers have changed since.
                drawn = null;
            }
            if (!BossBlows.mayTarget(focus)) return;
            seekFocus(table);
            Choice.Decision decision = Choice.decide(table, memory, situation, chance, drawn);
            for (LivingEntity other : others(table)) {
                if (decision.pick() != null || decision.awaited() != null || situation.busy()) {
                    break;
                }
                // Nothing reaches the one it wants, and that is no reason to stand about.
                situation.refresh();
                focus = other;
                decision = Choice.decide(table, memory, situation, chance, drawn);
            }
            if (decision.pick() == null) {
                focus = boss.getTarget();
            }
            awaited = decision.awaited() != null;
            Choice.Pick pick = decision.pick();
            if (pick == null) {
                return;
            }
            if (!pick.attack().first()) {
                if (memory.pause > pick.attack().kind().lead()) {
                    drawn = pick;
                    return;
                }
                drawn = null;
            }
            List<String> reasons = new ArrayList<>();
            reasons.add(
                    (pick.pair() == null
                                    ? pick.attack().name()
                                    : pick.pair().first() + " + " + pick.pair().then())
                            + ": chosen, "
                            + pick.why());
            reasons.addAll(Choice.explain(table, memory, situation));
            Attack<?> begun = begin(table, pick.attack(), null);
            if (begun != null) {
                why = List.copyOf(reasons);
                if (pick.pair() != null) {
                    next = new Next(pick.pair(), begun);
                }
                return;
            }
        }
    }

    private void second(FightTable table) {
        AttackEntry then = table.attack(next.pair.then());
        if (then == null) {
            next = null;
            return;
        }
        if (!disjoint(next.first.reserved(), then.kind().reserves()) || --next.gap >= 0) {
            return;
        }
        situation.refresh();
        if (Choice.hard(then, table, memory, situation) == null) {
            next = null;
            begin(table, then, null);
        } else if (--next.patience <= 0) {
            next = null;
        }
    }

    private static boolean disjoint(Set<String> one, Set<String> other) {
        return one.stream().noneMatch(other::contains);
    }

    @Nullable
    private Attack<?> begin(FightTable table, AttackEntry entry, @Nullable CompoundTag saved) {
        if (saved == null && !ordering && !BossBlows.mayTarget(focus())) return null;
        Attack<?> attack = entry.kind().make(this, entry);
        running.add(attack);
        if (!attack.start(saved)) {
            running.remove(attack);
            attack.end(Ending.STOPPED);
            // One from before a restart had nothing left to do.
            if (saved == null) {
                memory.past(entry.name()).refused = entry.retry();
            }
            return null;
        }
        for (Attack<?> last : List.copyOf(running)) {
            if (last != attack
                    && entry.kind().isFollowingItself()
                    && last.entry().name().equals(entry.name())) {
                end(last, Ending.WHOLE);
            }
        }
        if (saved == null && entry.restsFromStart()) {
            memory.past(entry.restsWith()).cooldown = entry.cooldown();
        }
        if (boss.terrain().mobile(boss) && !attack.isFree()) {
            boss.getNavigation().stop();
        }
        memory.begun(table, entry.name());
        situation.refresh();
        memory.ruledOut(table, situation);
        return attack;
    }

    boolean isOrdering() {
        return ordering;
    }

    void pauseFor(int ticks) {
        memory.pause = ticks;
    }

    int pauseAfter(AttackEntry entry) {
        FightTable table = table();
        return entry.pause() >= 0 ? entry.pause() : table == null ? 0 : table.pause();
    }

    void finishNow(Attack<?> attack) {
        if (!attack.isOver()) {
            end(attack, Ending.WHOLE);
        }
    }

    void letGo(Attack<?> attack) {
        AttackEntry entry = attack.entry();
        if (entry.pause() >= 0) {
            memory.pause = entry.pause();
        } else if (!entry.first()) {
            FightTable table = table();
            memory.pause = table == null ? 0 : table.pause();
        }
    }

    private void end(Attack<?> attack, Ending ending) {
        for (Attack<?> guest : List.copyOf(running)) {
            if (guest.entry().during().equals(attack.entry().name()) && !guest.isOver()) {
                end(guest, ending == Ending.WHOLE ? Ending.STOPPED : ending);
            }
        }
        if (ending == Ending.PHASE && attack == called && !attack.isFree()) {
            // Its moment was cut off by the next one, so it hasn't had it yet.
            AttackMemory.Mark mark = memory.mark(calledBy);
            mark.came = false;
            mark.wait = 0;
        }
        if (attack == called) {
            called = null;
        }
        attack.end(ending);
        running.remove(attack);
        if (!attack.isFree()) {
            letGo(attack);
        }
        if (!attack.entry().restsFromStart()) {
            memory.past(attack.entry().restsWith()).cooldown = attack.entry().cooldown();
        }
    }

    // What the boss tells

    /** Ends all that don't survive this. */
    public void breakOff(Ending ending) {
        next = null;
        awaited = false;
        if (ending == Ending.UNLOADED && !running.isEmpty()) {
            // The game saves the boss only after this. As at a restart, what begins again has to be
            // known then, or one that is under the ground stays there.
            resumed = save().getList("again", Tag.TAG_COMPOUND);
            interrupted = true;
        }
        // Also a blow of a move that is over but still waits for a player's slow line.
        MoveDriver.stop(boss);
        for (Attack<?> attack : List.copyOf(running)) {
            boolean survives = attack.entry().kind().survives(ending) && attack.survives(ending);
            if (!attack.isOver() && !survives) {
                end(attack, ending);
            }
        }
        if (ending == Ending.PHASE) {
            memory.phaseTicks = 0;
        }
        FightTable table = table();
        if (ending == Ending.WEAK && table != null && table.fromReady()) {
            memory.fresh = true;
        }
        if (ending == Ending.GAVE_UP) {
            memory.clear();
            watch.clear();
            threats.clear();
            hadTarget = false;
        }
    }

    void breakOff(Attack<?> attack) {
        if (!attack.isOver()) {
            end(attack, Ending.STOPPED);
        }
    }

    /** It stopped raising its followers, done or not. */
    public void reviveEnded(boolean done) {
        List.copyOf(running)
                .forEach(attack -> {
                    if (!attack.isOver()) {
                        attack.reviveEnded(done);
                    }
                });
    }

    public void bossHurt(@Nullable String part, DamageSource source, float lost) {
        if (source.getDirectEntity() instanceof Projectile projectile) {
            watch.hitBy(projectile);
        }
        List.copyOf(running)
                .forEach(attack -> {
                    if (!attack.isOver()) {
                        attack.bossHurt(part, source, lost);
                    }
                });
    }

    public void projectileHit(String part, Projectile projectile) {
        watch.hitBy(projectile);
        List.copyOf(running)
                .forEach(attack -> {
                    if (!attack.isOver()) {
                        attack.projectileHit(part, projectile);
                    }
                });
    }

    // Whom it is aimed at

    /** Whom the next attack is for: its target, or a player whom it left alone for too long. */
    @Nullable
    LivingEntity focus() {
        return focus != null && focus.isAlive() && !focus.isRemoved() ? focus : boss.getTarget();
    }

    /** Whom an attack can be for instead: its target, then whoever is nearest. */
    private List<LivingEntity> others(FightTable table) {
        LivingEntity target = boss.getTarget();
        if (target == null || table.nobodyAlone() == 0) {
            return List.of();
        }
        List<LivingEntity> others = new ArrayList<>(prey(Fight.Pick.ALL));
        others.sort(Comparator.comparingDouble(boss::distanceToSqr));
        others.remove(target);
        if (BossBlows.mayTarget(target)) others.addFirst(target);
        others.remove(focus);
        return others;
    }

    private void lookAbout() {
        focus = boss.getTarget();
        if (!BossBlows.mayTarget(focus))
            focus = prey(Fight.Pick.ALL).stream().findFirst().orElse(focus);
        FightTable table = table();
        if (focus == null || table == null || table.nobodyAlone() == 0) {
            return;
        }
        LivingEntity alone = threats.longest(prey(Fight.Pick.ALL));
        if (alone != null && threats.waits(alone) >= table.nobodyAlone()) {
            focus = alone;
        }
    }

    Threats threats() {
        return threats;
    }

    /**
     * Those its attacks may be aimed at, its target first. If nobody is in the fight, as when an
     * operator in creative tries an attack, whoever is nearest.
     */
    public List<LivingEntity> prey(Fight.Pick pick) {
        LivingEntity target = boss.getTarget();
        List<LivingEntity> prey =
                new ArrayList<>(boss.fight().picks(boss, boss.settings().calmRange(), pick));
        prey.sort(
                Comparator.<LivingEntity>comparingInt(one -> one == target ? 0 : 1)
                        .thenComparingDouble(boss::distanceToSqr));
        if (prey.isEmpty()) {
            Player near =
                    boss.level()
                            .getNearestPlayer(
                                    boss.getX(),
                                    boss.getY(),
                                    boss.getZ(),
                                    WATCHED_FROM,
                                    player -> !player.isSpectator() && player.isAlive());
            if (near != null) {
                prey.add(near);
            }
        }
        prey.removeIf(one -> !BossBlows.mayTarget(one));
        return prey;
    }

    // For operators and tests

    public List<String> names() {
        FightRules rules = rules();
        return rules == null ? List.of() : rules.names();
    }

    /**
     * Starts one now, whatever its phase, range, rest and the pause say. Only what it needs of the
     * boss has to be free.
     *
     * @return what is in the way, or null if it began
     */
    @Nullable
    public String cast(String name) {
        return order(name, false);
    }

    /** The same, but whatever holds what it needs of the boss ends for it, once it has begun. */
    @Nullable
    public String castOver(String name) {
        return order(name, true);
    }

    @Nullable
    private String order(String name, boolean over) {
        FightTable table = table();
        AttackEntry entry = table == null ? null : table.attack(name);
        if (entry == null) {
            return "it has no attack " + name;
        }
        if (!free()) {
            return "it can't attack now";
        }
        for (Attack<?> attack : running) {
            if (attack.entry().name().equals(name)
                    && !((entry.kind().isOverlapping() || entry.kind().isFollowingItself())
                            && attack.isFree())) {
                return Block.RUNNING.text("");
            }
        }
        situation.refresh();
        if (entry.isGuest() && situation.open(entry.during()) < 0) {
            return Block.CLOSED.text(entry.during());
        }
        if (!over && !disjoint(entry.kind().reserves(), situation.reserved(entry))) {
            return Block.RESERVED.text("");
        }
        List<Attack<?>> before = List.copyOf(running);
        AttackMemory.Past past = memory.past(name);
        int refused = past.refused;
        ordering = true;
        try {
            if (begin(table, entry, null) != null) {
                before.stream()
                        .filter(other ->
                                over
                                        && !other.isOver()
                                        && !disjoint(other.reserved(), entry.kind().reserves()))
                        .forEach(other -> end(other, Ending.STOPPED));
                return null;
            }
        } finally {
            ordering = false;
        }
        // An operator's try doesn't keep the boss from trying by itself.
        past.refused = refused;
        return "it found no way to begin";
    }

    /** What is possible now, a line for each attack. */
    public List<String> describe() {
        FightTable table = table();
        if (table == null) {
            return List.of("no file for " + fight);
        }
        situation.refresh();
        List<String> lines = new ArrayList<>();
        lines.add(
                "phase "
                        + situation.phase()
                        + ", pause "
                        + memory.pause / 20.0
                        + " s, going on: "
                        + (running.isEmpty() ? "nothing" : String.join(", ", running())));
        lines.addAll(Choice.explain(table, memory, situation));
        for (Landmark one : table.landmarks()) {
            AttackMemory.Mark mark = memory.mark(one.name());
            String state =
                    !mark.passed
                            ? "not reached"
                            : !mark.came
                                    ? "due"
                                    : one.repeats(health())
                                            ? "came, again in " + (mark.wait + 19) / 20 + " s"
                                            : "came";
            lines.add(
                    "landmark "
                            + one.name()
                            + " at "
                            + Choice.number(one.at() * 100)
                            + " %, "
                            + one.what()
                            + ": "
                            + state);
        }
        if (boss.terrain().mobile(boss)) {
            lines.add(boss.terrain().describe(boss));
        }
        return lines;
    }

    /** Why the last one was chosen, and what kept the others back then. */
    public List<String> why() {
        return why;
    }

    /** Every setting of an attack that a file gives, with the file it is from. */
    public List<String> settings(String name) {
        FightRules rules = rules();
        return rules == null ? List.of() : rules.describe(name);
    }

    // Saving

    /** What goes on isn't saved, but for the kinds that begin again. */
    public CompoundTag save() {
        CompoundTag tag = memory.save();
        ListTag again = resumed.copy();
        int pause = memory.pause;
        for (Attack<?> attack : running) {
            AttackEntry entry = attack.entry();
            if (entry.kind().isResumed()) {
                CompoundTag own = new CompoundTag();
                attack.save(own);
                own.putString("attack", entry.name());
                again.add(own);
            } else {
                // As if it had just ended.
                if (!attack.isFree()) {
                    FightTable table = table();
                    int usual = entry.first() || table == null ? 0 : table.pause();
                    pause = Math.max(pause, entry.pause() >= 0 ? entry.pause() : usual);
                }
                if (!entry.restsFromStart()) {
                    tag.getCompound("attacks")
                            .getCompound(entry.restsWith())
                            .putInt("cooldown", entry.cooldown());
                }
            }
        }
        tag.putInt("pause", pause);
        tag.putBoolean("interrupted", interrupted || !running.isEmpty());
        tag.put("again", again);
        return tag;
    }

    public void load(CompoundTag tag) {
        memory.load(tag);
        loaded = true;
        interrupted = tag.getBoolean("interrupted");
        resumed = tag.getList("again", Tag.TAG_COMPOUND).copy();
    }

    private void resume(FightTable table) {
        ListTag again = resumed;
        resumed = new ListTag();
        for (Tag each : again) {
            CompoundTag own = (CompoundTag) each;
            AttackEntry entry = table.attack(own.getString("attack"));
            if (entry != null && !canResume(entry.kind())) {
                resumed.add(own);
            } else if (entry != null) {
                begin(table, entry, own);
            }
        }
    }

    /** Not before the boss has arrived, nor in a state that would break it off. */
    private boolean canResume(AttackKind<?> kind) {
        return boss.isAlive()
                && !boss.isArriving()
                && (!boss.isWeak() || kind.survives(Ending.WEAK))
                && (!boss.isGone() || kind.survives(Ending.VANISHED));
    }

    /** A measure with its settings. */
    private record Measured(Measure<?> measure, Object settings) {}

    /** How things stand, worked out once for each choice. */
    private final class Situation implements Choice.Situation {
        private final List<AttackEntry> entries = new ArrayList<>();
        private final Set<String> held = new HashSet<>();
        private final Map<Measured, Double> measured = new HashMap<>();
        @Nullable private Surroundings around;
        private int players = -1;

        @Nullable private Vec3 origin;
        @Nullable private LivingEntity opponent;

        void refresh() {
            lookAbout();
            collect();
        }

        private void collect() {
            measured.clear();
            around = null;
            entries.clear();
            held.clear();
            players = -1;
            for (Attack<?> attack : running) {
                entries.add(attack.entry());
                held.addAll(attack.reserved());
            }
        }

        @Override
        public int phase() {
            return boss.phase() + 1;
        }

        @Override
        public int lastPhase() {
            return boss.phaseHealth().size() + 1;
        }

        @Override
        public int players() {
            if (players < 0) {
                players =
                        boss.fight()
                                .picks(boss, boss.settings().calmRange(), Fight.Pick.ALL)
                                .size();
            }
            return players;
        }

        @Override
        public double distance() {
            if (origin != null) {
                return origin.distanceTo(opponent.position());
            }
            return focus == null ? Double.NaN : boss.distanceTo(focus);
        }

        @Override
        public double measure(Consideration what) {
            // Several attacks may ask the same, and the explanation asks again.
            return measured.computeIfAbsent(
                    new Measured(what.measure(), what.settings()),
                    any -> {
                        if (around == null) {
                            around =
                                    new Surroundings(
                                            boss,
                                            watch,
                                            focus,
                                            memory.recent.isEmpty() ? "" : memory.recent.getLast());
                        }
                        return what.measure().of(around, what.settings());
                    });
        }

        @Override
        public boolean wants(AttackEntry attack) {
            if (!attack.kind().wants(boss, attack.settings())) {
                return false;
            }
            LivingEntity target = origin == null ? focus : opponent;
            if (target == null
                    || !boss.terrain().mobile(boss)
                    || boss.isNoAi()
                    || !attack.kind().needsTarget()) {
                return true;
            }
            Vec3 from = origin == null ? boss.position() : origin;
            if (origin == null && boss.isInWater() && target.getY() > from.y + 0.5) {
                return false;
            }
            if (!clear(attack.settings(), from, target)) {
                return false;
            }
            if (!BeastBehavior.reaches(boss, attack.settings(), from, target)) {
                return false;
            }
            return !(attack.settings() instanceof MoveSettings move)
                    || MoveAttack.reaches(boss, move.strokes().getFirst(), from, target, stands);
        }

        @Override
        public List<AttackEntry> running() {
            return entries;
        }

        @Override
        public Set<String> reserved() {
            return held;
        }

        @Override
        public Set<String> reserved(AttackEntry by) {
            if (!by.isGuest() && !by.kind().isFollowingItself()) {
                return held;
            }
            Set<String> others = new HashSet<>();
            for (Attack<?> attack : running) {
                String name = attack.entry().name();
                boolean gives =
                        name.equals(by.during()) && attack.openFor() >= 0
                                || by.kind().isFollowingItself()
                                        && name.equals(by.name())
                                        && attack.isFree();
                if (!gives) {
                    others.addAll(attack.reserved());
                }
            }
            return others;
        }

        @Override
        public int open(String host) {
            for (Attack<?> attack : running) {
                if (attack.entry().name().equals(host)) {
                    return attack.openFor();
                }
            }
            return -1;
        }

        @Override
        public boolean busy() {
            // Between the two of a pair nothing else is drawn either.
            return next != null || isBusy() || boss.behavior().isOccupied(boss);
        }
    }
}
