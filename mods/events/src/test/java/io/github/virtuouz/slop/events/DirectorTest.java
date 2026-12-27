package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.Director.Kind.BIG;
import static io.github.virtuouz.slop.events.Director.Kind.SMALL;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DirectorTest {
    private static final int DAY = 1200;
    private static final Director.Pace PACE = Director.Pace.DEFAULTS;

    private static final class Stats {
        final List<Long> dates = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        final Set<UUID> anchors = new HashSet<>();
        int repeats;

        String summary() {
            var gaps = new ArrayList<Long>();
            for (int i = 1; i < dates.size(); i++) gaps.add(dates.get(i) - dates.get(i - 1));
            var stats = gaps.stream().mapToLong(Long::longValue).summaryStatistics();
            return String.format(
                    Locale.ROOT,
                    "%d starts %.2f / %.2f / %.2f days, %d repeats",
                    dates.size(),
                    stats.getMin() / (double) DAY,
                    stats.getAverage() / DAY,
                    stats.getMax() / (double) DAY,
                    repeats);
        }
    }

    private record Run(Stats big, Stats small) {}

    private Run simulate(
            String name, int players, int groups, boolean sleep, boolean offline, int pressure) {
        var clock = new Director(223);
        var members = new ArrayList<Director.Member>();
        for (int i = 0; i < players; i++)
            members.add(new Director.Member(new UUID(0, i), "world", i % groups * 500, 64, i));
        var run = new Run(new Stats(), new Stats());
        int played = sleep ? 650 : DAY;
        for (int day = 0; day < 200; day++) {
            if (offline && day % 10 == 0) {
                long before = clock.now;
                for (int i = 0; i < 20 * DAY * 30; i++) if (clock.second(false)) clock.advance();
                assertEquals(before, clock.now);
            }
            for (int tick = 0; tick < played * 20; tick++) {
                if (!clock.second(true) || !clock.advance()) continue;
                var kind = clock.schedule(PACE, pressure);
                if (kind == null) continue;
                var parties = Director.groups(members, 96);
                assertEquals(groups, parties.size());
                var pick =
                        clock.choose(
                                kind,
                                parties,
                                group -> {
                                    var choices = new ArrayList<Director.Choice>();
                                    for (int i = 1; i <= 4; i++)
                                        choices.add(
                                                new Director.Choice(
                                                        kind.name() + i,
                                                        new Director.Entry(kind, i, 0),
                                                        group.getFirst()));
                                    return choices;
                                });
                if (pick == null) continue;
                var stats = kind == BIG ? run.big() : run.small();
                if (pick.id().equals(clock.last.get(kind))) stats.repeats++;
                stats.dates.add(clock.now);
                stats.seen.add(pick.id());
                stats.anchors.add(pick.anchor());
                clock.started(pick, parties, PACE);
            }
        }
        assertEquals(200L * played, clock.now);
        System.out.println(name + " big " + run.big.summary() + " small " + run.small.summary());
        assertTrue(run.small.dates.size() > 3 * run.big.dates.size());
        for (var stats : List.of(run.big, run.small)) {
            assertTrue(stats.seen.size() >= 3);
            assertTrue(stats.repeats * 10 < stats.dates.size());
        }
        return run;
    }

    @Test
    void twoHundredDays() {
        var solo = simulate("solo", 1, 1, false, false, 0);
        var ten = simulate("spread", 10, 10, false, false, 0);
        var two = simulate("two groups", 10, 2, false, false, 0);
        var sleep = simulate("sleep", 1, 1, true, false, 0);
        var paused = simulate("offline", 1, 1, false, true, 0);
        var late = simulate("pressure", 1, 1, false, false, 50);
        assertEquals(solo.big.dates, paused.big.dates);
        assertEquals(solo.small.dates, paused.small.dates);
        assertEquals(solo.big.dates.subList(0, sleep.big.dates.size()), sleep.big.dates);
        assertTrue(sleep.big.dates.size() < solo.big.dates.size());
        assertTrue(late.big.dates.size() > solo.big.dates.size());
        assertEquals(10, ten.small.anchors.size());
        for (var run : List.of(solo, ten, two)) {
            assertEquals(solo.big.dates, run.big.dates);
            assertTrue(run.small.dates.size() < 2 * solo.small.dates.size());
            assertTrue(run.big.dates.size() >= 21 && run.big.dates.size() <= 30);
            var gaps = new HashSet<Long>();
            for (int i = 1; i < run.big.dates.size(); i++) {
                long gap = run.big.dates.get(i) - run.big.dates.get(i - 1);
                assertTrue(gap >= 4 * DAY && gap <= 12 * DAY);
                gaps.add(gap);
            }
            assertTrue(gaps.size() >= 15);
        }
    }

    @Test
    void connectedGroupsHaveEqualOddsAndWeightsApplyWithinThem() {
        var members = new ArrayList<Director.Member>();
        for (int i = 0; i < 10; i++)
            members.add(
                    new Director.Member(new UUID(0, i), i == 0 ? "other" : "world", 90 * i, 0, 0));
        var groups = Director.groups(members, 96);
        assertEquals(2, groups.size());
        var clock = new Director(223);
        int lone = 0;
        int heavy = 0;
        for (int i = 0; i < 10000; i++) {
            var pick =
                    clock.choose(
                            SMALL,
                            groups,
                            group ->
                                    List.of(
                                            new Director.Choice(
                                                    "a",
                                                    new Director.Entry(SMALL, 1, 0),
                                                    group.getFirst()),
                                            new Director.Choice(
                                                    "b",
                                                    new Director.Entry(SMALL, 4, 0),
                                                    group.getFirst())));
            if (pick.anchor().equals(new UUID(0, 0))) lone++;
            if (pick.id().equals("b")) heavy++;
        }
        assertTrue(lone > 4800 && lone < 5200);
        assertTrue(heavy > 7800 && heavy < 8200);
    }
}
