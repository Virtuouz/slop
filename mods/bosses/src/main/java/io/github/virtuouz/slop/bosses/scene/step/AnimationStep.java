package io.github.virtuouz.slop.bosses.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.scene.EndReason;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * Has a boss play an animation.
 *
 * @param target the name of what an earlier step placed; without it, the boss nearest the origin
 * @param seconds how long it plays; a loop plays until the scene is over or another replaces it
 */
public record AnimationStep(String animation, Optional<String> target, double seconds, boolean loop)
        implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("animation");
    static final MapCodec<AnimationStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.STRING
                                            .fieldOf("animation")
                                            .forGetter(AnimationStep::animation),
                                    Codec.STRING
                                            .optionalFieldOf("target")
                                            .forGetter(AnimationStep::target),
                                    Codec.doubleRange(0, 3600)
                                            .optionalFieldOf("seconds", 1.0)
                                            .forGetter(AnimationStep::seconds),
                                    Codec.BOOL
                                            .optionalFieldOf("loop", false)
                                            .forGetter(AnimationStep::loop))
                            .apply(i, AnimationStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return SceneDefinition.ticks(seconds);
    }

    @Override
    public boolean run(StepContext context) {
        boss(context)
                .ifPresent(boss -> {
                    if (loop) {
                        boss.loop(animation);
                    } else if (context.late() < duration()) {
                        boss.loop("");
                        boss.play(animation, duration() - context.late());
                    }
                });
        return true;
    }

    @Override
    public void ended(StepContext context, EndReason reason) {
        if (loop) {
            boss(context)
                    .filter(boss -> boss.loop().equals(animation))
                    .ifPresent(boss -> boss.loop(""));
        }
    }

    private Optional<Boss> boss(StepContext context) {
        if (target.isPresent()) {
            return context.placed(target.get())
                    .filter(Boss.class::isInstance)
                    .map(Boss.class::cast);
        }
        AABB around =
                AABB.ofSize(
                        context.origin(),
                        context.radius() * 2,
                        context.radius() * 2,
                        context.radius() * 2);
        return context.level().getEntitiesOfClass(Boss.class, around, Boss::isAlive).stream()
                .min(
                        Comparator.comparingDouble(
                                boss -> boss.position().distanceTo(context.origin())));
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return target.filter(name -> !placed.contains(name))
                .map(name -> "no earlier step places \"" + name + "\"");
    }
}
