package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Which materials a cut or a lining usually comes with in loot: {@code "materials":
 * {"slop_core:bone": 10}}. One that isn't named is an odd pair and rare. Without any names, all are
 * alike. A bench doesn't ask.
 */
final class Usual {
    static final MapCodec<Map<ResourceLocation, Integer>> FIELD =
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(0, 1000))
                    .optionalFieldOf("materials", Map.of());

    private static final int ODD = 1;
    // So that many of them still add up to an int.
    private static final int MOST = 1_000_000;

    private Usual() {}

    static int weight(int found, Map<ResourceLocation, Integer> usual, ResourceLocation material) {
        long with = (long) found * usual.getOrDefault(material, ODD);
        return (int) Math.min(MOST, with);
    }
}
