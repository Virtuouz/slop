package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.impl.gear.GearLootFunction;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Rolled gear in loot tables. */
public final class GearLoot {
    private GearLoot() {}

    /**
     * Registers a loot function of this ID for loot tables: with the optional fields {@code score}
     * as {@code [least, most]}, {@code type} (an ID, or {@code any}) and {@code named}. It replaces
     * the entry's item with what the roller makes, or with nothing. {@code source} says as what the
     * item counts, such as {@code boss}; without it that is a killed mob, or a chest. Without a
     * score it is the usual one there.
     */
    public static void register(ResourceLocation id, Roller roller) {
        GearLootFunction.register(id, roller, Optional.empty());
    }

    /**
     * The same, and the function also takes an optional {@code size}, a text it puts on the item as
     * this component.
     */
    public static void register(
            ResourceLocation id, Roller roller, DataComponentType<String> size) {
        GearLootFunction.register(id, roller, Optional.of(size));
    }

    @FunctionalInterface
    public interface Roller {
        Optional<ItemStack> roll(LootRequest request, ServerLevel level, RandomSource random);
    }
}
