package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * One time through a light combo: full once so many clicks in a row have hurt somebody as the whole
 * phrase has, from its first one on. A way in that stands for the first click counts as it. One
 * that stands for a later click skips a part, so no full combo comes of it.
 */
final class Phrase {
    private final List<String> milestones;
    @Nullable private String mark;
    private boolean markedHit;

    Phrase(List<String> milestones) {
        this.milestones = List.copyOf(milestones);
        first = "";
        clicks = milestones.size();
    }

    /** A landing or automatic exit can supply the mark, but cannot add a click. */
    void visit(@Nullable String next) {
        if (next == null) return;
        if (mark != null) broken = true;
        mark = next;
    }

    void hit(boolean marked) {
        if (marked) markedHit = true;
    }

    void reset() {
        hurt = 0;
        broken = mark != null;
    }

    boolean complete(boolean eligible) {
        boolean valid =
                eligible
                        && !broken
                        && markedHit
                        && hurt < milestones.size()
                        && milestones.get(hurt).equals(mark);
        mark = null;
        markedHit = false;
        broken = false;
        hurt = valid ? hurt + 1 : 0;
        if (hurt == 0 || hurt != milestones.size()) return false;
        hurt = 0;
        return true;
    }

    private final String first;
    private final int clicks;
    private int hurt;
    private boolean broken;

    int step(String milestone) {
        int step = milestones.indexOf(milestone) + 1;
        if (step == 1) {
            hurt = 0;
            broken = false;
        }
        broken |= step == 0 || step != hurt + 1;
        return step;
    }

    Phrase(Graph graph) {
        milestones = List.of();
        String name =
                graph.ways().stream()
                        .filter(way -> way.from().isEmpty())
                        .findFirst()
                        .orElse(graph.ways().getLast())
                        .to();
        first = name;
        Set<String> seen = new HashSet<>();
        int count = 0;
        while (name != null && seen.add(name)) {
            Graph.Node node = graph.nodes().get(name);
            if (node.flight().isPresent()) {
                // The landing belongs to the same click.
                name = node.flight().get().to();
                continue;
            }
            count++;
            name =
                    node.links().stream()
                            .filter(link -> link.on() == Graph.Input.LIGHT)
                            .findFirst()
                            .map(Graph.Link::to)
                            .orElse(null);
        }
        clicks = count;
    }

    /** A click of the combo begins in this node. Returns whether it is the first. */
    boolean begins(String node) {
        if (!node.equals(first)) {
            return false;
        }
        hurt = 0;
        broken = false;
        return true;
    }

    /** It is over. Returns whether that makes the combo full. */
    boolean over(boolean hit) {
        broken |= !hit;
        return !broken && ++hurt == clicks;
    }
}
