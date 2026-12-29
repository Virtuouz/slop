package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Presses a bench's button as its screen does: with what it saw would break. */
final class BenchPresses {
    private BenchPresses() {}

    /** Fits this handle. */
    static boolean swap(BenchMenu menu, ResourceLocation part) {
        return press(menu, Workbench.HANDLE_TAB, part.toString());
    }

    /**
     * Fits this handle as a bench does, without one.
     *
     * @return why not, if refused. Then nothing changed
     */
    static Optional<Component> swap(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ItemStack payment,
            ResourceLocation part) {
        BenchView view =
                new BenchView(registries, weapon.copy(), payment.copy(), ItemStack.EMPTY, false);
        return switch (Rework.offer(view, part.toString())) {
            case BenchOffer.Refused refused -> Optional.of(refused.why());
            case BenchOffer.Change change -> {
                if (!change.result().is(weapon.getItem())) {
                    throw new IllegalStateException("Became " + change.result());
                }
                weapon.applyComponents(change.result().getComponentsPatch());
                payment.shrink(change.materials());
                yield Optional.empty();
            }
        };
    }

    /** Sets the gem that lies in the bench. */
    static boolean set(BenchMenu menu, int slot) {
        return press(menu, Workbench.GEM_TAB, Integer.toString(slot));
    }

    private static boolean press(BenchMenu menu, ResourceLocation tab, String row) {
        BenchOffer offer = BenchTabs.all().get(tab).offer(menu.view(), row);
        return menu.rework(
                tab,
                row,
                offer instanceof BenchOffer.Change change ? change.breaks() : Optional.empty());
    }
}
