package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;

/**
 * A class of blades and heads, such as straight blades: {@code
 * data/<pack>/slop_weapons/head_class/<name>.json}. With a handle's length it makes a kind of
 * weapon. The file has nothing in it yet; that it is there tells a class from a typo.
 */
public record HeadClass() {
    static final Codec<HeadClass> CODEC = DataCodecs.strict(MapCodec.unit(new HeadClass()).codec());
}
