package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/** An effect as an item keeps it: what was rolled, never what that comes to. */
public record RolledEffect(ResourceLocation id, double share) {
    public static final Codec<RolledEffect> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("id")
                                            .forGetter(RolledEffect::id),
                                    number("share").fieldOf("share").forGetter(RolledEffect::share))
                            .apply(i, RolledEffect::new));

    // Here and not in DataCodecs: saved items quote this message.
    private static Codec<Double> number(String name) {
        return Codec.DOUBLE.validate(value ->
                value >= 0 && value <= 1
                        ? DataResult.success(value)
                        : DataResult.error(() -> name + ": must be from 0 to 1, but is " + value));
    }
}
