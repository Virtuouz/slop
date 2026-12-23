package io.github.virtuouz.slop.core.api.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;

public final class Settings {
    private Settings() {}

    /**
     * One setting in a config codec. A missing setting uses the default, a wrong value is an error,
     * and the setting is always written so players can see it in the file.
     */
    public static <A> MapCodec<A> setting(String name, Codec<A> codec, A defaultValue) {
        return codec.optionalFieldOf(name).xmap(value -> value.orElse(defaultValue), Optional::of);
    }
}
