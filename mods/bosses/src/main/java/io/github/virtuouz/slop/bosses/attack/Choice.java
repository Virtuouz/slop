package io.github.virtuouz.slop.bosses.attack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import org.jetbrains.annotations.Nullable;

/**
 * Which attack comes next. It knows nothing of the game, changes nothing, and gets its chance
 * handed in, so that the same questions have the same answers.
 *
 * <p>First come those with {@code first}, in the order of the file, whether or not there is a
 * pause. After the pause, or as long before its end as one of them leads in, it is the turn of one
 * that is due, and otherwise one is drawn by weight among all that are possible.
 *
 * <p>The weight of an attack can depend on the situation, and grow while the attack waits. The best
 * one is then the likeliest, but never certain.
 */
final class Choice {
    private Choice() {}

    /** How things stand. */
    interface Situation {
        /** From 1. */
        int phase();

        int lastPhase();

        int players();

        /** To the target; NaN if there is none. */
        double distance();

        /** What is measured for this, or NaN if there is nothing to measure. */
        double measure(Consideration what);

        /** What the kind itself says to it. */
        boolean wants(AttackEntry attack);

        /** All that go on, also those of which only something is left. */
        List<AttackEntry> running();

        /** What those reserve now. */
        Set<String> reserved();

        /** The same, without what is no obstacle to this one. */
        default Set<String> reserved(AttackEntry by) {
            return reserved();
        }

        /** How long an attack has been open for others that come during it, or -1. */
        default int open(String host) {
            return -1;
        }

        /** One of them hasn't let go of the boss yet, so that the pause hasn't begun. */
        boolean busy();
    }

    /** What was chosen. With a pair, {@code attack} is its first. */
    record Pick(AttackEntry attack, @Nullable PairEntry pair, String why) {}

    /**
     * @param awaited nothing was chosen, because one waits for others to end, and nothing else may
     *     begin before it
     */
    record Decision(@Nullable Pick pick, @Nullable AttackEntry awaited) {
        static final Decision NOTHING = new Decision(null, null);
    }

    /**
     * @param factor what the situation makes of its weight
     * @param weighed the situation has a say
     */
    private record Option(int weight, double factor, boolean weighed, Pick pick) {
        double score() {
            return weight * factor;
        }
    }

    /** What a number is drawn from when weights aren't whole numbers. */
    private static final int FINE = 1_000_000;

    /**
     * @param chance from a number to one of 0 to that number, without it. Not asked if there is
     *     only one possibility
     */
    static Decision decide(
            FightTable table, AttackMemory memory, Situation now, IntUnaryOperator chance) {
        return decide(table, memory, now, chance, null);
    }

    /**
     * @param drawn what was chosen before the pause was over, and waits for its time. It may be
     *     chosen again, but nothing else is drawn as long as it is possible
     */
    static Decision decide(
            FightTable table,
            AttackMemory memory,
            Situation now,
            IntUnaryOperator chance,
            @Nullable Pick drawn) {
        if (memory.opening > 0) {
            return Decision.NOTHING;
        }
        for (AttackEntry attack : table.attacks()) {
            if (attack.first()) {
                Block block = hard(attack, table, memory, now);
                if (block == null && standsBack(attack, memory)) {
                    block = Block.BETWEEN;
                }
                if (block == null) {
                    return new Decision(new Pick(attack, null, "before all others"), null);
                }
                if (block.passesWithOthers() && block != Block.RUNNING) {
                    return new Decision(null, attack);
                }
            }
        }
        if (now.busy() || memory.pause > longestLead(table, memory, now)) {
            return Decision.NOTHING;
        }
        if (drawn != null && possible(drawn, table, memory, now)) {
            return new Decision(drawn, null);
        }
        Set<AttackEntry> timely = timely(table, memory, now);
        for (AttackEntry attack : due(table, memory)) {
            if (timely != null && !timely.contains(attack)) {
                continue;
            }
            Block block = hard(attack, table, memory, now);
            if (block == null) {
                int others = memory.past(attack.name()).others;
                return new Decision(new Pick(attack, null, "due after " + others), null);
            }
            if (block.passesWithOthers() && block != Block.RUNNING) {
                return new Decision(null, attack);
            }
        }
        return draw(table, memory, now, chance, timely);
    }

