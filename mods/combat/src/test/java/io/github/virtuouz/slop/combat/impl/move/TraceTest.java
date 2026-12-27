package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/** Every file in src/test/resources/trace must come out exactly as it says. */
class TraceTest {
    /** Another way to sweep may find the same touch so much earlier or later, within its tick. */
    private static final double CLOSE = 0.05;

    @TestFactory
    List<DynamicTest> traces() throws IOException, URISyntaxException {
        try (Stream<Path> files =
                Files.list(Path.of(TraceTest.class.getResource("/trace").toURI()))) {
            List<DynamicTest> tests =
                    files.map(file -> file.getFileName().toString())
                            .filter(name -> name.endsWith(".json"))
                            .sorted()
                            .map(name -> DynamicTest.dynamicTest(name, () -> check(name)))
                            .toList();
            assertTrue(tests.size() >= 20, "Only " + tests.size() + " traces");
            return tests;
        }
    }

    private static void check(String name) throws IOException {
        Trace trace = Trace.read(name);
        JsonObject expected = trace.expected();
        JsonObject result = trace.play();
        String all = "Expected " + expected + "\nbut got  " + result + "\n";
        assertEquals(expected.keySet(), result.keySet(), all);
        for (String part : expected.keySet()) {
            if (!part.equals("contacts")) {
                assertEquals(expected.get(part).toString(), result.get(part).toString(), all);
            }
        }
        if (!expected.has("contacts")) {
            return;
        }
        JsonArray should = expected.getAsJsonArray("contacts");
        JsonArray contacts = result.getAsJsonArray("contacts");
        assertEquals(should.size(), contacts.size(), all);
        for (int i = 0; i < should.size(); i++) {
            JsonArray a = should.get(i).getAsJsonArray();
            JsonArray b = contacts.get(i).getAsJsonArray();
            // Tick, blow, hand and victim to the letter.
            for (int k = 0; k < 4; k++) {
                assertEquals(a.get(k).toString(), b.get(k).toString(), all);
            }
            assertEquals(a.get(4).getAsDouble(), b.get(4).getAsDouble(), CLOSE, all);
        }
    }
}
