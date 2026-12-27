package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.EndReason;
import io.github.virtuouz.slop.core.api.scene.SceneCondition;
import io.github.virtuouz.slop.core.api.scene.SceneConditions;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * Holds the clock until a condition is met, at most as long as the limit.
 *
 * @param limit seconds
 */
public record WaitStep(SceneCondition until, double limit, OnLimit onLimit) implements SceneStep {
    public enum OnLimit implements StringRepresentable {
        CONTINUE,
        END;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static final ResourceLocation TYPE = Scenes.id("wait");
    static final MapCodec<WaitStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    SceneConditions.codec()
                                            .codec()
                                            .fieldOf("until")
                                            .forGetter(WaitStep::until),
                                    Codec.doubleRange(0, 3600)
                                            .fieldOf("limit")
                                            .forGetter(WaitStep::limit),
                                    StringRepresentable.fromEnum(OnLimit::values)
                                            .optionalFieldOf("on_limit", OnLimit.CONTINUE)
                                            .forGetter(WaitStep::onLimit))
                            .apply(i, WaitStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean mayHold() {
        return true;
    }

    @Override
    public boolean run(StepContext context) {
        if (context.skipping() || until.met(context)) {
            return true;
        }
        if (context.held() < SceneDefinition.ticks(limit)) {
            return false;
        }
        if (onLimit == OnLimit.END) {
            context.end(EndReason.TIMED_OUT);
            return false;
        }
        return true;
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return until.problem(placed);
    }
}