    /**
     * Those whose sort it is time for, or null if anything may come. A rule that leaves nothing
     * is passed over, the later ones in the file first.
     */
    @Nullable
    private static Set<AttackEntry> timely(
            FightTable table, AttackMemory memory, Situation now) {
        Set<AttackEntry> left = null;
        for (SortRule rule : table.rules()) {
            if (!rule.forPlayers(Math.max(1, now.players()))
                    || !rule.presses(table, memory.recent)) {
                continue;
            }
            Set<AttackEntry> kept = new HashSet<>();
            for (AttackEntry attack : left == null ? table.attacks() : left) {
                if (attack.sorts().contains(rule.sort())
                        && (left != null || drawable(attack, table, memory, now))) {
                    kept.add(attack);
                }
            }
            left = kept.isEmpty() ? left : kept;
        }
        return left;
    }

    private static boolean drawable(
            AttackEntry attack, FightTable table, AttackMemory memory, Situation now) {
        return attack.weight() > 0
                && hard(attack, table, memory, now) == null
                && !standsBack(attack, memory)
                && factor(attack, memory, now) > 0;
    }

    /** How much before the end of the pause it can be the turn of one that is possible. */
    private static int longestLead(FightTable table, AttackMemory memory, Situation now) {
        int longest = 0;
        for (AttackEntry attack : table.attacks()) {
            if (attack.kind().lead() > longest
                    && attack.weight() > 0
                    && hard(attack, table, memory, now) == null) {
                longest = attack.kind().lead();
            }
        }
        return longest;
    }

    private static boolean possible(
            Pick pick, FightTable table, AttackMemory memory, Situation now) {
        return pick.pair() == null
                ? hard(pick.attack(), table, memory, now) == null
                : block(pick.pair(), table, memory, now) == null;
    }

    private static Decision draw(
            FightTable table,
            AttackMemory memory,
            Situation now,
            IntUnaryOperator chance,
            @Nullable Set<AttackEntry> timely) {
        List<Option> options = new ArrayList<>();
        // Those that only stand back, the one that was longest ago first.
        AttackEntry longest = null;
        PairEntry spare = null;
        for (AttackEntry attack : table.attacks()) {
            if (attack.weight() == 0
                    || timely != null && !timely.contains(attack)
                    || hard(attack, table, memory, now) != null) {
                continue;
            }
            if (!standsBack(attack, memory)) {
                options.add(
                        new Option(
                                attack.weight(),
                                factor(attack, memory, now),
                                attack.isWeighed(),
                                new Pick(attack, null, "")));
            } else if (longest == null
                    || memory.past(attack.name()).others > memory.past(longest.name()).others) {
                longest = attack;
            }
        }
        for (PairEntry pair : table.pairs()) {
            Block block = pair.weight() == 0 ? Block.NO_WEIGHT : block(pair, table, memory, now);
            if (timely != null && !timely.contains(table.attack(pair.first()))) {
                block = Block.SORT;
            }
            if (block == null) {
                AttackEntry first = table.attack(pair.first());
                options.add(
                        new Option(
                                pair.weight(),
                                factor(pair, table, memory, now),
                                first.isWeighed() || table.attack(pair.then()).isWeighed(),
                                new Pick(first, pair, "")));
            } else if (block == Block.BETWEEN || block == Block.ROOM) {
                spare = spare == null ? pair : spare;
            }
        }
        if (options.isEmpty()) {
            if (longest != null) {
                return new Decision(new Pick(longest, null, "nothing else is left"), null);
            }
            return spare == null
                    ? Decision.NOTHING
                    : new Decision(
                            new Pick(table.attack(spare.first()), spare, "nothing else is left"),
                            null);
        }
        if (options.stream().anyMatch(Option::weighed)) {
            return drawWeighed(options, table.bestShare(), chance);
        }
        int all = options.stream().mapToInt(Option::weight).sum();
        int drawn = options.size() == 1 ? 0 : chance.applyAsInt(all);
        for (Option option : options) {
            drawn -= option.weight();
            if (drawn < 0) {
                Pick pick = option.pick();
                String why = option.weight() + " of " + all;
                return new Decision(new Pick(pick.attack(), pick.pair(), why), null);
            }
        }
        throw new IllegalStateException("The chance gave more than it was asked for");
    }

