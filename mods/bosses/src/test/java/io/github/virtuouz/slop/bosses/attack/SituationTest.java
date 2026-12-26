package io.github.virtuouz.slop.bosses.attack;

import static io.github.virtuouz.slop.bosses.attack.Kinds.rules;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

/** What the situation does to the choice, and landmarks. */
class SituationTest {
    private final Kinds.Now now = new Kinds.Now();
    private final AttackMemory memory = new AttackMemory();

    private static FightTable table(String attacks, String more) {
        String json =
                "{'phases': {'1': {'pause_seconds': 1}}, 'attacks': {" + attacks + "}" + more + "}";
        return rules(3, json.replace('\'', '"')).table(Difficulty.NORMAL, 1);
    }

    /** How often each is drawn, in percent, over all that the chance can give. */
    private Map<String, Long> chances(FightTable table) {
        Map<String, Long> chances = new TreeMap<>();
        for (int i = 0; i < 10_000; i++) {
            double share = (i + 0.5) / 10_000;
            chances.merge(
                    Choice.decide(table, memory, now, most -> (int) (share * most))
                            .pick()
                            .attack()
                            .name(),
                    1L,
                    Long::sum);
        }
        chances.replaceAll((name, times) -> Math.round(times / 100.0));
        return chances;
    }

    @Test
    void aFactorGoesEvenlyFromOneToTheOther() {
        FightTable table =
                table(
                        "'a': {'weight': 1, 'considers': {"
                                + "'near': {'from': 1, 'to': 3, 'weight': [0.5, 2.5]},"
                                + "'step': {'measure': 'down', 'from': 1, 'to': 1,"
                                + " 'weight': [1, 4]}}}",
                        "");
        Consideration near = table.attack("a").considers().getFirst();
        assertEquals(0.5, near.factor(0));
        assertEquals(1.5, near.factor(2));
        assertEquals(2.5, near.factor(9));
        assertEquals(1, near.factor(Double.NaN));
        Consideration step = table.attack("a").considers().getLast();
        assertEquals(1, step.factor(0.9));
        assertEquals(4, step.factor(1));
    }

    @Test
    void whatIsMeasuredMultipliesTheWeight() {
        FightTable table =
                table(
                        "'a': {'weight': 10, 'considers': {"
                                + "'near': {'from': 0, 'to': 2, 'weight': [0.5, 2]},"
                                + "'healing': {'from': 0, 'to': 1, 'weight': [1, 1.5]}}},"
                                + "'b': {'weight': 10}",
                        "");
        assertEquals(Map.of("a", 50L, "b", 50L), chances(table));
        now.measured.put("near", 0.0);
        now.measured.put("healing", 0.0);
        assertEquals(Map.of("a", 33L, "b", 67L), chances(table));
        now.measured.put("near", 2.0);
        now.measured.put("healing", 1.0);
        // Three times.
        assertEquals(Map.of("a", 75L, "b", 25L), chances(table));
        String line = Choice.explain(table, memory, now).getFirst();
        assertEquals("a: weight 10 x 2 (near 2) x 1.5 (healing 1) = 30", line);
    }

    @Test
    void theBestIsLikelyButNeverCertain() {
        String attacks =
                "'a': {'weight': 10, 'considers': {'near': {'from': 0, 'to': 1,"
                        + " 'weight': [0, 100]}}}, 'b': {'weight': 5}, 'c': {'weight': 5}";
        now.measured.put("near", 1.0);
        assertEquals(Map.of("a", 75L, "b", 13L, "c", 13L), chances(table(attacks, "")));
        assertEquals(
                Map.of("a", 40L, "b", 30L, "c", 30L),
                // By weight alone it would have half of them.
                chances(
                        table(
                                attacks.replace("10, '", "1, '"),
                                ", 'choice': {'best_share': 0.4}")));
        now.measured.put("near", 0.0);
        assertEquals(Map.of("b", 50L, "c", 50L), chances(table(attacks, "")));
        // One whose file wants it to be nearly certain stays so.
        now.measured.put("near", 1.0);
        assertEquals(99L, chances(table(attacks.replace("10, '", "990, '"), "")).get("a"));
    }

    @Test
    void ifTheSituationRulesAllOutTheirWeightsCount() {
        String none = ", 'considers': {'near': {'from': 0, 'to': 1, 'weight': [0, 1]}}}";
        FightTable table = table("'a': {'weight': 1" + none + ", 'b': {'weight': 3" + none, "");
        now.measured.put("near", 0.0);
        assertEquals(Map.of("a", 25L, "b", 75L), chances(table));
    }

