package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Profile.Budget;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A player's trial action. Visits renew attempts, never the first node's limits. */
final class ActionCredit {
    private final Budget cap;
    private final Map<Integer, Budget> remaining = new HashMap<>();
    private final Map<Graph.Side, Double> hands = new EnumMap<>(Graph.Side.class);
    private final Set<String> worn = new HashSet<>();
    private Late.Visit attempts = new Late.Visit();
    private long visit;

    ActionCredit(Budget cap) {
        this.cap = cap;
    }

    boolean attempt(Visit id, Run run, Graph.Blow blow, int owner) {
        if (visit != id.visit()) {
            visit = id.visit();
            attempts = attempts.continuation();
            worn.clear();
        }
        return attempts.reserve(run, blow, owner);
    }

    /** Hold before entering vanilla. A denied attack returns its amounts, never its attempt. */
    Budget take(int owner, Budget node, Budget share) {
        return take(owner, node, share, 1);
    }

    Budget take(int owner, Budget node, Budget share, double power) {
        return take(owner, node, share, power, 1);
    }

    Budget take(int owner, Budget node, Budget share, double power, double push) {
        Budget left = remaining.getOrDefault(owner, cap);
        Budget hit =
                new Budget(
                        Math.min(left.damage(), node.damage() * share.damage() * power),
                        Math.min(left.stagger(), node.stagger() * share.stagger() * power),
                        Math.min(left.push(), node.push() * share.push() * push),
                        Math.min(left.exhaustion(), node.exhaustion() * share.exhaustion()),
                        Math.min(left.proc(), node.proc() * share.proc()),
                        Math.min(left.resource(), node.resource() * share.resource()),
                        node.wear() * share.wear());
        remaining.put(owner, change(left, hit, -1));
        return hit;
    }

    void denied(int owner, Budget hit) {
        remaining.put(owner, change(remaining.get(owner), hit, 1));
    }

    private static Budget change(Budget left, Budget hit, int sign) {
        return new Budget(
                left.damage() + sign * hit.damage(),
                left.stagger() + sign * hit.stagger(),
                left.push() + sign * hit.push(),
                left.exhaustion() + sign * hit.exhaustion(),
                left.proc() + sign * hit.proc(),
                left.resource() + sign * hit.resource(),
                0);
    }

    double wear(Graph.Side hand, String blow, double request) {
        if (!worn.add(blow)) return 0;
        double left = hands.getOrDefault(hand, cap.wear());
        double paid = Math.min(left, request);
        hands.put(hand, left - paid);
        return paid;
    }
}
