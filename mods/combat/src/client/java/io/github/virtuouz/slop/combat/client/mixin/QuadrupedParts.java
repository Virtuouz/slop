package io.github.virtuouz.slop.combat.client.mixin;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(QuadrupedModel.class)
public interface QuadrupedParts {
    @Accessor("head")
    ModelPart slop_combat$head();

    @Accessor("body")
    ModelPart slop_combat$body();
}