    private static Decision drawWeighed(
            List<Option> options, double bestShare, IntUnaryOperator chance) {
        int[] shares = shares(options, bestShare);
        int all = Arrays.stream(shares).sum();
        long possible = Arrays.stream(shares).filter(share -> share > 0).count();
        int drawn = possible == 1 ? 0 : chance.applyAsInt(all);
        for (int i = 0; i < shares.length; i++) {
            drawn -= shares[i];
            if (drawn < 0) {
                Pick pick = options.get(i).pick();
                String why = "a chance of " + Math.round(100.0 * shares[i] / all) + " %";
                return new Decision(new Pick(pick.attack(), pick.pair(), why), null);
            }
        }
        throw new IllegalStateException("The chance gave more than it was asked for");
    }

    /**
     * How likely each is, out of about {@link #FINE}. Only one that the situation rules out has no
     * chance at all, and if it rules out every one, their usual weights count.
     */
    private static int[] shares(List<Option> options, double bestShare) {
        double usual = options.stream().mapToDouble(Option::weight).sum();
        double[] scores = options.stream().mapToDouble(Option::score).toArray();
        double all = Arrays.stream(scores).sum();
        if (all <= 0) {
            scores = options.stream().mapToDouble(Option::weight).toArray();
            all = usual;
        }
        int best = 0;
        for (int i = 1; i < scores.length; i++) {
            best = scores[i] > scores[best] ? i : best;
        }
        // One that is this likely by its weight alone is meant to be.
        double most = Math.max(bestShare, options.get(best).weight() / usual);
        double others = all - scores[best];
        if (others > 0 && most < 1 && scores[best] > most * all) {
            scores[best] = others * most / (1 - most);
            all = others + scores[best];
        }
        int[] shares = new int[scores.length];
        for (int i = 0; i < shares.length; i++) {
            shares[i] = scores[i] > 0 ? Math.max(1, (int) Math.round(scores[i] / all * FINE)) : 0;
        }
        return shares;
    }

    /** What the situation and the wait make of its weight. */
    private static double factor(AttackEntry attack, AttackMemory memory, Situation now) {
        double factor = growth(attack, memory);
        for (Consideration one : attack.considers()) {
            factor *= one.factor(now.measure(one));
        }
        return factor;
    }

    /** Both have to fit, so it is the mean of the two, by multiplication. */
    private static double factor(
            PairEntry pair, FightTable table, AttackMemory memory, Situation now) {
        return Math.sqrt(
                factor(table.attack(pair.first()), memory, now)
                        * factor(table.attack(pair.then()), memory, now));
    }

    private static double growth(AttackEntry attack, AttackMemory memory) {
        if (attack.growsTo() == 1) {
            return 1;
        }
        AttackMemory.Past past = memory.past(attack.name());
        double waited =
                attack.mustCome() > 0
                        ? (double) past.waited / attack.mustCome()
                        : (double) past.others / attack.atLatest();
        return 1 + (attack.growsTo() - 1) * Math.min(1, waited);
    }

    /** How many others may still come before it is due, or null if it never is. */
    @Nullable
    private static Integer left(AttackEntry attack, AttackMemory memory) {
        AttackMemory.Past past = memory.past(attack.name());
        if (attack.mustCome() > 0) {
            return attack.mustCome() - past.waited;
        }
        return attack.atLatest() > 0 ? attack.atLatest() - past.others : null;
    }

