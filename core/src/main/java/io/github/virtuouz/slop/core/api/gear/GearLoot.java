package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.impl.gear.GearLootFunction;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Rolled gear in loot tables. */
public final class GearLoot {
    private GearLoot() {}

    /**
     * Registers a loot function of this ID for loot tables: {@code tiers} as {@code [lowest,
     * highest]}, and optionally {@code type} (an ID, or {@code any}) and {@code named}. It replaces
     * the entry's item with what the roller makes, or with nothing.
     */
    public static void register(ResourceLocation id, Roller roller) {
        GearLootFunction.register(id, roller);
    }

    @FunctionalInterface
    public interface Roller {
        Optional<ItemStack> roll(LootRequest request, ServerLevel level, RandomSource random);
    }
}
