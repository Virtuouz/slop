package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Presses a bench's button as its screen does: with what it saw would break. */
final class BenchPresses {
    private BenchPresses() {}

    /** Swaps in this blade or handle. */
    static boolean swap(BenchMenu menu, ResourceLocation part) {
        boolean blade =
                WeaponRegistries.get(menu.view().registries(), WeaponRegistries.PARTS, part)
                        .filter(found -> found.slot() == Part.Slot.BLADE)
                        .isPresent();
        return press(menu, blade ? Workbench.BLADE_TAB : Workbench.HANDLE_TAB, part.toString());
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
