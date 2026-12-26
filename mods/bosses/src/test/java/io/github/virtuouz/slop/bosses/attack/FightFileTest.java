package io.github.virtuouz.slop.bosses.attack;

import static io.github.virtuouz.slop.bosses.attack.Kinds.layer;
import static io.github.virtuouz.slop.bosses.attack.Kinds.read;
import static io.github.virtuouz.slop.bosses.attack.Kinds.rules;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

/** Reading a boss's file: what lies over what, and what is said about mistakes. */
class FightFileTest {
    private static final String BASE =
            """
            {"phases": {"1": {"pause_seconds": 2}, "3": {"pause_seconds": 1, "at_once": 2,
              "attacks": {"a": {"settings": {"inner": {"rings": 5}}}}}},
             "attacks": {"a": {"weight": 10, "settings": {"damage": 20}}, "b": {"weight": 5}}}
            """;

    private static Kinds.Numbers numbers(FightRules rules, Difficulty difficulty, int phase) {
        return (Kinds.Numbers) rules.table(difficulty, phase).attack("a").settings();
    }

    @Test
    void phasesChangeWhatComesAfterThem() {
        FightRules rules = rules(4, BASE);
        assertEquals(40, rules.table(Difficulty.NORMAL, 2).pause());
        assertEquals(1, rules.table(Difficulty.NORMAL, 2).atOnce());
        assertEquals(3, numbers(rules, Difficulty.NORMAL, 2).inner().rings());
        // It goes on in the fourth, of which the file says nothing.
        for (int phase = 3; phase <= 9; phase++) {
            assertEquals(20, rules.table(Difficulty.NORMAL, phase).pause());
            assertEquals(2, rules.table(Difficulty.NORMAL, phase).atOnce());
            assertEquals(5, numbers(rules, Difficulty.NORMAL, phase).inner().rings());
            assertEquals(20, numbers(rules, Difficulty.NORMAL, phase).damage());
        }
    }

    @Test
    void aLayerChangesOnlyWhatItNames() {
        FightLayers.Stack stack =
                read(
                        3,
                        layer("ours", BASE),
                        layer("pack", "{\"attacks\": {\"a\": {\"settings\": {\"damage\": 30}}}}"),
                        layer("owner", "{\"attacks\": {\"a\": {\"weight\": 1}}}"));
        assertEquals(List.of(), stack.mistakes());
        AttackEntry a = stack.rules().table(Difficulty.NORMAL, 1).attack("a");
        assertEquals(30, ((Kinds.Numbers) a.settings()).damage());
        assertEquals(1, a.weight());
        assertEquals(5, stack.rules().table(Difficulty.NORMAL, 1).attack("b").weight());
        assertEquals(
                List.of(
                        "attacks.a.settings.damage = 30 (pack)",
                        "attacks.a.weight = 1 (owner)",
                        "phases.3.attacks.a.settings.inner.rings = 5 (ours)"),
                stack.rules().describe("a"));
    }

    @Test
    void aLayerCanStartFromNothing() {
        FightLayers.Stack stack =
                read(
                        3,
                        layer("ours", BASE),
                        layer(
                                "pack",
                                """
                                {"replace": true, "phases": {"1": {"pause_seconds": 9}},
                                 "attacks": {"c": {"weight": 1}}}
                                """));
        assertEquals(List.of("c"), stack.rules().names());
        assertEquals(180, stack.rules().table(Difficulty.NORMAL, 3).pause());
    }

    @Test
    void onlyTheWrongLayerIsLeftOut() {
        FightLayers.Stack stack =
                read(
                        3,
                        layer("ours", BASE),
                        layer(
                                "pack",
                                "{\"attacks\": {\"a\": {\"weight\": 7}, \"b\": {\"wieght\": 1}}}"),
                        layer("owner", "{\"attacks\": {\"b\": {\"weight\": 2}}}"));
        assertEquals(List.of("pack: attacks.b.wieght is not a setting"), stack.mistakes());
        assertEquals(10, stack.rules().table(Difficulty.NORMAL, 1).attack("a").weight());
        assertEquals(2, stack.rules().table(Difficulty.NORMAL, 1).attack("b").weight());
    }

