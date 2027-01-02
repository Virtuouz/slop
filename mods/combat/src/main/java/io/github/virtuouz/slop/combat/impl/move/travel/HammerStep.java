package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The trial mace has two independent pushes before its optional slam. */
public final class HammerStep {
    private static final Map<Player, HammerStep> STEPS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private final StepWay[] ways = new StepWay[3];
    private double start = Double.NaN;
    private Steering keys = Steering.NONE;
    private boolean longReach;
    private int target = -1;
    private Vec3 previous;
    private double sample;
    private double closing;
    private double pace;
    private double retreat;
    private int beat = -1;

    // Use observed motion on both sides. A teleport or a different target
    // starts a fresh estimate. Do not extrapolate the impulse of a hit.
    private double approach(LivingEntity mob, Vec3 face, double time) {
        double elapsed = time - sample;
        if (target == mob.getId() && elapsed > 0 && elapsed <= 2) {
            Vec3 delta = previous.subtract(mob.position());
            double speed = delta.dot(face) / elapsed;
            closing =
                    delta.horizontalDistance() > elapsed * .6
                            ? 0
                            : Math.clamp(.55 * speed + .45 * closing, 0, .28);
        } else if (target != mob.getId() || elapsed != 0) closing = 0;
        // Carry the approach through a short stagger or a sideways hit.
        if (target != mob.getId() || elapsed > 3) pace = 0;
        pace = Math.max(closing, pace * .94);
        previous = mob.position();
        target = mob.getId();
        sample = time;
        return closing;
    }

    private static HammerStep of(Player body) {
        return STEPS.computeIfAbsent(body, ignored -> new HammerStep());
    }

    public static boolean active(Run run) {
        return run.part().clip().getNamespace().equals("sketch")
                && (run.node().equals("main") || run.node().equals("main_slam"))
                && run.plan().graph().edges().containsKey("haft");
    }

    public static void steer(Player body, Steering keys) {
        of(body).keys = keys;
    }

    public static StepWay choose(Steering keys) {
        return keys.along() == StepWay.NONE ? keys.across() : keys.along();
    }

    public static StepWay pose(Player body, Run run, double tick) {
        if (!active(run)) return StepWay.NONE;
        var state = of(body);
        int index = run.node().equals("main_slam") ? 2 : tick >= 19.5 ? 1 : 0;
        StepWay way = state.ways[index];
        // The presentation clock can cross a boundary just before the next input sample.
        if (index == 1 && way == null) way = state.ways[0];
        if (way == null) way = choose(run.ask().held());
        return run.ask().mirrored() ? way.mirrored() : way;
    }

    private static double ease(double t, double a, double b) {
        double u = Math.clamp((t - a) / (b - a), 0, 1);
        return u * u * (3 - 2 * u);
    }

    public static double advance(int i, StepWay way, double t) {
        double offset =
                switch (way) {
                    case LEFT -> .48;
                    case RIGHT -> -.38;
                    case BACK -> -.28;
                    default -> 0;
                };
        return switch (i) {
            case 0 -> .8 * ease(t, 2 + offset, 8);
            case 1 -> ease(t, 15.5 + offset, 21);
            default -> 1.5 * ease(t, 33 + offset, 40);
        };
    }

    public static double remaining(int index, double distance, double width) {
        return Math.max(0, distance - (1.95 - .11 * index) - Math.max(0, (width - .6) / 2));
    }

    private static double early(Run run, double at) {
        double drawn = run.stepped(at).z;
        return Math.max(0, Math.min(.1 * ease(at - run.start(), 2, 8), .231 - drawn));
    }

    // The slam starts on a fractional tick before the next travelling sample.
    // Latch its key at the handoff, even if the first two steps are stationary.
    static void enter(Player player, Run run) {
        if (!active(run) || !run.node().equals("main_slam")) return;
        var state = of(player);
        if (state.start != run.start()) {
            state.start = run.start();
            state.ways[2] = choose(state.keys);
        }
    }

