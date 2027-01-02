package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.Channel;
import io.github.virtuouz.slop.combat.impl.pose.Flow;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The stock light cut, optionally tilted about its contact point. */
public enum EyeSwing {
    RIGHT,
    LEFT,
    FALL_RIGHT,
    FALL_LEFT,
    RISE_RIGHT,
    RISE_LEFT,
    DOWN,
    THRUST;

    public static final float LENGTH = .86F;

    private int side() {
        return this == LEFT || this == RISE_LEFT || this == FALL_LEFT ? -1 : 1;
    }

    private int from(int side) {
        return this == LEFT || this == FALL_LEFT ? -side : side;
    }

    public static final class Motion {
        public final Compact compact;
        private final Flow cut;
        private final double[] ready;

        public Motion(AnimationSet stock) {
            compact = new Compact(stock);
            ready = stock.ready();
            var first = new Flow.Part(stock.light(AnimationSet.Hands.MAIN, 0), 7, 25);
            var second = new Flow.Part(stock.light(AnimationSet.Hands.MAIN, 1), 7, 25);
            cut = new Flow(null, first, second, stock.fight(), 2, stock.weight());
        }

        // The mark belongs to the drum, which passes centre a little after the attack key.
        private record Crossing(float reach, double tick, float height) {}

        private Crossing cached;

        private Vector3f centre(double time, float reach) {
            var held = OwnView.of(cut.at(time), 1, 1, Holding.ONE, false).main();
            return new Vector3f(held.grip()).fma(reach, held.blade());
        }

        private Crossing crossing(float reach) {
            if (cached != null && cached.reach == reach) return cached;
            double lo = 6, hi = 11;
            for (int j = 0; j < 18; j++) {
                double mid = (lo + hi) / 2;
                if (centre(mid, reach).x > 0) lo = mid;
                else hi = mid;
            }
            double t = (lo + hi) / 2;
            return cached = new Crossing(reach, t, centre(t, reach).y);
        }

        private static OwnHold hand(OwnView.Held held, Vector3f offset) {
            var blade = held.blade();
            var turn = Stance.turned(blade, new Vector3f(blade).cross(held.flat()));
            return new OwnHold(
                    new Vector3f(held.arm().fist()).add(offset), held.arm().forearm(), turn);
        }

        @Nullable
        public OwnHold[] sample(
                List<Graph.Blow> blows,
                double tick,
                double duration,
                boolean mirror,
                boolean both,
                float reach) {
            blows = blows.stream().filter(b -> !b.secondary()).toList();
            double start = 0;
            for (int i = 0; i < blows.size(); i++) {
                var blow = blows.get(i);
                if (blow.swing().isEmpty()) return null;
                double mark = blow.contact().orElseThrow();
                boolean last = i + 1 == blows.size();
                double end =
                        last ? duration : (mark + blows.get(i + 1).contact().orElseThrow()) * .5;
                if (tick > end && !last) {
                    start = end;
                    continue;
                }
                var swing = blow.swing().get();
                int side = mirror ? -1 : 1;
                int from = swing.from(side);
                var contact = crossing(reach);
                double delta = tick - mark;
                double room = delta < 0 ? mark - start : end - mark;
                double age = Math.abs(delta) * Math.max(1, 8 / Math.max(.01, room));
                double phase = contact.tick + Math.copySign(Math.min(age, 3), delta);
                float angle =
                        swing == RIGHT || swing == LEFT
                                ? 0
                                : from * (float) Math.toRadians(swing == RISE_RIGHT ? -36 : 36);
                var mode = both ? Holding.BOTH : Holding.ONE;
                var view = OwnView.of(cut.at(phase), from, 1, mode, false);
                // Tilt the path about contact. Both fists travel with the drum,
                // leaving the stock wrist and forearm rotations intact.
                var pivot =
                        new Vector3f(view.main().arm().fist())
                                .fma(reach, view.main().blade())
                                .sub(0, contact.height, 0);
                var offset = new Vector3f(pivot).rotateZ(angle).sub(pivot);
                OwnHold main = hand(view.main(), offset);
                OwnHold other =
                        both
                                ? hand(view.other(), offset)
                                : new OwnHold(
                                        new Vector3f(-side * .4F, -1.2F, -.6F),
                                        main.forearm(),
                                        main.weapon());
                if (age > 3) {
                    int wait = side;
                    if (delta < 0 && i > 0) wait = from;
                    if (delta > 0 && !last) {
                        var next = blows.get(i + 1).swing().orElseThrow();
                        wait = next.from(side);
                    }
                    var rest = OwnView.of(ready, wait, 1, mode, false);
                    float t = (float) Math.min(1, (age - 3) / 5);
                    t = t * t * (3 - 2 * t);
                    main = main.mix(hand(rest.main(), new Vector3f()), t);
                    if (both) other = other.mix(hand(rest.other(), new Vector3f()), t);
                }
                return new OwnHold[] {main, other};
            }
            return null;
        }
    }

