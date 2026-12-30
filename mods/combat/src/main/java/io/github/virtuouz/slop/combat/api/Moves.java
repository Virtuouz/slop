package io.github.virtuouz.slop.combat.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The moves that a weapon or a pair does instead of its swings, written as {@code moves} in data.
 * Each is the ID of a file in {@code slop_combat/graph}.
 *
 * @param light what a tap begins
 * @param heavy what holding the key begins, if anything
 * @param guard optional version 2 graph for perfect block replies
 */
public record Moves(
        ResourceLocation light,
        Optional<ResourceLocation> heavy,
        Optional<ResourceLocation> guard) {
    public Moves(ResourceLocation light, Optional<ResourceLocation> heavy) {
        this(light, heavy, Optional.empty());
    }

    public static final Codec<Moves> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Moves>mapCodec(i ->
                                    i.group(
                                                    DataCodecs.named(
                                                                    "light", ResourceLocation.CODEC)
                                                            .fieldOf("light")
                                                            .forGetter(Moves::light),
                                                    DataCodecs.named(
                                                                    "heavy", ResourceLocation.CODEC)
                                                            .optionalFieldOf("heavy")
                                                            .forGetter(Moves::heavy),
                                                    DataCodecs.named(
                                                                    "guard", ResourceLocation.CODEC)
                                                            .optionalFieldOf("guard")
                                                            .forGetter(Moves::guard))
                                            .apply(i, Moves::new)))
                    .codec();
}
