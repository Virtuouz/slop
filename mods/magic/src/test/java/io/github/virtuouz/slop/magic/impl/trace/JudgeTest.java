package io.github.virtuouz.slop.magic.impl.trace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class JudgeTest {
    private static Verdict judge(Sigil sigil, List<TracePoint> trace) {
        return Judge.judge(sigil, trace, Rules.DEFAULT);
    }

    private static void fails(Verdict.Reason reason, Sigil sigil, List<TracePoint> trace) {
        Verdict verdict = judge(sigil, trace);
        assertEquals(Grade.FAILED, verdict.grade(), verdict.toString());
        assertEquals(reason, verdict.reason(), verdict.toString());
    }

    @Test
    void shippedSigilsSurviveShakingAndRushingWithoutMatchingAnotherPage() {
        List<String> pages = Hands.SIGILS.stream().filter(name -> name.contains("_")).toList();
        List<Sigil> sigils = pages.stream().map(Hands::sigil).toList();
        for (Sigil sigil : sigils) {
            String name = pages.get(sigils.indexOf(sigil));
            int shaky = 0;
            int rushed = 0;
            for (int seed = 0; seed < 100; seed++) {
                List<TracePoint> sway = Hands.shaky(sigil, 0.105, 0.8, seed);
                List<TracePoint> rush = rushed(sigil, seed);
                shaky += judge(sigil, sway).passed() ? 1 : 0;
                rushed += judge(sigil, rush).passed() ? 1 : 0;
                for (Sigil other : sigils) {
                    if (other != sigil) {
                        assertEquals(Grade.FAILED, judge(other, sway).grade(), name);
                        assertEquals(Grade.FAILED, judge(other, rush).grade(), name);
                    }
                }
            }
            assertTrue(shaky >= 95, name + " shaky: " + shaky);
            assertTrue(rushed >= 95, name + " rushed: " + rushed);
        }
    }

    // A fast hand reports fewer positions and undershoots or overshoots the guide.
    private static List<TracePoint> rushed(Sigil sigil, int seed) {
        TracePoint start = Hands.perfect(sigil).getFirst();
        float scale = 0.65F + 0.007F * ((37 * seed) % 100);
        return sigil
                .course(0.42 + 0.006 * seed)
                .traced((int) (sigil.course().length() * 150))
                .stream()
                .map(p ->
                        new TracePoint(
                                (p.x() - start.x()) * scale + start.x(),
                                (p.y() - start.y()) * scale + start.y(),
                                p.time()))
                .toList();
    }

    @Test
    void perfectIsFlawless() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            Verdict verdict = judge(sigil, Hands.perfect(sigil));
            assertEquals(Grade.FLAWLESS, verdict.grade(), verdict.toString());
            // The compared places don't lie exactly on each other.
            assertEquals(0, verdict.average(), 0.02);
        }
    }

    @Test
    void aShakyHandPassesAndAShakierOneIsNoBetter() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            double calm = 0;
            double shaky = 0;
            for (int seed = 0; seed < 40; seed++) {
                for (double wave : new double[] {0.3, 1.2}) {
                    Verdict slightly = judge(sigil, Hands.shaky(sigil, 0.03, wave, seed));
                    assertTrue(
                            slightly.grade().compareTo(Grade.CLEAN) >= 0, seed + ": " + slightly);
                    Verdict more = judge(sigil, Hands.shaky(sigil, 0.06, wave, seed));
                    assertTrue(more.passed(), seed + ": " + more);
                    calm += slightly.average();
                    shaky += more.average();
                }
            }
            assertTrue(calm < shaky, calm + " and " + shaky);
        }
    }

    @Test
    void theWrongWayRoundFails() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            List<TracePoint> perfect = Hands.perfect(sigil);
            List<double[]> places = new ArrayList<>();
            places.add(Hands.at(perfect.getFirst()));
            // From the start to the end, but what is between them backwards.
            for (int i = perfect.size() - 2; i > 0; i--) {
                places.add(Hands.at(perfect.get(i)));
            }
            places.add(Hands.at(perfect.getLast()));
            List<TracePoint> trace = Hands.through(4000, places.toArray(double[][]::new));
            assertEquals(Grade.FAILED, judge(sigil, trace).grade());
            fails(Verdict.Reason.STRAYED, sigil, reversed(perfect));
        }
    }

    private static List<TracePoint> reversed(List<TracePoint> trace) {
        List<TracePoint> reversed = new ArrayList<>();
        for (int i = trace.size() - 1; i >= 0; i--) {
            TracePoint point = trace.get(i);
            reversed.add(
                    new TracePoint(point.x(), point.y(), trace.getLast().time() - point.time()));
        }
        return reversed;
    }

    @Test
    void otherShapesFail() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            TracePoint start = Hands.perfect(sigil).getFirst();
            TracePoint end = Hands.perfect(sigil).getLast();
            for (String other : Hands.SIGILS) {
                if (!other.equals(name)) {
                    // With the right ends, or it would be too easy.
                    List<double[]> places = new ArrayList<>();
                    places.add(Hands.at(start));
                    Hands.perfect(Hands.sigil(other)).forEach(point -> places.add(Hands.at(point)));
                    places.add(Hands.at(end));
                    Verdict verdict =
                            judge(sigil, Hands.through(4000, places.toArray(double[][]::new)));
                    assertEquals(Grade.FAILED, verdict.grade(), other + ": " + verdict);
                }
            }
            Verdict line = judge(sigil, Hands.through(1000, Hands.at(start), Hands.at(end)));
            assertEquals(Grade.FAILED, line.grade(), line.toString());
        }
    }

    @Test
    void aScribbleOverEverythingFails() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            double[] start = Hands.at(Hands.perfect(sigil).getFirst());
            double[] end = Hands.at(Hands.perfect(sigil).getLast());
            Random random = new Random(364);
            for (int i = 0; i < 300; i++) {
                List<double[]> places = new ArrayList<>(List.of(start));
                double length = 0;
                double wanted = sigil.course().length() * (0.8 + random.nextDouble() * 3);
                while (length < wanted) {
                    double[] next = {
                        random.nextDouble() * 1.8 - 0.9, random.nextDouble() * 1.8 - 0.9
                    };
                    double[] last = places.getLast();
                    length += Math.hypot(next[0] - last[0], next[1] - last[1]);
                    places.add(next);
                }
                places.add(end);
                Verdict verdict =
                        judge(sigil, Hands.through(5000, places.toArray(double[][]::new)));
                assertEquals(Grade.FAILED, verdict.grade(), i + ": " + verdict);
            }
            // Line by line over the whole square.
            List<double[]> places = new ArrayList<>(List.of(start));
            for (double y = -0.9; y <= 0.9; y += 0.2) {
                places.add(new double[] {-0.9, y});
                places.add(new double[] {0.9, y});
            }
            places.add(end);
            fails(
                    Verdict.Reason.STRAYED,
                    sigil,
                    Hands.through(6000, places.toArray(double[][]::new)));
        }
    }

    @Test
    void whatIsNotFinishedFails() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            List<TracePoint> perfect = Hands.perfect(sigil);
            for (int percent : new int[] {5, 30, 60, 80}) {
                fails(
                        Verdict.Reason.UNFINISHED,
                        sigil,
                        perfect.subList(0, Math.max(2, perfect.size() * percent / 100)));
            }
        }
    }

    @Test
    void aLoopLeftOutFails() {
        Sigil sigil = Hands.sigil("tide");
        List<TracePoint> perfect = Hands.perfect(sigil);
        // The first loop, from its lowest point to where the line is lowest again.
        List<TracePoint> without = new ArrayList<>(perfect.subList(0, 15));
        without.addAll(perfect.subList(48, perfect.size()));
        fails(Verdict.Reason.STRAYED, sigil, without);
    }

    @Test
    void speedCountsLessThanAccuracy() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            assertEquals(Grade.CLEAN, judge(sigil, sigil.course().traced(20_000)).grade());
            // Hurrying a poor trace makes it no better.
            List<TracePoint> poor = Hands.shaky(sigil, 0.08, 1.2, 5);
            List<TracePoint> hurried =
                    poor.stream()
                            .map(point -> new TracePoint(point.x(), point.y(), point.time() / 3))
                            .toList();
            assertEquals(judge(sigil, poor).grade(), judge(sigil, hurried).grade());
            assertNotEquals(Grade.FLAWLESS, judge(sigil, hurried).grade());
            fails(Verdict.Reason.TOO_FAST, sigil, sigil.course().traced(50));
            fails(Verdict.Reason.TOO_FAST, sigil, sigil.course().traced(0));
        }
    }

    @Test
    void nonsenseIsRefused() {
        Sigil sigil = Hands.sigil("crest");
        fails(Verdict.Reason.NONSENSE, sigil, List.of());
        fails(Verdict.Reason.NONSENSE, sigil, Hands.perfect(sigil).subList(0, 1));
        List<TracePoint> many = sigil.course(0.005).traced(2000);
        assertTrue(many.size() > Judge.MOST_POINTS);
        fails(Verdict.Reason.NONSENSE, sigil, many);
        for (float far : new float[] {100, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            List<TracePoint> away = new ArrayList<>(Hands.perfect(sigil));
            away.set(10, new TracePoint(far, 0, away.get(10).time()));
            fails(Verdict.Reason.NONSENSE, sigil, away);
        }
        List<TracePoint> backInTime = new ArrayList<>(Hands.perfect(sigil));
        backInTime.set(10, new TracePoint(0, 0, backInTime.get(9).time() - 1));
        fails(Verdict.Reason.NONSENSE, sigil, backInTime);
    }

    /** The player sees the line, so its grade has to look right. */
    @Test
    void aLineThatVisiblySwaysIsNotFlawless() {
        for (String name : Hands.SIGILS) {
            Sigil sigil = Hands.sigil(name);
            int flawless = 0;
            int rough = 0;
            for (int seed = 0; seed < 40; seed++) {
                Verdict swaying = judge(sigil, Hands.shaky(sigil, 0.06, 0.8, seed));
                flawless += swaying.grade() == Grade.FLAWLESS ? 1 : 0;
                Verdict wild = judge(sigil, Hands.shaky(sigil, 0.13, 0.8, seed));
                rough += wild.grade().compareTo(Grade.ROUGH) <= 0 ? 1 : 0;
            }
            assertTrue(flawless <= 4, name + ": " + flawless + " flawless");
            assertTrue(rough >= 30, name + ": " + rough + " rough or failed");
        }
    }

    @Test
    void toleranceForgives() {
        Sigil sigil = Hands.sigil("coil");
        int strict = 0;
        int usual = 0;
        int mild = 0;
        for (int seed = 0; seed < 40; seed++) {
            List<TracePoint> poor = Hands.shaky(sigil, 0.09, 1.2, seed);
            strict += Judge.judge(sigil, poor, tolerance(0.4)).grade().ordinal();
            usual += Judge.judge(sigil, poor, tolerance(1)).grade().ordinal();
            mild += Judge.judge(sigil, poor, tolerance(3)).grade().ordinal();
        }
        assertTrue(strict < 40, "Strict: " + strict);
        assertTrue(usual > 40 && usual < 100, "Usual: " + usual);
        assertTrue(mild > 90, "Mild: " + mild);
    }

    private static Rules tolerance(double tolerance) {
        Rules usual = Rules.DEFAULT;
        return new Rules(
                tolerance,
                usual.rough(),
                usual.clean(),
                usual.flawless(),
                usual.worst(),
                usual.flawlessPace());
    }
}
