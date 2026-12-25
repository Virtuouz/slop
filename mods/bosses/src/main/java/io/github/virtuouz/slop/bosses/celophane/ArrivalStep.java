package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.scene.EndReason;
import io.github.virtuouz.slop.bosses.scene.SceneStep;
import io.github.virtuouz.slop.bosses.scene.StepContext;
import net.minecraft.resources.ResourceLocation;

/** The first step of her scenes: it is told how the scene ended, however far it got. */
record ArrivalStep() implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("celophane_arrival");
    static final MapCodec<ArrivalStep> CODEC = MapCodec.unit(new ArrivalStep());

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean run(StepContext context) {
        return true;
    }

    @Override
    public void ended(StepContext context, EndReason reason) {
        CelophaneArrival.ended(context.level(), context.run(), reason);
    }
}