    @Test
    void difficultyChangesTheSameThings() {
        FightRules rules =
                rules(
                        3,
                        """
                        {"phases": {"1": {"pause_seconds": 2}},
                         "attacks": {"a": {"weight": 1}, "b": {"weight": 1}},
                         "difficulty": {"hard": {"phases": {"1": {"pause_seconds": 1}},
                           "attacks": {"a": {"settings": {"damage": 50}}}}}}
                        """);
        assertEquals(20, rules.table(Difficulty.HARD, 1).pause());
        assertEquals(50, numbers(rules, Difficulty.HARD, 1).damage());
        assertEquals(40, rules.table(Difficulty.NORMAL, 1).pause());
        assertEquals(10, numbers(rules, Difficulty.PEACEFUL, 1).damage());
    }

    /** The message has to name the place, or nobody finds it. */
    @Test
    void mistakesSayWhereTheyAre() {
        wrong("{\"attacks\": {\"zz\": {\"weight\": 1}}}", "attacks.zz: there is no kind of attack");
        wrong("{\"attacks\": {\"c\": {}}}", "attacks.c.weight is missing");
        wrong(
                "{\"attacks\": {\"a\": {\"settings\": {\"damage\": 1000}}}}",
                "attacks.a.settings.damage: ");
        wrong(
                "{\"attacks\": {\"a\": {\"settings\": {\"inner\": {\"rongs\": 1}}}}}",
                "attacks.a.settings.inner.rongs is not a setting");
        wrong("{\"attacks\": {\"a\": {\"settings\": {\"damage\": 66}}}}", "66 is cursed");
        wrong("{\"attacks\": {\"a\": {\"range\": [9, 1]}}}", "attacks.a.range must be");
        wrong("{\"attacks\": {\"a\": {\"aim\": \"me\"}}}", "attacks.a.aim must be");
        wrong("{\"attacks\": {\"a\": {\"from_phase\": 0}}}", "attacks.a.from_phase must be");
        wrong("{\"attacks\": {\"a\": {\"never_with\": [\"q\"]}}}", "there is no attack q");
        wrong(
                "{\"phases\": {\"2\": {\"attacks\": {\"q\": {\"weight\": 1}}}}}",
                "phases.2.attacks.q: there is no q to change");
        wrong("{\"phases\": {\"0\": {}}}", "phases.0 is not a phase");
        wrong("{\"new_thing\": 1}", "the file.new_thing is not a setting");
        wrong(
                "{\"pairs\": {\"p\": {\"first\": \"a\", \"then\": \"q\", \"weight\": 1}}}",
                "pairs.p.then: there is no attack q");
        wrong(
                """
                {"attacks": {"a": {"alone": true}},
                 "pairs": {"p": {"first": "a", "then": "b", "weight": 1}}}
                """,
                "pairs.p: a and b exclude each other");
        wrong(
                "{\"difficulty\": {\"hard\": {\"attacks\": {\"a\": {\"wait\": 1}}}}}",
                "difficulty.hard: attacks.a.wait is not a setting");
        wrong("[]", "must be an object");
    }

    private static void wrong(String over, String message) {
        FightLayers.Stack stack = read(3, layer("ours", BASE), layer("pack", over));
        assertEquals(1, stack.mistakes().size(), over);
        String said = stack.mistakes().getFirst();
        assertTrue(said.startsWith("pack: ") && said.contains(message), said);
        assertEquals(10, stack.rules().table(Difficulty.NORMAL, 1).attack("a").weight());
    }

    @Test
    void thereIsAlwaysSomethingToDo() {
        String none = "no attack is ever possible";
        wrong(
                "{\"attacks\": {\"a\": {\"weight\": 0}, \"b\": {\"weight\": 0}}}",
                "in phase 1 with 1 player " + none);
        wrong(
                "{\"attacks\": {\"a\": {\"to_phase\": 2}, \"b\": {\"to_phase\": 2}}}",
                "in phase 3 with 1 player " + none);
        wrong(
                "{\"attacks\": {\"a\": {\"players\": [2, 9]}, \"b\": {\"players\": [1, 4]},"
                        + " \"c\": {\"weight\": 1, \"players\": [1, 7]}}}",
                "in phase 1 with 10 players " + none);
        // One that goes first when its code says so is nothing to count on.
        wrong(
                """
                {"attacks": {"a": {"weight": 0, "first": true}, "b": {"weight": 0, "first": true}}}
                """,
                none);
        // A pair is enough, but not where only one may go on at once.
        String pair = "{\"pairs\": {\"p\": {\"first\": \"a\", \"then\": \"b\", \"weight\": 1}},";
        wrong(
                pair + " \"attacks\": {\"a\": {\"weight\": 0}, \"b\": {\"weight\": 0}}}",
                "in phase 1 with 1 player " + none);
    }

