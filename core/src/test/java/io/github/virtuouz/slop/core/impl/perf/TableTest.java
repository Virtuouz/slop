package io.github.virtuouz.slop.core.impl.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TableTest {
    @TempDir Path dir;

    @Test
    void percentilesAreOfTheSortedTimes() {
        long[] sorted = new long[100];
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = (i + 1) * 1_000_000L;
        }
        assertEquals(50, Table.at(sorted, 0.5));
        assertEquals(95, Table.at(sorted, 0.95));
        assertEquals(99, Table.at(sorted, 0.99));
        assertEquals(100, Table.at(sorted, 1));
        assertEquals(0, Table.at(new long[0], 0.5));
    }

    @Test
    void aLaterTableShowsTheChangeFromAnEarlierOne() throws IOException {
        Table first = new Table();
        first.add("fight", "server tick", "median_ms", 20);
        Path one = dir.resolve("one.tsv");
        first.write(one, List.of("a note"), null);

        Table second = new Table();
        second.add("fight", "server tick", "median_ms", 25);
        second.add("fight", "server tick", "p95_ms", 40);
        Path two = dir.resolve("two.tsv");
        second.write(two, List.of(), Table.read(one));

        List<String> lines = Files.readAllLines(two);
        assertTrue(lines.contains("fight\tserver tick\tmedian_ms\t25.000\t20.000\t5.000"));
        assertTrue(lines.contains("fight\tserver tick\tp95_ms\t40.000\t\t"));
        assertEquals(20, Table.read(one).get("fight", "server tick", "median_ms"));
    }
}
