package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.SlopCore;
import net.minecraft.resources.ResourceLocation;

/**
 * What a material is like. The same families go for weapons and armor, so that metal, bone and
 * arcane mean the same on both. Which materials there are and what a family does is up to each mod;
 * packs may name families of their own.
 */
public final class MaterialFamily {
    public static final ResourceLocation METAL = id("metal");
    public static final ResourceLocation BONE = id("bone");
    public static final ResourceLocation ARCANE = id("arcane");

    /** What a material's file says: {@code "family": "slop_core:bone"}. Without it, it is metal. */
    public static final MapCodec<ResourceLocation> FIELD =
            ResourceLocation.CODEC.optionalFieldOf("family", METAL);

    private MaterialFamily() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, name);
    }
}