    static Vec3 move(Player player, Run run, Stand before, double from, double to, Vec3 wanted) {
        HammerStep state = of(player);
        boolean slam = run.node().equals("main_slam");
        if (state.start != run.start()) {
            state.start = run.start();
            if (!slam) java.util.Arrays.fill(state.ways, null);
            else state.ways[2] = null;
        }
        double zero = run.start() - (slam ? 43 / 1.5 : 0);
        int i = slam ? 2 : from - zero >= 13 ? 1 : 0;
        boolean first = state.ways[i] == null;
        if (first) state.ways[i] = choose(i == 0 ? run.ask().held() : state.keys);
        StepWay way = state.ways[i];
        float yaw = (float) before.yaw();
        Vec3 face = StepWay.FORWARD.in(yaw);
        Vec3 move =
                wanted.add(
                        way.in(yaw)
                                .scale(advance(i, way, to - zero) - advance(i, way, from - zero)));
        if (way == StepWay.BACK) return move;
        if (state.beat != i || first) {
            state.beat = i;
            state.retreat = 0;
        }
        double limit = Double.POSITIVE_INFINITY;
        LivingEntity nearest = null;
        for (var mob :
                player.level()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                player.getBoundingBox().inflate(5, 1, 5),
                                e ->
                                        e != player
                                                && e.isAlive()
                                                && !e.isSpectator()
                                                && player.canAttack(e))) {
            Vec3 delta = mob.position().subtract(player.position());
            double distance = delta.dot(face);
            if (distance <= 0
                    || Math.abs(delta.dot(StepWay.LEFT.in(yaw))) > .5 + mob.getBbWidth() / 2)
                continue;
            double room = distance - (1.95 - .11 * i) - Math.max(0, (mob.getBbWidth() - .6) / 2);
            if (room < limit) {
                limit = room;
                nearest = mob;
            }
        }
        if (i == 0 && way == StepWay.FORWARD) {
            if (first) state.longReach = Double.isFinite(limit) && limit > 1.95;
            if (state.longReach) move = move.add(face.scale(early(run, to) - early(run, from)));
        }
        if (nearest == null) return move;
        double speed = state.approach(nearest, face, from);
        double open =
                zero
                        + switch (i) {
                            case 0 -> 11 / 1.5;
                            case 1 -> 31 / 1.5;
                            default -> 61 / 1.5;
                        };
        // Without a dash, finish the opening step toward a distant opponent.
        // Use the same reach cap below, including the allowance for a closing body.
        if (i == 0 && way == StepWay.NONE && from < open) {
            double step = ease(to - zero, 2, open - zero) - ease(from - zero, 2, open - zero);
            move = move.add(face.scale(step * Math.clamp(limit - .35, 0, .42)));
        }
        // Leave room for continued approach during the stroke and the next
        // gather. Do not spend the whole dash just because the target pauses.
        double reserve = Math.min(i == 2 ? .45 : .88, state.pace * 10);
        double projected = limit - reserve - speed * Math.max(0, open - from + .65);
        if (i == 2
                && Math.abs(
                                nearest.position()
                                        .subtract(player.position())
                                        .dot(StepWay.LEFT.in(yaw)))
                        > .18) projected -= .25;
        double forward = Math.min(move.dot(face), Math.max(0, projected));
        if (projected < 0 && from < open) {
            double a =
                    zero
                            + switch (i) {
                                case 0 -> 2;
                                case 1 -> 15.5;
                                default -> 33;
                            };
            double u = ease(from, a, open), v = ease(to, a, open);
            double back =
                    Math.min(.5 - state.retreat, -projected) * (v - u) / Math.max(1e-6, 1 - u);
            if (way == StepWay.LEFT || way == StepWay.RIGHT) {
                double lateral = move.dot(StepWay.LEFT.in(yaw));
                back = Math.min(back, Math.abs(lateral) * .55);
                move =
                        move.add(
                                StepWay.LEFT
                                        .in(yaw)
                                        .scale(
                                                Math.copySign(
                                                                Math.sqrt(
                                                                        Math.max(
                                                                                0,
                                                                                lateral * lateral
                                                                                        - back
                                                                                                * back)),
                                                                lateral)
                                                        - lateral));
            }
            // Release only while a foot can move. Avoid reversing a completed step.
            forward = -back;
            state.retreat += back;
        }
        return move.add(face.scale(forward - move.dot(face)));
    }
}
