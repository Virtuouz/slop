package io.github.virtuouz.slop.metals.impl.anvil;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

/**
 * Lets a file count only while the anvil gates do: the recipes of the game's own diamond gear with
 * steel in them, and without it those the game has.
 */
record AnvilGates() implements ResourceCondition {
    private static final ResourceConditionType<AnvilGates> TYPE =
            ResourceConditionType.create(
                    SlopMetals.id("anvil_gates"), MapCodec.unit(new AnvilGates()));

    static void register() {
        ResourceConditions.register(TYPE);
    }

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean test(@Nullable HolderLookup.Provider registries) {
        return SlopMetals.CONFIG.get().anvilGates();
    }
}
