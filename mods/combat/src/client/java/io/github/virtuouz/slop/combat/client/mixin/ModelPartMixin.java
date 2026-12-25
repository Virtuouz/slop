package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a part bend. The second skin layer and armor copy their part, and bend with it. */
@Mixin(ModelPart.class)
abstract class ModelPartMixin implements Bending.Part {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Unique private Bend slop_combat$bend = Bend.NONE;

    @Override
    public Bend slop_combat$bend() {
        return slop_combat$bend;
    }

    @Override
    public void slop_combat$bend(Bend bend) {
        slop_combat$bend = bend;
    }

    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void slop_combat$copy(ModelPart from, CallbackInfo info) {
        slop_combat$bend = Bending.of(from);
    }

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void slop_combat$draw(
            PoseStack.Pose pose,
            VertexConsumer out,
            int light,
            int overlay,
            int color,
            CallbackInfo info) {
        if (slop_combat$bend == Bend.NONE || slop_combat$bend.straight()) {
            return;
        }
        for (ModelPart.Cube cube : cubes) {
            ModelPart.Polygon[] sides = ((CubeAccessor) cube).slop_combat$sides();
            Bending.draw(sides, slop_combat$bend, pose, out, light, overlay, color);
        }
        info.cancel();
    }
}
