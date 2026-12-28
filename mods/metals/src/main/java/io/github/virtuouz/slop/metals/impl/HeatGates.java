package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

/**
 * Lets a file count only while metals need the right furnace. As the recipes themselves differ,
 * hoppers, recipe books and the furnaces of other mods need no rule of their own.
 */
record HeatGates() implements ResourceCondition {
    private static final ResourceConditionType<HeatGates> TYPE =
            ResourceConditionType.create(
                    SlopMetals.id("heat_gates"), MapCodec.unit(new HeatGates()));

    static void register() {
        ResourceConditions.register(TYPE);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(@Nullable HolderLookup.Provider registries) {
        return SlopMetals.CONFIG.get().heatGates();
    }
}