    /** Those that have waited long enough, the longest first. */
    private static List<AttackEntry> due(FightTable table, AttackMemory memory) {
        List<AttackEntry> due = new ArrayList<>();
        for (AttackEntry attack : table.attacks()) {
            Integer left = left(attack, memory);
            if (left != null && left <= 0) {
                due.add(attack);
            }
        }
        if (due.size() < 2) {
            return due;
        }
        due.sort(
                Collections.reverseOrder((one, other) ->
                        Integer.compare(
                                memory.past(one.name()).others, memory.past(other.name()).others)));
        return due;
    }

    private static boolean standsBack(AttackEntry attack, AttackMemory memory) {
        AttackMemory.Past past = memory.past(attack.name());
        return past.used && past.others < attack.between();
    }

    /** What makes an attack impossible now, or null. */
    @Nullable
    static Block hard(AttackEntry attack, FightTable table, AttackMemory memory, Situation now) {
        Block own = own(attack, memory, now);
        return own != null ? own : beside(attack, table, now);
    }

    /** What of that is because of others that go on. */
    @Nullable
    static Block beside(AttackEntry attack, FightTable table, Situation now) {
        List<AttackEntry> running = now.running();
        for (AttackEntry other : running) {
            // Of one that overlaps, what it reserves says whether it is free.
            if (other.name().equals(attack.name())
                    && !attack.kind().isOverlapping()
                    && !attack.kind().isFollowingItself()) {
                return Block.RUNNING;
            }
        }
        if (running.size() >= table.atOnce()) {
            return Block.AT_ONCE;
        }
        for (AttackEntry other : running) {
            if (attack.excludes(other)) {
                return Block.EXCLUDED;
            }
        }
        return Collections.disjoint(attack.kind().reserves(), now.reserved(attack))
                ? null
                : Block.RESERVED;
    }

    /** What lies in itself, whatever else goes on. */
    @Nullable
    private static Block own(AttackEntry attack, AttackMemory memory, Situation now) {
        AttackMemory.Past past = memory.past(attack.name());
        if (attack.off()) {
            return Block.OFF;
        }
        int open = attack.isGuest() ? now.open(attack.during()) : memory.phaseTicks;
        if (open < 0) {
            return Block.CLOSED;
        }
        if (!attack.inPhase(now.phase(), now.lastPhase())) {
            return Block.PHASE;
        }
        if (!attack.forPlayers(now.players()) && (now.players() > 0 || attack.fewest() > 1)) {
            return Block.PLAYERS;
        }
        // What only takes time comes first, because its message says how long.
        if (open < attack.firstAfter()) {
            return Block.FIRST_AFTER;
        }
        if (memory.past(attack.restsWith()).cooldown > 0) {
            return Block.COOLDOWN;
        }
        if (past.refused > 0) {
            return Block.REFUSED;
        }
        if (!memory.recent.isEmpty() && attack.neverAfter().contains(memory.recent.getLast())) {
            return Block.AFTER;
        }
        if (Double.isNaN(now.distance())) {
            if (attack.kind().needsTarget()) {
                return Block.NOBODY;
            }
        } else if (now.distance() < attack.nearest() || now.distance() > attack.farthest()) {
            return Block.RANGE;
        }
        return now.wants(attack) ? null : Block.UNWANTED;
    }

    /** What keeps a pair from being drawn, or null. */
    @Nullable
    static Block block(PairEntry pair, FightTable table, AttackMemory memory, Situation now) {
        if (!pair.inPhase(now.phase(), now.lastPhase())) {
            return Block.PHASE;
        }
        AttackEntry first = table.attack(pair.first());
        AttackEntry then = table.attack(pair.then());
        Block block = hard(first, table, memory, now);
        if (block == null) {
            block = hard(then, table, memory, now);
        }
        if (block != null) {
            return block;
        }
        if (now.running().size() + 2 > table.atOnce()) {
            return Block.AT_ONCE;
        }
        if (standsBack(first, memory) || standsBack(then, memory)) {
            return Block.BETWEEN;
        }
        for (AttackEntry other : table.attacks()) {
            Integer left = left(other, memory);
            if (left != null
                    && left < 2
                    && other != first
                    && other != then
                    && other.inPhase(now.phase(), now.lastPhase())) {
                return Block.ROOM;
            }
        }
        return null;
    }

