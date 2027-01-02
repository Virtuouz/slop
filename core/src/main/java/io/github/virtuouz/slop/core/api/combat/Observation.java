package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * Immutable combat evidence. Positions are XYZ in blocks, angles in degrees and times in ticks
 * unless named otherwise.
 */
public record Observation(Id id, Sample sample, String reason, Detail detail) {
    public record Point(double x, double y, double z) {}

    public record Box(Point min, Point max) {}

    public record Actor(UUID uuid, long life) {}

    public record Visit(Actor actor, long generation, long action, long visit) {}

    /** Keep the actual part even when several parts share one victim. */
    public record Id(
            Visit visit,
            String blow,
            Optional<Actor> victim,
            Optional<Actor> part,
            String kind,
            long occurrence) {}

    /**
     * Source clocks stay separate. Sequence joins a prediction to its authoritative disposition.
     */
    public record Sample(
            UUID take,
            String view,
            UUID observer,
            long row,
            long frame,
            long sequence,
            long equipment,
            String revision,
            double tick,
            long nanos,
            double phase,
            double clip) {}

    public sealed interface Detail {}

    public record Marker() implements Detail {}

    public record Input(
            String command,
            int steering,
            int slot,
            double received,
            double due,
            double dispatched,
            long acknowledged,
            boolean rawJump,
            boolean jump,
            int number,
            String result,
            List<String> context)
            implements Detail {
        public Input {
            context = List.copyOf(context);
        }

        public Input(
                String command,
                int steering,
                int slot,
                double received,
                double due,
                double dispatched,
                long acknowledged,
                boolean rawJump,
                boolean jump) {
            this(
                    command,
                    steering,
                    slot,
                    received,
                    due,
                    dispatched,
                    acknowledged,
                    rawJump,
                    jump,
                    -1,
                    "",
                    List.of());
        }
    }

    public record Choice(
            String request,
            int steering,
            List<String> context,
            String graph,
            String node,
            String entry)
            implements Detail {
        public Choice {
            context = List.copyOf(context);
        }
    }

    /** Last age is inclusive, measured from the paid roll on this side. */
    public record Dodge(int roll, int attacker, int lastAge) implements Detail {}

    public record Protection(double start, double protectedUntil, double end) implements Detail {}

    public record State(
            String graph,
            String node,
            String entry,
            int way,
            int steering,
            double start,
            double speed,
            boolean mirror,
            double mainLength,
            double offLength,
            List<Point> corners,
            String guard,
            String flight,
            Optional<Point> lock)
            implements Detail {
        public State {
            corners = List.copyOf(corners);
        }
    }

    public record Motion(
            double from,
            double to,
            Point start,
            Point wanted,
            Point accepted,
            double wantedYaw,
            double yaw,
            Point velocity,
            String footing,
            String support)
            implements Detail {}

    /** One named joint, socket, anchor or surface per row. */
    public record Pose(String name, List<Point> points, double weight) implements Detail {
        public Pose {
            points = List.copyOf(points);
        }
    }

    public record Sweep(
            String hand,
            String surface,
            List<Point> edge,
            double radius,
            Optional<Box> box,
            OptionalDouble history,
            OptionalDouble gap,
            OptionalDouble solid,
            OptionalDouble contact,
            Optional<Point> point,
            Optional<Point> normal)
            implements Detail {
        public Sweep {
            edge = List.copyOf(edge);
        }
    }

    public record Result(
            String defense,
            double healthBefore,
            double healthAfter,
            double absorptionBefore,
            double absorptionAfter,
            double staggerBefore,
            double staggerAfter,
            boolean interrupt,
            Point impulse,
            double speed,
            String reaction,
            Optional<String> cue)
            implements Detail {}

    public record Payment(String resource, double amount, Optional<String> hand)
            implements Detail {}

    public record Correction(Point feet, double yaw, double phase, long base) implements Detail {}
}
