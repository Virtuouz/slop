package io.github.virtuouz.slop.weapons.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSystem.class)
public interface RenderSystemAccessor {
    /** The two directions that items are lit from right now. */
    @Accessor("shaderLightDirections")
    static Vector3f[] slop_weapons$lights() {
        throw new AssertionError();
    }
}
