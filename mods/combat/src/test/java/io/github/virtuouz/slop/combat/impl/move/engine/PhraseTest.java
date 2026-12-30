package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.util.List;
import org.junit.jupiter.api.Test;

class PhraseTest {
    private static final String NODE = "{\"ticks\":10,\"clip\":\"a:b\"";
    private static final Graph THREE =
            Graph.CODEC
                    .parse(
                            JsonOps.INSTANCE,
                            JsonParser.parseString(
                                    "{\"ways\":[{\"from\":\"sprint\",\"to\":\"dash\"},{\"from\":\"roll\",\"to\":\"rise\"},{\"to\":\"one\"}],"
                                            + "\"nodes\":{"
                                            + ("\"one\":" + NODE + link("two") + "},")
                                            + ("\"two\":" + NODE + link("three") + "},")
                                            + ("\"three\":" + NODE + link("one") + "},")
                                            + ("\"dash\":" + NODE + link("two") + "},")
                                            + ("\"rise\":" + NODE + link("three") + "}")
                                            + "}}"))
                    .getOrThrow();

    private static int rewards(List<String> path, String... sequence) {
        Phrase phrase = new Phrase(path);
        int total = 0;
        for (String step : sequence) {
            if (step.equals("pass")) continue;
            if (step.equals("guard")) {
                phrase.reset();
                continue;
            }
            phrase.visit(step.replace("-", ""));
            if (!step.startsWith("-")) phrase.hit(true);
            if (phrase.complete(true)) total++;
        }
        return total;
    }

    @Test
    void onlyOrderedSuccessfulMilestonesPay() {
        var path = List.of("a", "b", "c");
        assertEquals(1, rewards(path, "a", "pass", "b", "c", "c"));
        assertEquals(0, rewards(path, "a", "c"));
        assertEquals(0, rewards(path, "a", "b", "b", "c"));
        assertEquals(0, rewards(path, "b", "c"));
        assertEquals(0, rewards(path, "a", "-b", "c"));
        assertEquals(0, rewards(path, "a", "b", "guard", "c"));
        assertEquals(1, rewards(List.of("a", "b", "c", "d", "e"), "a", "b", "c", "d", "e"));
        var phrase = new Phrase(List.of("finish"));
        phrase.visit("finish");
        phrase.hit(false);
        assertEquals(false, phrase.complete(true));
        phrase.visit("finish");
        phrase.hit(true);
        assertEquals(false, phrase.complete(false));
        phrase.visit("finish");
        phrase.visit("finish");
        phrase.hit(true);
        assertEquals(false, phrase.complete(true));
    }

    private static String link(String to) {
        return ",\"links\":[{\"on\":\"light\",\"to\":\"" + to + "\"}]";
    }

    /** Which clicks made the combo full, counted from 1. A click that missed has a "-". */
    private static String full(String... clicks) {
        Phrase phrase = new Phrase(THREE);
        StringBuilder full = new StringBuilder();
        for (int i = 0; i < clicks.length; i++) {
            boolean hurt = !clicks[i].startsWith("-");
            phrase.begins(hurt ? clicks[i] : clicks[i].substring(1));
            if (phrase.over(hurt)) {
                full.append(i + 1).append(' ');
            }
        }
        return full.toString().trim();
    }

    @Test
    void fullOnceEveryClickOfThePhraseHurt() {
        assertEquals("3 6", full("one", "two", "three", "one", "two", "three"));
    }

    @Test
    void aMissSpoilsOnlyItsOwnRound() {
        assertEquals("6", full("one", "-two", "three", "one", "two", "three"));
        assertEquals("", full("one", "two", "-three"));
    }

    @Test
    void aWayInCountsAsTheClickItStandsFor() {
        assertEquals("3", full("dash", "two", "three"));
        assertEquals("", full("rise", "three"));
        assertEquals("5", full("rise", "three", "one", "two", "three"));
    }

    private static boolean finishStep(Phrase phrase, String name, boolean hit) {
        phrase.visit(name.isEmpty() ? null : name);
        if (hit) phrase.hit(!name.isEmpty());
        return phrase.complete(true);
    }

    @Test
    void onlyAnOrderedRoundPaysOnce() {
        Phrase phrase = new Phrase(List.of("start", "cut", "end"));
        for (String s :
                List.of(
                        "cut", "end", "start", "cut", "cut", "end", "start", "end", "start", "",
                        "end")) {
            assertEquals(false, finishStep(phrase, s, true));
        }
        for (boolean hit : new boolean[] {false, true}) {
            assertEquals(1, phrase.step("start"));
            assertEquals(false, finishStep(phrase, "start", true));
            assertEquals(2, phrase.step("cut"));
            assertEquals(false, finishStep(phrase, "cut", hit));
            assertEquals(3, phrase.step("end"));
            assertEquals(hit, finishStep(phrase, "end", true));
            assertEquals(3, phrase.step("end"));
            assertEquals(false, finishStep(phrase, "end", true));
        }
    }
}
