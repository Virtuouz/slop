package io.github.virtuouz.slop.bosses.attack;

import static io.github.virtuouz.slop.bosses.attack.Kinds.rules;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.attack.Choice.Decision;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

/** Each rule of the choice. What the chance gives is said by the test. */
class ChoiceTest {
    private static final IntUnaryOperator NEVER_ASKED =
            most -> {
                throw new AssertionError("There is nothing to draw");
            };

    private final Kinds.Now now = new Kinds.Now();
    private final AttackMemory memory = new AttackMemory();

    private static FightTable table(String attacks, String more) {
        return rules(
                        3,
                        "{\"phases\": {\"1\": {\"pause_seconds\": 1, \"at_once\": 2}},"
                                + " \"attacks\": {"
                                + attacks
                                + "}"
                                + more
                                + "}")
                .table(Difficulty.NORMAL, 1);
    }

    private String chosen(FightTable table, IntUnaryOperator chance) {
        Decision decision = Choice.decide(table, memory, now, chance);
        return decision.pick() == null ? null : decision.pick().attack().name();
    }

    @Test
    void itDrawsByWeight() {
        FightTable table = table("'a': {'weight': 2}, 'b': {'weight': 3}".replace('\'', '"'), "");
        int[] asked = new int[1];
        List<String> drawn = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int number = i;
            drawn.add(
                    chosen(
                            table,
                            most -> {
                                asked[0] = most;
                                return number;
                            }));
        }
        assertEquals(5, asked[0]);
        assertEquals(List.of("a", "a", "b", "b", "b"), drawn);
    }

    @Test
    void notTwiceInARowUnlessNothingElseIsLeft() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 1, 'range': [0, 20]}"
                                .replace('\'', '"'),
                        "");
        memory.begun(table, "a");
        assertEquals("b", chosen(table, NEVER_ASKED));
        now.distance = 30;
        assertEquals("a", chosen(table, NEVER_ASKED));
    }

    @Test
    void asManyOthersInBetweenAsTheFileSays() {
        FightTable table =
                table(
                        "'a': {'weight': 1, 'others_between': 2}, 'b': {'weight': 1}, 'c': {'weight': 1}"
                                .replace('\'', '"'),
                        "");
        memory.begun(table, "a");
        memory.begun(table, "b");
        assertEquals("c", chosen(table, NEVER_ASKED));
        memory.begun(table, "c");
        assertEquals("a", chosen(table, most -> 0));
    }

    @Test
    void whatIsDueComesAndNothingBeginsBeforeIt() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 1}, 'hand': {'weight': 0, 'alone': true, 'at_latest_after': 3}"
                                .replace('\'', '"'),
                        "");
        memory.begun(table, "a");
        memory.begun(table, "b");
        assertEquals("a", chosen(table, NEVER_ASKED));
        memory.begun(table, "a");
        assertEquals("hand", chosen(table, NEVER_ASKED));
        // Something of the last one is left, beside which it can't be.
        now.running = List.of(table.attack("a"));
        Decision waits = Choice.decide(table, memory, now, NEVER_ASKED);
        assertNull(waits.pick());
        assertEquals("hand", waits.awaited().name());
        // What isn't a matter of waiting holds up nobody.
        now.running = List.of();
        now.unwanted.add("hand");
        assertEquals("b", chosen(table, NEVER_ASKED));
    }

    @Test
    void thePauseHoldsAllButThoseThatGoFirst() {
        FightTable table = table("'a': {'weight': 1}, 'b': {'first': true}".replace('\'', '"'), "");
        memory.pause = 5;
        now.unwanted.add("b");
        assertNull(chosen(table, NEVER_ASKED));
        now.unwanted.clear();
        assertEquals("b", chosen(table, NEVER_ASKED));
        now.reserved = Set.of(AttackKind.BODY);
        now.running = List.of(table.attack("a"));
        now.busy = true;
        assertEquals("b", Choice.decide(table, memory, now, NEVER_ASKED).awaited().name());
        // The start of a fight holds them all.
        now.running = List.of();
        now.reserved = Set.of();
        now.busy = false;
        memory.opening = 1;
        assertNull(chosen(table, NEVER_ASKED));
    }

    @Test
    void phasePlayersRangeAndRest() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 9, 'from_phase': 'last', 'players': [2, 3], 'range': [5, 20], 'first_after_seconds': 1}"
                                .replace('\'', '"'),
                        "");
        assertEquals("a", chosen(table, NEVER_ASKED));
        now.phase = 3;
        now.players = 2;
        memory.phaseTicks = 20;
        assertEquals("b", chosen(table, most -> most - 1));
        memory.phaseTicks = 19;
        assertEquals("a", chosen(table, NEVER_ASKED));
        memory.phaseTicks = 20;
        now.players = 4;
        assertEquals("a", chosen(table, NEVER_ASKED));
        now.players = 2;
        now.distance = 4;
        assertEquals("a", chosen(table, NEVER_ASKED));
        now.distance = 10;
        memory.past("b").cooldown = 1;
        assertEquals("a", chosen(table, NEVER_ASKED));
        memory.tick();
        assertEquals("b", chosen(table, most -> most - 1));
    }

    @Test
    void whatExcludesEachOtherDoesSoAlsoAsLeftovers() {
        FightTable table =
                table(
                        "'a': {'weight': 1, 'never_with': ['b']}, 'b': {'weight': 1}, 'c': {'weight': 1}"
                                .replace('\'', '"'),
                        "");
        now.running = List.of(table.attack("a"));
        assertEquals("c", chosen(table, NEVER_ASKED));
        now.running = List.of(table.attack("b"));
        assertEquals("c", chosen(table, NEVER_ASKED));
        now.running = List.of(table.attack("b"), table.attack("c"));
        assertNull(chosen(table, NEVER_ASKED));
    }

    @Test
    void aPairIsDrawnAsOneAndLeavesRoomForWhatIsDue() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 1}, 'hand': {'weight': 0, 'at_latest_after': 3}"
                                .replace('\'', '"'),
                        ", \"pairs\": {\"p\": {\"first\": \"a\", \"then\": \"b\", \"weight\": 5}}");
        Decision pair = Choice.decide(table, memory, now, most -> most - 1);
        assertEquals("p", pair.pick().pair().name());
        assertEquals("a", pair.pick().attack().name());
        memory.past("hand").others = 2;
        assertNull(Choice.decide(table, memory, now, most -> most - 1).pick().pair());
        // Two at once, and one of them is there already.
        memory.past("hand").others = 0;
        FightTable three =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 1}, 'c': {'weight': 1}"
                                .replace('\'', '"'),
                        ", \"pairs\": {\"p\": {\"first\": \"a\", \"then\": \"b\", \"weight\": 5}}");
        now.running = List.of(three.attack("c"));
        assertNull(Choice.decide(three, memory, now, most -> most - 1).pick().pair());
    }

    /**
     * Any file that is read at all: whatever the players do, as long as they are in range, an
     * attack comes again before long. A thousand made up files, always the same ones.
     */
    @Test
    void noFileEverStops() {
        Random random = new Random(319);
        int read = 0;
        for (int file = 0; file < 1000; file++) {
            String json = made(random);
            FightRules rules = Kinds.read(3, Kinds.layer("test", json)).rules();
            if (rules == null) {
                continue;
            }
            read++;
            fight(rules, random, json);
        }
        assertTrue(read > 200, "Enough of them are files: " + read);
    }

    private static String made(Random random) {
        StringBuilder attacks = new StringBuilder();
        String[] names = {"a", "b", "c", "d", "free"};
        for (String name : names) {
            attacks.append(attacks.isEmpty() ? "" : ",")
                    .append("\"%s\": {\"others_between\": %d".formatted(name, random.nextInt(6)));
            if (random.nextInt(5) == 0) {
                attacks.append(", \"first\": true, \"cooldown_seconds\": 9");
            } else {
                attacks.append(", \"weight\": " + random.nextInt(3));
                attacks.append(", \"at_latest_after\": " + random.nextInt(4));
            }
            attacks.append(", \"alone\": " + (random.nextInt(4) == 0));
            attacks.append(", \"never_with\": [\"" + names[random.nextInt(5)] + "\"]");
            if (random.nextInt(3) == 0) {
                attacks.append(", \"players\": [2, 9]");
            }
            if (random.nextInt(3) == 0) {
                attacks.append(", \"from_phase\": " + (1 + random.nextInt(3)));
            }
            attacks.append("}");
        }
        return """
        {"phases": {"1": {"pause_seconds": 1, "at_once": %d}}, "attacks": {%s},
         "pairs": {"p": {"first": "%s", "then": "%s", "weight": 3}}}
        """
                .formatted(
                        1 + random.nextInt(3),
                        attacks,
                        names[random.nextInt(5)],
                        names[random.nextInt(5)]);
    }

    /** Each holds the boss for 10 ticks, and something of it stays for 60. */
    private void fight(FightRules rules, Random random, String json) {
        for (int phase = 1; phase <= 3; phase++) {
            AttackMemory remembered = new AttackMemory();
            Kinds.Now here = new Kinds.Now();
            here.phase = phase;
            here.players = 1 + random.nextInt(3);
            FightTable table = rules.table(Difficulty.NORMAL, phase);
            List<AttackEntry> going = new ArrayList<>();
            List<Integer> since = new ArrayList<>();
            int quiet = 0;
            for (int tick = 0; tick < 3000; tick++) {
                remembered.tick();
                for (int i = going.size() - 1; i >= 0; i--) {
                    since.set(i, since.get(i) + 1);
                    if (since.get(i) >= 60) {
                        remembered.past(going.get(i).name()).cooldown = going.get(i).cooldown();
                        going.remove(i);
                        since.remove(i);
                    }
                }
                here.running = List.copyOf(going);
                here.busy = since.stream().anyMatch(age -> age < 10);
                here.reserved = here.busy ? Set.of(AttackKind.BODY, "left_hand") : Set.of();
                Decision decision = Choice.decide(table, remembered, here, random::nextInt);
                quiet++;
                if (decision.pick() != null) {
                    AttackEntry pick = decision.pick().attack();
                    assertNotNull(table.attack(pick.name()));
                    going.add(pick);
                    since.add(0);
                    remembered.begun(table, pick.name());
                    quiet = 0;
                }
                assertTrue(quiet < 400, "Nothing comes any more in phase " + phase + ": " + json);
            }
        }
    }

    @Test
    void twoCanShareACooldown() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 9, 'cooldown_with': 'a'}"
                                .replace('\'', '"'),
                        "");
        memory.past("a").cooldown = 1;
        assertEquals(null, chosen(table, NEVER_ASKED));
        memory.rest();
        assertEquals("b", chosen(table, most -> most - 1));
    }

    @Test
    void whatIsSwitchedOffNeverComes() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'weight': 9, 'off': true}, 'c': {'first': true, 'off': true}"
                                .replace('\'', '"'),
                        "");
        assertEquals("a", chosen(table, NEVER_ASKED));
    }

    @Test
    void aGuestComesOnlyWhileItsHostIsOpen() {
        FightTable table =
                table(
                        "'a': {'weight': 1}, 'b': {'first': true, 'during': 'a', 'first_after_seconds': 1}"
                                .replace('\'', '"'),
                        "");
        memory.phaseTicks = 1000;
        assertEquals("a", chosen(table, NEVER_ASKED));
        now.running = List.of(table.attack("a"));
        now.busy = true;
        assertNull(chosen(table, NEVER_ASKED));
        now.open.put("a", 19);
        assertNull(chosen(table, NEVER_ASKED));
        now.open.put("a", 20);
        assertEquals("b", chosen(table, NEVER_ASKED));
    }

    /** One with a lead is drawn early, but it has no better chance for that. */
    @Test
    void theDrawIsMadeAsEarlyAsTheLongestLead() {
        FightTable table =
                table("'a': {'weight': 1}, 'lead': {'weight': 1}".replace('\'', '"'), "");
        memory.pause = Kinds.LEAD + 1;
        assertNull(chosen(table, NEVER_ASKED));
        memory.pause = Kinds.LEAD;
        assertEquals("lead", chosen(table, most -> 1));
        Choice.Pick drawn = Choice.decide(table, memory, now, most -> 0).pick();
        assertEquals("a", drawn.attack().name());
        // It waits for the rest of the pause, and nothing else is drawn meanwhile.
        memory.pause = 1;
        assertEquals(drawn, Choice.decide(table, memory, now, NEVER_ASKED, drawn).pick());
        now.unwanted.add("a");
        assertEquals(
                "lead",
                Choice.decide(table, memory, now, NEVER_ASKED, drawn).pick().attack().name());
    }
}