    @Test
    void aBossHasNumbersOfItsOwn() {
        FightLayers.Layer base = layer("ours", BASE);
        FightLayers.Layer owner =
                layer(
                        "owner",
                        "{\"boss\": {\"damage\": 7},"
                                + " \"difficulty\": {\"hard\": {\"boss\": {\"damage\": 9}}}}");
        FightLayers.Layer wrong = layer("wrong", "{\"boss\": {\"damge\": 1}}");
        FightLayers.Stack stack = read(3, Kinds.Numbers.CODEC, base, owner, wrong);
        assertEquals(List.of("wrong: boss.damge is not a setting"), stack.mistakes());
        FightRules rules = stack.rules();
        assertEquals(7, ((Kinds.Numbers) rules.table(Difficulty.NORMAL, 1).boss()).damage());
        assertEquals(9, ((Kinds.Numbers) rules.table(Difficulty.HARD, 3).boss()).damage());
        assertEquals(
                List.of("boss.damage = 7 (owner)", "difficulty.hard.boss.damage = 9 (owner)"),
                rules.describe(FightRules.BOSS));

        // One without numbers doesn't silently ignore them.
        FightLayers.Stack none = read(3, base, owner);
        assertEquals(1, none.mistakes().size());
        assertTrue(none.mistakes().getFirst().contains("boss"), none.mistakes().getFirst());
    }

    /** The files that the wiki shows to makers. */
    @Test
    void theExamplesAreRight() throws IOException {
        FightLayers.Stack stack = read(2, example("example"), example("example_change"));
        assertEquals(List.of(), stack.mistakes());
        FightTable second = stack.rules().table(Difficulty.NORMAL, 2);
        assertEquals(80, second.pause());
        assertEquals(2, second.attack("fire").weight());
        assertEquals(8, ((Kinds.Numbers) second.attack("fire").settings()).damage());
        assertEquals(24, ((Kinds.Numbers) second.attack("claw").settings()).damage());
        assertEquals(60, stack.rules().table(Difficulty.NORMAL, 1).pause());
    }

    @Test
    void theExampleWithSituationsIsRight() throws IOException {
        FightLayers.Stack stack = read(2, example("example_situation"));
        assertEquals(List.of(), stack.mistakes());
        // The file says when its phases begin, whatever the config has.
        FightTable last = stack.rules().table(Difficulty.NORMAL, 3);
        assertEquals(List.of(0.6, 0.25), last.phaseStarts());
        assertEquals(40, last.pause());
        assertEquals(8, last.attack("fire").mustCome());
        assertEquals(3, last.attack("fire").growsTo());
        assertEquals(
                "distance", last.attack("roar").considers().getFirst().measure().id().getPath());
        assertEquals(900, last.landmarks().getFirst().every());
        assertEquals("slop_bosses:scene", last.landmarks().getLast().what());
    }

    /** One that says nothing of the situation has nothing of it. */
    @Test
    void olderFilesHaveNothingNew() {
        FightTable table = rules(3, BASE).table(Difficulty.NORMAL, 1);
        assertEquals(List.of(), table.landmarks());
        assertEquals(List.of(), table.phaseStarts());
        assertEquals(false, table.watches());
        for (AttackEntry attack : table.attacks()) {
            assertEquals(0, attack.mustCome());
            assertEquals(false, attack.isWeighed());
        }
    }

