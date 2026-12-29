package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

/** Lets a file count only while the new metals may take the place of iron and gold. */
public record MetalRecipes() implements ResourceCondition {
    private static final ResourceConditionType<MetalRecipes> TYPE =
            ResourceConditionType.create(
                    SlopMetals.id("metal_recipes"), MapCodec.unit(new MetalRecipes()));

    public static void register() {
        ResourceConditions.register(TYPE);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(@Nullable HolderLookup.Provider registries) {
        return SlopMetals.CONFIG.get().metalRecipes();
    }
}
