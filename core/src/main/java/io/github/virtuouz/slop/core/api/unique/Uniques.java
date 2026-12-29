package io.github.virtuouz.slop.core.api.unique;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.impl.unique.UniqueDrops;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/** Each gear mod keeps its own recipe and saved item. A source needs to know neither. */
public final class Uniques {
    private Uniques() {}

    @FunctionalInterface
    public interface Maker {
        Optional<ItemStack> make(
                ResourceLocation id, HolderLookup.Provider registries, RandomSource random);
    }

    /** Register at startup. The registry must be known on both sides for ability slots. */
    public static <T> void register(
            ResourceKey<Registry<Loaded<T>>> registry, Function<T, Unique> fields, Maker maker) {
        UniqueDrops.register(registry, fields, maker);
        Abilities.own(
                Abilities.NAMED,
                (registries, stack) ->
                        Gear.identity(stack)
                                .named()
                                .flatMap(id -> Loaded.get(registries, registry, id))
                                .map(fields)
                                .flatMap(Unique::ability)
                                .map(List::of)
                                .orElse(List.of()));
    }

    /** A boss with a single reward slot. Empty leaves its ordinary reward in place. */
    public static Optional<ItemStack> boss(
            ServerLevel level, ResourceLocation id, RandomSource random) {
        return UniqueDrops.draw(level, Unique.Kind.BOSS, id, random).findFirst();
    }

    /** The model and foil travel with the stack, including through a save. */
    public static void look(ItemStack stack, Unique unique, int step) {
        if (step < 0 || step >= unique.looks().size()) return;
        Unique.Look look = unique.looks().get(step);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(look.model()));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, look.glint());
    }
}