    @Test
    void aPairNeedsBothToFit() {
        FightTable table =
                rules(
                                3,
                                """
                                {"phases": {"1": {"pause_seconds": 1, "at_once": 2}}, "attacks": {
                                  "a": {"weight": 0, "considers": {
                                    "near": {"from": 0, "to": 1, "weight": [1, 4]}}},
                                  "b": {"weight": 0, "considers": {
                                    "down": {"from": 0, "to": 1, "weight": [1, 9]}}},
                                  "c": {"weight": 6}},
                                 "pairs": {"p": {"first": "a", "then": "b", "weight": 1}}}
                                """)
                        .table(Difficulty.NORMAL, 1);
        now.measured.put("near", 1.0);
        now.measured.put("down", 1.0);
        assertEquals(Map.of("a", 50L, "c", 50L), chances(table));
    }

    @Test
    void waitingMakesItHeavierUntilItMustCome() {
        String five =
                "'a': {'weight': 1}, 'b': {'weight': 1}, 'c': {'weight': 1}, 'd': {'weight': 1}";
        FightTable table =
                table(five, ", 'choice': {'must_come_after': 6, 'grows_to': 4, 'best_share': 1}");
        memory.begun(table, "a");
        for (int i = 0; i < 2; i++) {
            memory.begun(table, "b");
            memory.begun(table, "c");
        }
        // d waited for 5, a for 4, and b for 1; c was just now.
        String[] lines = Choice.explain(table, memory, now).toArray(String[]::new);
        assertEquals("a: weight 1 x 3 (waited) = 3, due after 2 more", lines[0]);
        assertEquals("d: weight 1 x 3.5 (waited) = 3.5, due after 1 more", lines[3]);
        memory.begun(table, "b");
        // Whatever the chance says.
        assertEquals("d", Choice.decide(table, memory, now, most -> 0).pick().attack().name());
        // But one that isn't possible holds nobody up.
        now.unwanted.add("d");
        assertEquals("a", Choice.decide(table, memory, now, most -> 0).pick().attack().name());
    }

