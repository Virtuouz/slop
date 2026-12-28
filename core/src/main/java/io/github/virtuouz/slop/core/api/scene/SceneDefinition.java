package io.github.virtuouz.slop.core.api.scene;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.util.StringRepresentable;

/**
 * A scene, as its file {@code data/<namespace>/slop_scene/<name>.json} says it. See SCENES.md.
 *
 * @param radius who is this near the origin sees it
 * @param area another scene this near wants the same place
 * @param ifBusy what to do when it wants to start where another plays
 * @param whenEmpty what to do while no living player is within the radius
 * @param whenRemoved what to do when something it placed dies or is removed
 * @param restart what to do after a restart of the server
 * @param seconds how long it lasts, if longer than its steps
 */
public record SceneDefinition(
        double radius,
        double area,
        IfBusy ifBusy,
        WhenEmpty whenEmpty,
        WhenRemoved whenRemoved,
        Restart restart,
        Optional<Double> seconds,
        List<SceneTrigger> triggers,
        List<Timed> steps) {

    /**
     * @param seconds when, from the start
     * @param safe after a restart the clock may go back to here
     */
    public record Timed(double seconds, boolean safe, SceneStep step) {
        static final Codec<Timed> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(0, 3600)
                                                .fieldOf("at")
                                                .forGetter(Timed::seconds),
                                        Codec.BOOL
                                                .optionalFieldOf("safe", false)
                                                .forGetter(Timed::safe),
                                        SceneSteps.TYPES.codec().forGetter(Timed::step))
                                .apply(i, Timed::new));

        /** When, in ticks. */
        public int at() {
            return ticks(seconds);
        }
    }

    public enum IfBusy implements StringRepresentable {
        REFUSE,
        REPLACE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum WhenEmpty implements StringRepresentable {
        PAUSE,
        CONTINUE,
        END;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum WhenRemoved implements StringRepresentable {
        END,
        CONTINUE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Restart implements StringRepresentable {
        RESUME,
        END;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static final double MAX_RADIUS = 1024;

    public static final Codec<SceneDefinition> CODEC =
            RecordCodecBuilder.<SceneDefinition>create(i ->
                            i.group(
                                            Codec.doubleRange(1, MAX_RADIUS)
                                                    .optionalFieldOf("radius", 128.0)
                                                    .forGetter(SceneDefinition::radius),
                                            Codec.doubleRange(0, 1024)
                                                    .optionalFieldOf("area", 64.0)
                                                    .forGetter(SceneDefinition::area),
                                            StringRepresentable.fromEnum(IfBusy::values)
                                                    .optionalFieldOf("if_busy", IfBusy.REFUSE)
                                                    .forGetter(SceneDefinition::ifBusy),
                                            StringRepresentable.fromEnum(WhenEmpty::values)
                                                    .optionalFieldOf("when_empty", WhenEmpty.PAUSE)
                                                    .forGetter(SceneDefinition::whenEmpty),
                                            StringRepresentable.fromEnum(WhenRemoved::values)
                                                    .optionalFieldOf(
                                                            "when_removed", WhenRemoved.END)
                                                    .forGetter(SceneDefinition::whenRemoved),
                                            StringRepresentable.fromEnum(Restart::values)
                                                    .optionalFieldOf("restart", Restart.RESUME)
                                                    .forGetter(SceneDefinition::restart),
                                            Codec.doubleRange(0, 3600)
                                                    .optionalFieldOf("length")
                                                    .forGetter(SceneDefinition::seconds),
                                            SceneTriggers.TYPES
                                                    .codec()
                                                    .codec()
                                                    .listOf()
                                                    .optionalFieldOf("triggers", List.of())
                                                    .forGetter(SceneDefinition::triggers),
                                            Timed.CODEC
                                                    .listOf()
                                                    .fieldOf("steps")
                                                    .forGetter(SceneDefinition::steps))
                                    .apply(i, SceneDefinition::new))
                    .validate(SceneDefinition::check);

    public SceneDefinition {
        // Kept in the order they happen; steps of the same moment as the file has them.
        steps = steps.stream().sorted(Comparator.comparingDouble(Timed::seconds)).toList();
    }

    public static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** How long it lasts, in ticks, not counting what it waits. */
    public int length() {
        int last = seconds.map(SceneDefinition::ticks).orElse(0);
        for (Timed timed : steps) {
            last = Math.max(last, timed.at() + timed.step().duration());
        }
        return last;
    }

    private static DataResult<SceneDefinition> check(SceneDefinition scene) {
        if (scene.steps.isEmpty()) {
            return DataResult.error(() -> "a scene needs at least one step that can be read");
        }
        Set<String> placed = new HashSet<>();
        for (Timed timed : scene.steps) {
            Optional<String> problem = timed.step().problem(placed);
            if (problem.isPresent()) {
                return DataResult.error(() ->
                        "step "
                                + timed.step().type()
                                + " at "
                                + timed.seconds()
                                + ": "
                                + problem.get());
            }
        }
        return DataResult.success(scene);
    }
}
