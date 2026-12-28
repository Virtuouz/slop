package io.github.virtuouz.slop.bosses.attack;

import static io.github.virtuouz.slop.bosses.attack.Kinds.layer;
import static io.github.virtuouz.slop.bosses.attack.Kinds.read;
import static io.github.virtuouz.slop.bosses.attack.Kinds.rules;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

/** What may follow what, and how often attacks of one sort come. */
class SortRuleTest {
    /** Two wide ones and three others, of which one never follows another. */
    private static final String FIGHT =
            """
            {"phases": {"1": {"pause_seconds": 0}},
             "choice": {"never_twice": true, "rules": {
               "alone": {"sort": "wide", "at_least": 1, "of": 3, "players": [1, 2]},
               "group": {"sort": "wide", "at_least": 2, "of": 3, "players": [3, 99]}}},
             "attacks": {
               "a": {"weight": 1, "sorts": ["wide"]},
               "b": {"weight": 1, "sorts": ["wide", "loud"]},
               "c": {"weight": 20, "others_between": 0},
               "d": {"weight": 20, "others_between": 0, "never_after": ["c"]},
               "e": {"weight": 20, "others_between": 0}}}
            """;

    private final Kinds.Now now = new Kinds.Now();
    private final AttackMemory memory = new AttackMemory();

    private static FightTable table(String json) {
        return rules(3, json).table(Difficulty.NORMAL, 1);
    }

    private String next(FightTable table, IntUnaryOperator chance) {
        Choice.Pick pick = Choice.decide(table, memory, now, chance).pick();
        if (pick == null) {
            return null;
        }
        memory.begun(table, pick.attack().name());
        return pick.attack().name();
    }

    private List<String> many(FightTable table) {
        Random random = new Random(479);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            names.add(next(table, random::nextInt));
        }
        return names;
    }

    private static int fewestWide(List<String> names) {
        int fewest = 3;
        for (int i = 2; i < names.size(); i++) {
            List<String> three = names.subList(i - 2, i + 1);
            fewest =
                    Math.min(
                            fewest,
                            (int) three.stream().filter(List.of("a", "b")::contains).count());
        }
        return fewest;
    }

    @Test
    void enoughOfASortCome() {
        FightTable table = table(FIGHT);
        assertEquals(1, fewestWide(many(table)));
        now.players = 3;
        assertEquals(2, fewestWide(many(table)));
    }

    @Test
    void neverTwiceAndNeverAfterWhatIsForbidden() {
        List<String> names = many(table(FIGHT));
        for (int i = 1; i < names.size(); i++) {
            assertFalse(names.get(i).equals(names.get(i - 1)), "Twice: " + names.get(i));
            assertFalse(
                    names.get(i).equals("d") && names.get(i - 1).equals("c"), "The forbidden pair");
        }
        assertTrue(names.containsAll(List.of("a", "b", "c", "d", "e")));
    }

    /** What only stands back comes if nothing else is left, but not what never follows. */
    @Test
    void ratherNothingThanWhatNeverFollows() {
        FightTable table = table(FIGHT);
        now.unwanted.addAll(List.of("a", "b", "c", "e"));
        memory.begun(table, "c");
        assertNull(next(table, most -> 0));
        memory.begun(table, "e");
        assertEquals("d", next(table, most -> 0));
    }

    /** A rule only chooses among what is possible. */
    @Test
    void withoutAnyOfTheSortOthersCome() {
        FightTable table = table(FIGHT);
        now.unwanted.addAll(List.of("a", "b"));
        assertEquals("c", next(table, most -> 0));
        assertEquals("e", next(table, most -> 0));
        assertEquals("c", next(table, most -> 0));
        now.unwanted.clear();
        assertEquals("a", next(table, most -> 0));
    }

    /** Each stage of a fight can have its own rhythm. */
    @Test
    void aRuleOfOnePhase() {
        String json = FIGHT.replace("[1, 2]", "[1, 2], \"from_phase\": 2, \"to_phase\": 2");
        FightRules fight = rules(3, json);
        assertEquals(0, fewestWide(many(fight.table(Difficulty.NORMAL, 1))));
        assertEquals(1, fewestWide(many(fight.table(Difficulty.NORMAL, 2))));
        assertEquals(0, fewestWide(many(fight.table(Difficulty.NORMAL, 3))));
        String wrong = json.replace("\"to_phase\": 2", "\"to_phase\": 1");
        assertFalse(read(3, layer("test", wrong)).mistakes().isEmpty());
    }

    /** One that is due waits for the sort whose time it is. */
    @Test
    void whatIsDueKeepsToTheRulesToo() {
        FightTable table = table(FIGHT.replace("\"c\": {", "\"c\": {\"at_latest_after\": 2, "));
        memory.begun(table, "e");
        memory.begun(table, "d");
        assertEquals("a", next(table, most -> 0));
        assertEquals("c", next(table, most -> 0));
    }

    @Test
    void whatCameLastIsSaved() {
        FightTable table = table(FIGHT);
        memory.begun(table, "e");
        memory.begun(table, "c");
        AttackMemory later = new AttackMemory();
        later.load(memory.save());
        assertEquals(List.of("e", "c"), later.recent);
        later.clear();
        assertEquals(List.of(), later.recent);
        for (int i = 0; i < 50; i++) {
            memory.begun(table, i % 2 == 0 ? "c" : "e");
        }
        assertEquals(AttackMemory.REMEMBERED, memory.recent.size());
    }

    @Test
    void theWholeFight() {
        FightTable table =
                table(
                        """
                        {"kneels": "after_attack", "choice": {"nobody_alone_seconds": 6},
                         "phases": {"1": {"pause_seconds": 0}}, "attacks": {"a": {"weight": 1}}}
                        """);
        assertTrue(table.kneelsAfterMove());
        assertEquals(120, table.nobodyAlone());
        assertFalse(table(FIGHT).kneelsAfterMove());
        assertEquals(0, table(FIGHT).nobodyAlone());
    }

    private static void wrong(String over, String message) {
        FightLayers.Stack stack = read(3, layer("ours", FIGHT), layer("pack", over));
        assertEquals(1, stack.mistakes().size(), over);
        String said = stack.mistakes().getFirst();
        assertTrue(said.contains(message), said);
    }

    @Test
    void mistakes() {
        String rule = "{\"choice\": {\"rules\": {\"alone\": %s}}}";
        wrong(rule.formatted("{\"sort\": \"tall\"}"), "no attack is of the sort tall");
        wrong(rule.formatted("{\"at_least\": 3}"), "at_least must be less than of");
        wrong(rule.formatted("{\"off\": 3}"), "off is not a setting");
        wrong("{\"attacks\": {\"a\": {\"never_after\": [\"x\"]}}}", "there is no attack x");
        wrong("{\"kneels\": \"never\"}", "kneels must be");
        // After e only a and b are left, and neither reaches the middle.
        wrong(
                """
                {"attacks": {"c": {"weight": 0}, "d": {"weight": 0},
                  "a": {"range": [0, 4]}, "b": {"range": [6, 99]}}}
                """,
                "nothing may follow e at 5.0 blocks");
    }

    @Test
    void howFarTheyStandRoundIt() {
        assertTrue(Double.isNaN(Measures.spread(new double[0])));
        assertEquals(0, Measures.spread(new double[] {42}), 1.0E-9);
        assertEquals(20, Measures.spread(new double[] {170, -170}), 1.0E-9);
        assertEquals(240, Measures.spread(new double[] {0, 120, -120}), 1.0E-9);
    }
}
