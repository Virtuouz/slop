package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Lets a player walk the plan. What furniture is in the way is taken out, a few pieces at most; if
 * that doesn't help, the layout is drawn again, and then the map.
 */
final class WalkStep implements Step {
    /** How many pieces are taken out of one plan at most. */
    private static final int REPAIRS = 3;

    /** How many pieces are tried for one repair when it isn't plain which is in the way. */
    private static final int TRIES = 12;

    @Override
    public String name() {
        return "walk";
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(
                Key.ROOM_MAP,
                Key.ROOMS,
                Key.DOORS,
                Key.STAIRS,
                Key.OPENINGS,
                Key.MARKERS,
                FurnishStep.KEPT);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.MARKERS);
    }

    @Override
    public Optional<String> redoFrom() {
        return Optional.of("layout");
    }

    @Override
    public Optional<String> run(StepContext context) {
        List<Marker> markers = context.get(Key.MARKERS);
        Walkthrough.Report report = walk(context, markers);
        for (int repair = 0; repair < REPAIRS && !report.problems().isEmpty(); repair++) {
            List<Marker> fewer = null;
            int tried = 0;
            for (Marker piece : suspects(report)) {
                if (context.get(FurnishStep.KEPT).contains(piece)) {
                    continue;
                }
                if (tried++ == TRIES) {
                    break;
                }
                List<Marker> without = new ArrayList<>(markers);
                without.remove(piece);
                Walkthrough.Report again = walk(context, without);
                if (again.problems().size() < report.problems().size()) {
                    fewer = without;
                    report = again;
                    break;
                }
            }
            if (fewer == null) {
                break;
            }
            markers = fewer;
        }
        context.put(Key.MARKERS, List.copyOf(markers));
        List<Walkthrough.Problem> left = report.problems();
        if (left.isEmpty()) {
            return Optional.empty();
        }
        String more = left.size() > 1 ? " (and " + (left.size() - 1) + " more)" : "";
        return Optional.of(left.get(0) + more);
    }

    /** What may be in the way: first what is plainly so, then what a player gets next to. */
    private static List<Marker> suspects(Walkthrough.Report report) {
        List<Marker> suspects = new ArrayList<>();
        report.problems().forEach(problem -> problem.blocking().ifPresent(suspects::add));
        List<Marker> beside = new ArrayList<>(report.beside());
        // The pieces next to what failed first.
        if (!report.problems().isEmpty()) {
            var at = report.problems().get(0).at();
            beside.sort(
                    Comparator.comparingInt(piece ->
                            Math.abs(piece.pos().x() - at.x())
                                    + Math.abs(piece.pos().y() - at.y())
                                    + Math.abs(piece.pos().z() - at.z())));
        }
        suspects.addAll(beside);
        return suspects.stream().distinct().toList();
    }

    private static Walkthrough.Report walk(StepContext context, List<Marker> markers) {
        return Walkthrough.walk(
                context.get(Key.ROOM_MAP),
                context.get(Key.ROOMS),
                context.get(Key.DOORS),
                context.get(Key.STAIRS),
                context.get(Key.OPENINGS),
                markers,
                context.grounds());
    }
}