    @Test
    void mistakesInTheNewSettings() {
        String considers = "{\"attacks\": {\"a\": {\"considers\": {\"near\": %s}}}}";
        String right = "\"from\": 0, \"to\": 3, \"weight\": [1, 2]";
        String at = "attacks.a.considers.near";
        wrong(considers.formatted("{\"from\": 0, \"to\": 3}"), at + ".weight is missing");
        wrong(
                considers.formatted("{\"from\": 4, \"to\": 3, \"weight\": [1, 2]}"),
                at + ": from is more than to");
        wrong(
                considers.formatted("{\"from\": 0, \"to\": 3, \"weight\": [1, -2]}"),
                at + ".weight must be [at from, at to]");
        wrong(
                considers.formatted("{\"measure\": \"luck\", " + right + "}"),
                at + ": there is no measure slop_bosses:luck");
        wrong(
                considers.formatted("{\"radios\": 3, " + right + "}"),
                at + ".radios is not a setting");
        wrong(considers.formatted("{\"radius\": -3, " + right + "}"), at + ".radius: ");
        wrong("{\"attacks\": {\"a\": {\"grows_to\": 2}}}", "attacks.a.grows_to needs");
        wrong(
                "{\"choice\": {\"must_come_after\": 2}}",
                "choice.must_come_after must be more than 2");
        String marks = "{\"landmarks\": {\"x\": {\"at\": 0.5, %s}}}";
        wrong(marks.formatted("\"attack\": \"q\""), "landmarks.x.attack: there is no attack q");
        wrong(
                marks.formatted("\"attack\": \"a\", \"calls\": \"scene\""),
                "landmarks.x must have either attack or calls");
        wrong(marks.formatted("\"calls\": \"tea\""), "landmarks.x.calls: there is no");
        wrong(marks.formatted("\"calls\": \"scene\""), "landmarks.x.settings: ");
        wrong(marks.formatted("\"attack\": \"a\", \"until\": 0.2"), "landmarks.x.until needs");
        wrong(
                "{\"phases\": {\"3\": {\"starts_at\": 0.2}}}",
                "phases.2.starts_at is missing: either all");
        wrong(
                "{\"phases\": {\"2\": {\"starts_at\": 0.2}, \"3\": {\"starts_at\": 0.5}}}",
                "phases.3.starts_at must be less");
        wrong(
                "{\"difficulty\": {\"hard\": {\"landmarks\": {\"x\": {\"at\": 0.5}}}}}",
                "difficulty.hard.landmarks.x: there is no x to change");
    }

    private static FightLayers.Layer example(String name) throws IOException {
        String path = "/boss_fight/" + name + ".json";
        try (InputStream in = FightFileTest.class.getResourceAsStream(path)) {
            return layer(name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void cooldownsSayWhereTheyStartAndWhoSharesThem() {
        String file =
                """
                {"steady_pauses": true, "phases": {"1": {"pause_seconds": 2}},
                 "attacks": {"a": {"weight": 1},
                  "b": {"weight": 1, "cooldown_from": "start", "cooldown_with": "a",
                   "retry_seconds": 0}}}
                """;
        FightTable table = rules(3, file).table(Difficulty.NORMAL, 1);
        assertEquals(true, table.steady());
        AttackEntry a = table.attack("a");
        assertEquals(false, a.restsFromStart());
        assertEquals("a", a.restsWith());
        assertEquals(100, a.retry());
        AttackEntry b = table.attack("b");
        assertEquals(true, b.restsFromStart());
        assertEquals("a", b.restsWith());
        assertEquals(1, b.retry());
        wrong(
                "{\"attacks\": {\"a\": {\"cooldown_from\": \"middle\"}}}",
                "attacks.a.cooldown_from must be start or end: middle");
        wrong(
                "{\"attacks\": {\"a\": {\"cooldown_with\": \"z\"}}}",
                "attacks.a.cooldown_with: there is no attack z");
    }

    @Test
    void whatComesDuringAnotherHasToFitIt() {
        String file =
                """
                {"first_pause_from": "ready", "phases": {"1": {"pause_seconds": 2, "at_once": 2}},
                 "attacks": {"a": {"weight": 1},
                  "b": {"first": true, "during": "a", "off": true}}}
                """;
        FightTable table = rules(3, file).table(Difficulty.NORMAL, 1);
        assertEquals(true, table.fromReady());
        assertEquals("a", table.attack("b").during());
        assertEquals(true, table.attack("b").off());
        String fits =
                "attacks.b: one with during needs first, and can't be during another such attack or"
                        + " one it excludes";
        String two = "\"phases\": {\"1\": {\"at_once\": 2}}, ";
        wrong("{" + two + "\"attacks\": {\"b\": {\"during\": \"a\"}}}", fits);
        wrong(
                "{"
                        + two
                        + "\"attacks\": {\"b\": {\"weight\": 0, \"first\": true,"
                        + " \"during\": \"a\", \"alone\": true}}}",
                fits);
        wrong(
                "{\"attacks\": {\"b\": {\"weight\": 0, \"first\": true, \"during\": \"a\"}}}",
                "attacks.b.during needs at_once of 2 or more");
        wrong(
                "{\"attacks\": {\"b\": {\"during\": \"z\"}}}",
                "attacks.b.during: there is no attack z");
        wrong("{\"first_pause_from\": \"now\"}", "first_pause_from must be target or ready: now");
        wrong(
                "{\"first_pause_from\": \"ready\", \"steady_pauses\": true}",
                "first_pause_from has no use with steady_pauses");
    }
}