    /** A line about each attack and pair, for operators. */
    static List<String> explain(FightTable table, AttackMemory memory, Situation now) {
        List<String> lines = new ArrayList<>();
        Set<AttackEntry> timely = timely(table, memory, now);
        for (AttackEntry attack : table.attacks()) {
            Block block = hard(attack, table, memory, now);
            if (block == null && standsBack(attack, memory)) {
                block = Block.BETWEEN;
            }
            AttackMemory.Past past = memory.past(attack.name());
            StringBuilder line = new StringBuilder(attack.name()).append(": ");
            if (block == null && attack.weight() == 0 && !attack.first()) {
                block = Block.NO_WEIGHT;
            }
            if (block == null && timely != null && !timely.contains(attack) && !attack.first()) {
                block = Block.SORT;
            }
            line.append(
                    block == null
                            ? attack.first()
                                    ? "before all others"
                                    : "weight " + attack.weight() + weighed(attack, memory, now)
                            : block.text(
                                    switch (block) {
                                        case CLOSED -> attack.during();
                                        case AFTER -> memory.recent.getLast();
                                        case FIRST_AFTER ->
                                                seconds(
                                                        attack.firstAfter()
                                                                - (attack.isGuest()
                                                                        ? now.open(attack.during())
                                                                        : memory.phaseTicks));
                                        case COOLDOWN ->
                                                seconds(memory.past(attack.restsWith()).cooldown);
                                        case REFUSED -> seconds(past.refused);
                                        default -> past.others;
                                    }));
            Integer left = left(attack, memory);
            if (left != null) {
                line.append(left > 0 ? ", due after " + left + " more" : ", due");
            }
            lines.add(line.toString());
        }
        for (PairEntry pair : table.pairs()) {
            Block block = pair.weight() == 0 ? Block.NO_WEIGHT : block(pair, table, memory, now);
            lines.add(
                    pair.first()
                            + " + "
                            + pair.then()
                            + ": "
                            + (block == null
                                    ? "weight " + pair.weight() + weighed(pair, table, memory, now)
                                    : pairText(block)));
        }
        return lines;
    }

    /** Such as " x 2.5 (near 3) x 1.2 (waited) = 30". */
    private static String weighed(AttackEntry attack, AttackMemory memory, Situation now) {
        if (!attack.isWeighed()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        for (Consideration one : attack.considers()) {
            double value = now.measure(one);
            text.append(" x ")
                    .append(number(one.factor(value)))
                    .append(" (")
                    .append(one.name())
                    .append(' ')
                    .append(Double.isNaN(value) ? "nothing" : number(value))
                    .append(')');
        }
        if (attack.growsTo() != 1) {
            text.append(" x ").append(number(growth(attack, memory))).append(" (waited)");
        }
        return text + " = " + number(attack.weight() * factor(attack, memory, now));
    }

    private static String weighed(
            PairEntry pair, FightTable table, AttackMemory memory, Situation now) {
        double factor = factor(pair, table, memory, now);
        return factor == 1 ? "" : " x " + number(factor) + " = " + number(pair.weight() * factor);
    }

    static String number(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }

    private static String pairText(Block block) {
        return switch (block) {
            case BETWEEN -> "one of them was used just now";
            case COOLDOWN, REFUSED, FIRST_AFTER -> "one of them rests";
            default -> block.text("");
        };
    }

    private static String seconds(int ticks) {
        return Integer.toString((ticks + 19) / 20);
    }
}
