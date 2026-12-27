package io.github.virtuouz.slop.combat.impl.move;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * How a node's own ticks become the game's: straight pieces between corners. A slow weapon takes
 * its extra time to wind up and to recover, not to strike. The server, the picture and the trail
 * all go by this one.
 *
 * @param file the corners on the node's own clock
 * @param real the same corners in the game's ticks since the node began
 */
public record Timing(List<Double> file, List<Double> real) {
    /** A strike is never stretched beyond this many of the game's ticks. */
    private static final double LONGEST_STRIKE = 3;

    /**
     * @param speed swings a second, as the weapon's attack speed says
     * @param before how long the action already took in earlier nodes
     */
    public static Timing of(
            Graph.Node node, Optional<Graph.Clock> clock, double speed, double before) {
        double factor =
                clock.flatMap(Graph.Clock::swing).map(swing -> 20 / (swing * speed)).orElse(1.0);
        List<double[]> pieces = pieces(node);
        double struck = 0;
        double rest = 0;
        for (double[] piece : pieces) {
            if (piece[2] > 0) {
                struck += strike(piece[1] - piece[0], factor);
            } else {
                rest += piece[1] - piece[0];
            }
        }
        double total = node.ticks() * factor;
        // A node that is one long strike has nothing else to stretch.
        double others = rest > 0 ? (total - struck) / rest : factor;
        List<Double> file = new ArrayList<>(List.of(0.0));
        List<Double> real = new ArrayList<>(List.of(0.0));
        for (double[] piece : pieces) {
            double length = piece[1] - piece[0];
            boolean strikes = piece[2] > 0;
            file.add(piece[1]);
            real.add(
                    real.getLast()
                            + (strikes && rest > 0 ? strike(length, factor) : length * others));
        }
        double least =
                clock.flatMap(Graph.Clock::least).map(swings -> swings * 20 / speed).orElse(0.0)
                        - before;
        if (node.flight().isEmpty() && least > real.getLast()) {
            if (pieces.getLast()[2] > 0) {
                file.add(node.ticks());
                real.add(least);
            } else {
                real.set(real.size() - 1, least);
            }
        }
        return new Timing(List.copyOf(file), List.copyOf(real));
    }

    /**
     * The same after an early landing: it begins so many ticks before the node and has caught up a
     * tick later. Everything that goes by this clock then passes faster, and nothing is left out.
     */
    Timing behind(double ticks) {
        if (ticks <= 0) {
            return this;
        }
        List<Double> file = new ArrayList<>(List.of(-ticks, file(1)));
        List<Double> real = new ArrayList<>(List.of(0.0, 1.0));
        for (int i = 0; i < this.real.size(); i++) {
            if (this.real.get(i) > 1) {
                file.add(this.file.get(i));
                real.add(this.real.get(i));
            }
        }
        return new Timing(List.copyOf(file), List.copyOf(real));
    }

    private static double strike(double length, double factor) {
        return Math.min(length * factor, Math.max(length, LONGEST_STRIKE));
    }

    /** From, to, and 1 while any blow strikes. */
    private static List<double[]> pieces(Graph.Node node) {
        List<double[]> pieces = new ArrayList<>();
        double at = 0;
        for (Graph.Span span :
                node.blows().stream()
                        .map(Graph.Blow::at)
                        .sorted(Comparator.comparingDouble(Graph.Span::first))
                        .toList()) {
            if (span.end() <= at) {
                continue;
            }
            if (span.first() > at) {
                pieces.add(new double[] {at, span.first(), 0});
                at = span.first();
            } else if (!pieces.isEmpty() && pieces.getLast()[2] > 0) {
                // Two blows that overlap are one strike.
                at = pieces.removeLast()[0];
            }
            pieces.add(new double[] {at, span.end(), 1});
            at = span.end();
        }
        if (at < node.ticks()) {
            pieces.add(new double[] {at, node.ticks(), 0});
        }
        return pieces;
    }

    /** How long the node takes. */
    public double length() {
        return real.getLast();
    }

    /** The node's own tick, so long after it began. */
    public double file(double time) {
        return between(real, file, time);
    }

    /** When the node's own tick comes, after it began. */
    public double real(double tick) {
        return between(file, real, tick);
    }

    private static double between(List<Double> from, List<Double> to, double at) {
        if (at <= from.getFirst()) {
            return to.getFirst();
        }
        for (int i = 1; i < from.size(); i++) {
            double end = from.get(i);
            if (at < end) {
                double begin = from.get(i - 1);
                return to.get(i - 1) + (at - begin) / (end - begin) * (to.get(i) - to.get(i - 1));
            }
        }
        return to.getLast();
    }
}
