package io.github.virtuouz.slop.bosses.attack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import org.jetbrains.annotations.Nullable;

/**
 * Which attack comes next. It knows nothing of the game, changes nothing, and gets its chance
 * handed in, so that the same questions have the same answers.
 *
 * <p>First come those with {@code first}, in the order of the file, whether or not there is a
 * pause. After the pause it is the turn of one that is due, and otherwise one is drawn by weight
 * among all that are possible.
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

        /** What the kind itself says to it. */
        boolean wants(AttackEntry attack);

        /** All that go on, also those of which only something is left. */
        List<AttackEntry> running();

        /** What those reserve now. */
        Set<String> reserved();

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

    private record Option(int weight, Pick pick) {}

    /**
     * @param chance from a number to one of 0 to that number, without it. Not asked if there is
     *     only one possibility
     */
    static Decision decide(
            FightTable table, AttackMemory memory, Situation now, IntUnaryOperator chance) {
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
        if (memory.pause > 0 || now.busy()) {
            return Decision.NOTHING;
        }
        for (AttackEntry attack : due(table, memory)) {
            Block block = hard(attack, table, memory, now);
            if (block == null) {
                int others = memory.past(attack.name()).others;
                return new Decision(new Pick(attack, null, "due after " + others), null);
            }
            if (block.passesWithOthers() && block != Block.RUNNING) {
                return new Decision(null, attack);
            }
        }
        return draw(table, memory, now, chance);
    }

    private static Decision draw(
            FightTable table, AttackMemory memory, Situation now, IntUnaryOperator chance) {
        List<Option> options = new ArrayList<>();
        // Those that only stand back, the one that was longest ago first.
        AttackEntry longest = null;
        PairEntry spare = null;
        for (AttackEntry attack : table.attacks()) {
            if (attack.weight() == 0 || hard(attack, table, memory, now) != null) {
                continue;
            }
            if (!standsBack(attack, memory)) {
                options.add(new Option(attack.weight(), new Pick(attack, null, "")));
            } else if (longest == null
                    || memory.past(attack.name()).others > memory.past(longest.name()).others) {
                longest = attack;
            }
        }
        for (PairEntry pair : table.pairs()) {
            Block block = pair.weight() == 0 ? Block.NO_WEIGHT : block(pair, table, memory, now);
            if (block == null) {
                AttackEntry first = table.attack(pair.first());
                options.add(new Option(pair.weight(), new Pick(first, pair, "")));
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

    /** Those that have waited long enough, the longest first. */
    private static List<AttackEntry> due(FightTable table, AttackMemory memory) {
        List<AttackEntry> due = new ArrayList<>();
        for (AttackEntry attack : table.attacks()) {
            if (attack.atLatest() > 0 && memory.past(attack.name()).others >= attack.atLatest()) {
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
        if (own != null) {
            return own;
        }
        List<AttackEntry> running = now.running();
        for (AttackEntry other : running) {
            // Of one that overlaps, what it reserves says whether it is free.
            if (other.name().equals(attack.name()) && !attack.kind().isOverlapping()) {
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
        return Collections.disjoint(attack.kind().reserves(), now.reserved())
                ? null
                : Block.RESERVED;
    }

    /** What lies in itself, whatever else goes on. */
    @Nullable
    private static Block own(AttackEntry attack, AttackMemory memory, Situation now) {
        AttackMemory.Past past = memory.past(attack.name());
        if (!attack.inPhase(now.phase(), now.lastPhase())) {
            return Block.PHASE;
        }
        if (!attack.forPlayers(now.players()) && (now.players() > 0 || attack.fewest() > 1)) {
            return Block.PLAYERS;
        }
        // What only takes time comes first, because its message says how long.
        if (memory.phaseTicks < attack.firstAfter()) {
            return Block.FIRST_AFTER;
        }
        if (memory.past(attack.restsWith()).cooldown > 0) {
            return Block.COOLDOWN;
        }
        if (past.refused > 0) {
            return Block.REFUSED;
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
            if (other.atLatest() > 0
                    && other != first
                    && other != then
                    && other.inPhase(now.phase(), now.lastPhase())
                    && memory.past(other.name()).others + 2 > other.atLatest()) {
                return Block.ROOM;
            }
        }
        return null;
    }

    /** A line about each attack and pair, for operators. */
    static List<String> explain(FightTable table, AttackMemory memory, Situation now) {
        List<String> lines = new ArrayList<>();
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
            line.append(
                    block == null
                            ? attack.first() ? "before all others" : "weight " + attack.weight()
                            : block.text(
                                    switch (block) {
                                        case FIRST_AFTER ->
                                                seconds(attack.firstAfter() - memory.phaseTicks);
                                        case COOLDOWN ->
                                                seconds(memory.past(attack.restsWith()).cooldown);
                                        case REFUSED -> seconds(past.refused);
                                        default -> past.others;
                                    }));
            if (attack.atLatest() > 0) {
                int left = attack.atLatest() - past.others;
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
                            + (block == null ? "weight " + pair.weight() : pairText(block)));
        }
        return lines;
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
