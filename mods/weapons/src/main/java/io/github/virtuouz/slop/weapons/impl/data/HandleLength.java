package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;

/**
 * How long handles are: {@code data/<pack>/slop_weapons/handle_length/<name>.json}. With a head's
 * class it makes a kind of weapon.
 *
 * @param twoHanded whether kinds with such a handle take both hands, unless they say otherwise
 */
public record HandleLength(boolean twoHanded) {
    static final Codec<HandleLength> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.BOOL
                                                    .fieldOf("two_handed")
                                                    .forGetter(HandleLength::twoHanded))
                                    .apply(i, HandleLength::new)),
                    "two_handed");
}
