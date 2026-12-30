package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Graph;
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

    @Test
    void onlyAnOrderedRoundPaysOnce() {
        Phrase phrase = new Phrase(java.util.List.of("start", "cut", "end"));
        for (String s :
                java.util.List.of(
                        "cut", "end", "start", "cut", "cut", "end", "start", "end", "start", "",
                        "end")) {
            phrase.step(s);
            assertEquals(false, phrase.over(true));
        }
        for (boolean hit : new boolean[] {false, true}) {
            assertEquals(1, phrase.step("start"));
            assertEquals(false, phrase.over(true));
            assertEquals(2, phrase.step("cut"));
            assertEquals(false, phrase.over(hit));
            assertEquals(3, phrase.step("end"));
            assertEquals(hit, phrase.over(true));
            phrase.step("end");
            assertEquals(false, phrase.over(true));
        }
    }
}
