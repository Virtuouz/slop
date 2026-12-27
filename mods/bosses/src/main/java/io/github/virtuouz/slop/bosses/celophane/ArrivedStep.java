package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Her arrival is over: she can be hurt, and the fight begins. */
record ArrivedStep(String target) implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("celophane_arrived");
    static final MapCodec<ArrivedStep> CODEC =
            Codec.STRING.fieldOf("target").xmap(ArrivedStep::new, ArrivedStep::target);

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
        if (!(context.placed(target).orElse(null) instanceof Boss boss)) {
            return context.gone(target) || context.skipping();
        }
        boss.finishArrival();
        CelophaneArrival.arrived(context.level(), context.run(), boss);
        return true;
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.contains(target)
                ? Optional.empty()
                : Optional.of("no earlier step places \"" + target + "\"");
    }
}
