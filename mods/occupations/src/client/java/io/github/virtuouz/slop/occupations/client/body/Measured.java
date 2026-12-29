package io.github.virtuouz.slop.occupations.client.body;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Remembers how deep each kind of armor is, so that none is measured twice. It is made anew with
 * the resources, as those may change how armor looks.
 */
final class Measured {
    private static final int KEEP = 512;

    /** A stack as a key: wear changes nothing about its shape. */
    private record Kind(ItemStack stack) {
        private static Kind of(ItemStack stack) {
            ItemStack plain = stack.copyWithCount(1);
            plain.remove(DataComponents.DAMAGE);
            return new Kind(plain);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Kind kind
                    && ItemStack.isSameItemSameComponents(stack, kind.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    // By the stack itself, as this is asked for every frame.
    private final Map<ItemStack, Fit> byStack = new WeakHashMap<>();
    private final Map<Kind, Fit> byKind = new HashMap<>();

    Fit of(ItemStack stack, Function<ItemStack, Fit> measure) {
        Fit known = byStack.get(stack);
        if (known != null) {
            return known;
        }
        if (byKind.size() >= KEEP) {
            byKind.clear();
        }
        Fit fit = byKind.computeIfAbsent(Kind.of(stack), kind -> measure.apply(kind.stack()));
        byStack.put(stack, fit);
        return fit;
    }
}
