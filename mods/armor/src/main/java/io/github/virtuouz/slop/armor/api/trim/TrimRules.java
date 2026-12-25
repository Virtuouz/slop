package io.github.virtuouz.slop.armor.api.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.impl.gear.TypeRegistry;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The kinds of rules a trim pattern's file can name. */
public final class TrimRules {
    private static final TypeRegistry<TrimRule> TYPES = new TypeRegistry<>("rule", TrimRule::type);

    private TrimRules() {}

    /**
     * Call once, while the mod starts.
     *
     * @param codec reads the fields next to {@code type}
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends TrimRule> codec) {
        TYPES.register(id, codec);
    }

    public static Codec<TrimRule> codec() {
        return TYPES.codec();
    }

    /** A number for each step. */
    public static Codec<List<Double>> steps(String name, double min, double max) {
        return DataCodecs.number(name, min, max).listOf(TrimRule.STEPS, TrimRule.STEPS);
    }
}