    /** Or a new phase would begin with all of its new ones, in the order of the file. */
    @Test
    void whatWasRuledOutHasNotWaited() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 1}, 'c': {'weight': 1, 'from_phase': 2},"
                                + " 'd': {'weight': 1, 'at_latest_after': 3},"
                                + " 'e': {'weight': 1, 'at_latest_after': 0}",
                        ", 'choice': {'must_come_after': 4}");
        for (int i = 0; i < 9; i++) {
            memory.begun(table, "a");
            memory.ruledOut(table, now);
        }
        assertEquals(0, memory.past("c").waited);
        assertEquals(9, memory.past("b").waited);
        // What an attack says itself goes before what holds for all.
        assertEquals(3, table.attack("d").atLatest());
        assertEquals(0, table.attack("d").mustCome());
        assertEquals(0, table.attack("e").mustCome());
    }

    // Landmarks

    private static final String MARKS =
            ", 'landmarks': {'low': {'at': 0.3, 'attack': 'b'},"
                    + " 'high': {'at': 0.8, 'attack': 'a'},"
                    + " 'often': {'at': 0.6, 'attack': 'c', 'every_seconds': 2, 'until': 0.2}}";

    private static FightTable marks() {
        return table("'a': {'weight': 1}, 'b': {'weight': 1}, 'c': {'weight': 0}", MARKS);
    }

    /** What comes now, which is then over. */
    private String next(FightTable table, double health) {
        memory.reached(table, health);
        List<Landmark> all = Landmark.due(table, memory, health);
        if (all.isEmpty()) {
            return null;
        }
        Landmark due = all.getFirst();
        memory.mark(due.name()).came = true;
        memory.mark(due.name()).wait = due.every();
        return due.name();
    }

    @Test
    void aGreatHitSkipsNoLandmark() {
        FightTable table = marks();
        assertNull(next(table, 0.81));
        assertEquals("high", next(table, 0.1));
        assertEquals("often", next(table, 0.1));
        assertEquals("low", next(table, 0.1));
        assertNull(next(table, 0.1));
        // Healed and hurt again, it doesn't come twice.
        assertNull(next(table, 1));
        assertNull(next(table, 0.1));
    }

    @Test
    void someComeAgainAfterATimeUntilTheirEnd() {
        FightTable table = marks();
        next(table, 0.5);
        assertEquals("often", next(table, 0.5));
        for (int i = 0; i < 39; i++) {
            memory.fought();
        }
        assertNull(next(table, 0.5));
        memory.fought();
        assertNull(next(table, 0.7), "Healed");
        assertEquals("often", next(table, 0.5));
        for (int i = 0; i < 40; i++) {
            memory.fought();
        }
        // One that is new goes before one that comes again.
        assertEquals("low", next(table, 0.25));
        assertEquals("often", next(table, 0.25));
        for (int i = 0; i < 40; i++) {
            memory.fought();
        }
        assertNull(next(table, 0.2));
    }

    @Test
    void landmarksAreSaved() {
        FightTable table = marks();
        memory.reached(table, 0.5);
        next(table, 0.5);
        CompoundTag saved = memory.save();
        AttackMemory loaded = new AttackMemory();
        loaded.load(saved);
        assertTrue(loaded.mark("high").came);
        // Reached before the restart, and healed since: it still comes.
        assertEquals("often", Landmark.due(table, loaded, 0.9).getFirst().name());
        loaded.clear();
        assertEquals(List.of(), Landmark.due(table, loaded, 0.9));
    }

    // Whole fights

    private static final String BOSS =
            """
            {"choice": {"must_come_after": 16, "grows_to": 3},
             "phases": {"1": {"pause_seconds": 1}},
             "attacks": {
              "claw": {"weight": 10, "considers": {
                "near": {"from": 0, "to": 3, "weight": [0.3, 3]}}},
              "fire": {"weight": 10, "considers": {
                "together": {"from": 1, "to": 4, "weight": [0.4, 3]}}},
              "hand": {"weight": 10, "considers": {
                "distance": {"from": 8, "to": 20, "weight": [0.3, 3]}}},
              "roar": {"weight": 10, "considers": {
                "healing": {"from": 0, "to": 1, "weight": [0.5, 5]}}},
              "a": {"weight": 10}, "b": {"weight": 10}, "c": {"weight": 5},
              "d": {"weight": 1}}}
            """;

    /** Which one the file is made to like in it, and what is measured there. */
    private static final Map<String, Map<String, Double>> SITUATIONS =
            Map.of(
                    "claw", Map.of("near", 4.0, "together", 2.0, "distance", 3.0, "healing", 0.0),
                    "fire", Map.of("near", 0.0, "together", 4.0, "distance", 10.0, "healing", 0.0),
                    "hand", Map.of("near", 0.0, "together", 1.0, "distance", 25.0, "healing", 0.0),
                    "roar", Map.of("near", 1.0, "together", 1.0, "distance", 9.0, "healing", 1.0));

    /** Three hundred fights of forty attacks, about five minutes each. Always the same ones. */
    @Test
    void movesFitTheSituationAndEveryOneComes() {
        FightTable table = rules(3, BOSS).table(Difficulty.NORMAL, 1);
        Random random = new Random(396);
        List<String> kinds = List.of("claw", "fire", "hand", "roar");
        Map<String, Integer> fitting = new HashMap<>();
        Map<String, Integer> elsewhere = new HashMap<>();
        Map<String, Integer> times = new HashMap<>();
        Set<List<String>> starts = new HashSet<>();
        int all = 0;
        int longest = 0;
        for (int fight = 0; fight < 300; fight++) {
            AttackMemory remembered = new AttackMemory();
            Kinds.Now here = new Kinds.Now();
            List<String> came = new ArrayList<>();
            String situation = "claw";
            for (int i = 0; i < 40; i++) {
                if (random.nextInt(4) == 0) {
                    situation = kinds.get(random.nextInt(4));
                }
                here.measured.clear();
                here.measured.putAll(SITUATIONS.get(situation));
                String next =
                        Choice.decide(table, remembered, here, random::nextInt)
                                .pick()
                                .attack()
                                .name();
                assertTrue(came.isEmpty() || !came.getLast().equals(next), "Twice in a row");
                longest = Math.max(longest, remembered.past(next).waited);
                remembered.begun(table, next);
                came.add(next);
                all++;
                times.merge(situation, 1, Integer::sum);
                (next.equals(situation) ? fitting : elsewhere).merge(next, 1, Integer::sum);
            }
            assertEquals(8, new HashSet<>(came).size(), "All of them: " + came);
            starts.add(came.subList(0, 8));
        }
        for (String kind : kinds) {
            double there = (double) fitting.get(kind) / times.get(kind);
            double usual = (double) elsewhere.get(kind) / (all - times.get(kind));
            assertTrue(there > 2.5 * usual, kind + ": " + there + " against " + usual);
            assertTrue(there < 0.6, kind + " isn't certain: " + there);
        }
        // Several may be due at once, and then one has to wait for the other.
        assertTrue(longest <= 18, "The longest wait: " + longest);
        assertTrue(starts.size() > 290, "No two begin alike: " + starts.size());
    }
}
