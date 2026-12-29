package io.github.virtuouz.slop.core.api.gear.bench;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * The benches at which gear is worked on. Every bench shows every tab that is for the item in it,
 * whichever mod either is from, so one mod's bench also takes the others' gear.
 *
 * <p>The core has no bench of its own. A mod registers a {@link BenchBlock}, a {@link #menu}, and
 * in the player's game a {@code BenchScreen} with its own background.
 */
public final class Benches {
    /** What no tab may ever change. Everything else stays unless the tab names it. */
    public static final List<DataComponentType<?>> KEPT =
            List.of(
                    DataComponents.CUSTOM_NAME,
                    DataComponents.LORE,
                    DataComponents.DAMAGE,
                    DataComponents.UNBREAKABLE,
                    DataComponents.REPAIR_COST,
                    DataComponents.ENCHANTMENTS,
                    DataComponents.STORED_ENCHANTMENTS,
                    DataComponents.TRIM);

    private static final Map<ResourceLocation, GemTab> GEMS = new TreeMap<>();

    private Benches() {}

    /**
     * Call once, while the mod starts.
     *
     * @throws IllegalStateException if the ID is taken
     * @throws IllegalArgumentException if the tab wants to change what is always kept
     */
    public static void register(ResourceLocation id, BenchTab tab) {
        BenchTabs.register(id, tab);
        if (tab instanceof GemTab gems) {
            GEMS.put(id, gems);
        }
    }

    /** For loot. Try each free slot once, keeping the piece within its score limit. */
    public static ItemStack fillGems(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            double chance,
            double ceiling) {
        if (chance <= 0 || GEMS.isEmpty()) {
            return stack;
        }
        for (GemTab tab : GEMS.values()) {
            BenchView view =
                    new BenchView(
                            registries, stack.copy(), ItemStack.EMPTY, ItemStack.EMPTY, false);
            var result =
                    Guard.get(
                            tab,
                            () ->
                                    tab.gems(view)
                                            .map(gems ->
                                                    tab.fill(view, gems, random, chance, ceiling)),
                            Optional.<ItemStack>empty());
            if (result.isPresent()) {
                ItemStack filled = result.get();
                return filled.is(stack.getItem())
                                && filled.getCount() == stack.getCount()
                                && !Gear.isSpecial(filled)
                                && KEPT.stream()
                                        .allMatch(type ->
                                                Objects.equals(stack.get(type), filled.get(type)))
                        ? filled
                        : stack;
            }
        }
        return stack;
    }

    /** A menu for one kind of bench, which its mod registers. */
    public static MenuType<BenchMenu> menu() {
        BenchTabs.Factory factory = new BenchTabs.Factory();
        MenuType<BenchMenu> type = new MenuType<>(factory, FeatureFlags.VANILLA_SET);
        // Only known now.
        factory.type(type);
        return type;
    }
}
