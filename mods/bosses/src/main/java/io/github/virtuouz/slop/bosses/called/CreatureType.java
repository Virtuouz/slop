package io.github.virtuouz.slop.bosses.called;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * A creature as its file describes it, {@code data/<namespace>/boss_creature/<name>.json}.
 *
 * @param rim the color of its outline
 * @param givesUpSeconds it is gone after so long without having done anything to anyone; 0 for
 *     never
 */
public record CreatureType(
        ResourceLocation id,
        double health,
        float width,
        float height,
        int rim,
        double givesUpSeconds,
        Move moves,
        Act does) {

    /** Written as in "#ff7a30". */
    static final Codec<Integer> COLOR =
            Codec.STRING.comapFlatMap(
                    text ->
                            text.matches("#[0-9a-fA-F]{6}")
                                    ? DataResult.success(Integer.parseInt(text.substring(1), 16))
                                    : DataResult.error(
                                            () -> "a color is written as #ff7a30, not " + text),
                    color -> "#%06x".formatted(color));

    // A larger one would be missed by blows and arrows: the game looks for entities only 2 blocks
    // from their middle.
    static final Codec<Float> SIZE = Codec.floatRange(0.1F, 4);

    static Codec<CreatureType> codec(ResourceLocation id) {
        Codec<CreatureType> codec =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        DataCodecs.number("health", 0.5, 1024)
                                                .fieldOf("health")
                                                .forGetter(CreatureType::health),
                                        SIZE.fieldOf("width").forGetter(CreatureType::width),
                                        SIZE.fieldOf("height").forGetter(CreatureType::height),
                                        COLOR.fieldOf("rim").forGetter(CreatureType::rim),
                                        DataCodecs.number("gives_up_seconds", 0, 3600)
                                                .fieldOf("gives_up_seconds")
                                                .forGetter(CreatureType::givesUpSeconds),
                                        Moves.CODEC.fieldOf("moves").forGetter(CreatureType::moves),
                                        Acts.CODEC.fieldOf("does").forGetter(CreatureType::does))
                                .apply(
                                        i,
                                        (health, width, height, rim, givesUp, moves, does) ->
                                                new CreatureType(
                                                        id, health, width, height, rim, givesUp,
                                                        moves, does)));
        return DataCodecs.strict(
                codec, "health", "width", "height", "rim", "gives_up_seconds", "moves", "does");
    }
}
