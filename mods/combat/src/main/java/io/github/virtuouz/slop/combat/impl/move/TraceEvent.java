package io.github.virtuouz.slop.combat.impl.move;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One observation of an event. No recorder, wire format or references to live entities. */
public record TraceEvent(Id id, Sample sample, String reason, Detail detail) {
    public enum View {
        SERVER,
        OWNER,
        REMOTE,
        FILM
    }

    public enum Kind {
        CHOICE,
        MILESTONE,
        KEY,
        SEND,
        RECEIVE,
        QUEUE,
        DISPATCH,
        DISPOSITION,
        ACK,
        SKIP,
        HOLD,
        ENTRY,
        YIELD,
        END,
        CANCEL,
        GUARD,
        ROLL,
        GRANT,
        EXPIRE,
        TRAVEL,
        FOOTING,
        POSE,
        ACTIVE,
        SWEEP,
        SOLID,
        GROUND,
        CONTACT,
        MISS,
        DEFENSE,
        RESULT,
        COST,
        REWARD,
        IMPULSE,
        CUE,
        SNAPSHOT,
        CORRECTION,
        FRAME,
        GAP
    }

    public record Actor(UUID uuid, long life) {}

    public record Visit(Actor actor, long generation, long action, long visit) {}

    /** Keep the actual part even when several parts share one victim. */
    public record Id(
            Visit visit,
            String blow,
            Optional<Actor> victim,
            Optional<Actor> part,
            Kind kind,
            long occurrence) {}

    /**
     * Source clocks stay separate. Sequence joins a prediction to its authoritative disposition.
     */
    public record Sample(
            UUID take,
            View view,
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
            ResourceLocation graph,
            String node,
            String entry,
            int way,
            int steering,
            double start,
            double speed,
            boolean mirror,
            double mainLength,
            double offLength,
            List<Vec3> corners,
            String guard,
            String flight,
            Optional<Vec3> lock)
            implements Detail {
        public State {
            corners = List.copyOf(corners);
        }
    }

    public record Motion(
            double from,
            double to,
            Vec3 start,
            Vec3 wanted,
            Vec3 accepted,
            double wantedYaw,
            double yaw,
            Vec3 velocity,
            String footing,
            String support)
            implements Detail {}

    /** One named joint, socket, anchor or surface per row. */
    public record Pose(String name, List<Vec3> points, double weight) implements Detail {
        public Pose {
            points = List.copyOf(points);
        }
    }

    public record Sweep(
            Graph.Side hand,
            String surface,
            List<Vec3> edge,
            double radius,
            Optional<AABB> box,
            OptionalDouble history,
            OptionalDouble gap,
            OptionalDouble solid,
            OptionalDouble contact,
            Optional<Vec3> point,
            Optional<Vec3> normal)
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
            Vec3 impulse,
            double speed,
            String reaction,
            Optional<ResourceLocation> cue)
            implements Detail {}

    public record Payment(String resource, double amount, Optional<Graph.Side> hand)
            implements Detail {}

    public record Correction(Vec3 feet, double yaw, double phase, long base) implements Detail {}
}
