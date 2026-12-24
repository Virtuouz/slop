package io.github.virtuouz.slop.bosses.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.scene.SceneCondition;
import io.github.virtuouz.slop.bosses.scene.StepContext;
import net.minecraft.resources.ResourceLocation;

/** A living player is within the radius of the origin. */
public record PlayerNear(double radius) implements SceneCondition {
    static final ResourceLocation TYPE = SlopBosses.id("player_near");
    static final MapCodec<PlayerNear> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.doubleRange(0, 1024)
                                            .fieldOf("radius")
                                            .forGetter(PlayerNear::radius))
                            .apply(i, PlayerNear::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean met(StepContext context) {
        return context.level().players().stream()
                .anyMatch(player ->
                        player.isAlive()
                                && !player.isSpectator()
                                && player.position().distanceTo(context.origin()) <= radius);
    }
}
