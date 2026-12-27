package io.github.virtuouz.slop.bosses.lives;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.SceneSteps;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The boss whose life ended begins its next one, and can't be hurt until the scene is over. In a
 * scene played by hand nothing comes.
 *
 * @param name what later steps call it
 * @param offset from the scene's origin, which is where its body fell
 */
public record NextLifeStep(String name, Vec3 offset) implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("next_life");
    static final MapCodec<NextLifeStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.STRING.fieldOf("name").forGetter(NextLifeStep::name),
                                    Vec3.CODEC
                                            .optionalFieldOf("offset", Vec3.ZERO)
                                            .forGetter(NextLifeStep::offset))
                            .apply(i, NextLifeStep::new));

    public static void register() {
        SceneSteps.register(TYPE, CODEC);
    }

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
        BetweenLives lives = BetweenLives.of(context.level());
        if (!lives.awaits(context.run())) {
            return true;
        }
        Boss boss = lives.rise(context.run(), context.origin().add(offset));
        if (boss == null) {
            return false;
        }
        // What becomes of it is for the fight, not for the scene.
        context.place(name, boss, StepContext.Keep.ALWAYS);
        return true;
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.add(name)
                ? Optional.empty()
                : Optional.of("the name \"" + name + "\" is used twice");
    }
}