    // The short single-hand swing remains available to the scythe trial.
    public static final class Compact {
        private final Flow cut;
        private final float centre;

        public Compact(AnimationSet stock) {
            var light = new Flow.Part(stock.light(AnimationSet.Hands.MAIN, 0), 6, 15);
            cut = new Flow(null, light, null, stock.ready(), 2, stock.weight());
            centre = across(0);
        }

        private float across(double time) {
            var pose = cut.at(6 + time);
            return (float) (pose[Channel.VIEW_HAND.at()] + .55 * pose[Channel.VIEW_BLADE.at()]);
        }

        // The old keys carry on up past the shoulder. Stop at the low catch.
        private Vector3f stroke(EyeSwing swing, double time) {
            float x = Math.clamp(across(time) - centre, -.87F, .87F);
            float out = Math.abs(x);
            float slope =
                    switch (swing) {
                        case RISE_RIGHT, RISE_LEFT -> -.14F;
                        case FALL_RIGHT, FALL_LEFT -> .14F;
                        default -> 0;
                    };
            return switch (swing) {
                case DOWN -> new Vector3f(Math.max(0, x) * .74F, Math.min(.025F, .45F * x), 0);
                case THRUST -> new Vector3f(.5F * out, -.28F * out, .34F * (1 - out));
                default -> new Vector3f(swing.side() * x, -.18F - .19F * out + slope * x, 0);
            };
        }

        private static Vector3f rest(int side) {
            return new Vector3f(.66F * side, -.24F, 0);
        }

        // Split each gap at its midpoint. Keep three ticks of the stock cut
        // on each side of contact and five to ease into or out of rest.
        @Nullable
        Vector3f point(List<Graph.Blow> blows, double tick, double duration) {
            blows = blows.stream().filter(b -> !b.secondary()).toList();
            int start = 1;
            double previous = 0;
            for (int i = 0; i < blows.size(); i++) {
                var blow = blows.get(i);
                var swing = blow.swing().orElse(null);
                if (swing == null) return null;
                double mark = blow.contact().orElseThrow();
                var next = i + 1 < blows.size() ? blows.get(i + 1) : null;
                double end = next == null ? duration : (mark + next.contact().orElseThrow()) / 2;
                int finish = next == null ? 1 : next.swing().orElseThrow().side();
                if (tick <= end || next == null) {
                    double time = tick - mark;
                    double room = time < 0 ? mark - previous : end - mark;
                    double age = Math.abs(time) * Math.max(1, 8 / Math.max(.01, room));
                    var side = rest(time < 0 ? start : finish);
                    if (age >= 8) return side;
                    var at = stroke(swing, Math.copySign(Math.min(3, age), time));
                    if (age <= 3) return at;
                    float t = (float) ((age - 3) / 5);
                    t *= t * (3 - 2 * t);
                    boolean cross = at.x * side.x < 0;
                    at.lerp(side, t);
                    if (cross) at.y -= 3 * t * (1 - t);
                    return at;
                }
                start = finish;
                previous = end;
            }
            return null;
        }

        @Nullable
        public OwnHold[] sample(
                List<Graph.Blow> blows,
                double tick,
                double duration,
                boolean mirror,
                boolean both,
                float length) {
            var head = point(blows, tick, duration);
            if (head == null) return null;
            int side = mirror ? -1 : 1;
            var blade = new Vector3f(side * (.72F * head.x - .21F), .46F, -1).normalize();
            var turn = Stance.turned(blade, new Vector3f(0, -1, 0));
            var fist =
                    new Vector3f(side * head.x, head.y, -.94F - head.z)
                            .fma(-.81F * length, new Vector3f(blade.x, blade.y, 0));
            var other =
                    both
                            ? new Vector3f(fist).fma(.28F, blade)
                            : new Vector3f(-side * .4F, -1.2F, -.6F);
            return new OwnHold[] {
                new OwnHold(fist, new Vector3f(-side * .46F, .72F, -.52F).normalize(), turn),
                new OwnHold(other, new Vector3f(side * .46F, .72F, -.52F).normalize(), turn)
            };
        }
    }
}
