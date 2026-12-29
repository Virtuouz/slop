package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import io.github.virtuouz.slop.weapons.impl.gem.Seed;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A weapon's gems and free slots in its tooltip. */
public final class GemTooltip {
    private GemTooltip() {}

    /**
     * @param viewer whose hands decide which gems sleep, or null. A weapon they don't hold is shown
     *     as if it were the only one.
     */
    public static void add(
            List<Component> lines,
            ItemStack stack,
            HolderLookup.Provider registries,
            Player viewer) {
        if (Weapons.data(stack).gems().contains(Seed.ID)) {
            lines.add(
                    Component.translatable(
                                    "tooltip.slop_weapons.feeding",
                                    List.of("●○○", "●●○", "●●●").get(Seed.stage(registries, stack)),
                                    stack.getOrDefault(Seed.FED, 0),
                                    Seed.goal(registries))
                            .withStyle(net.minecraft.ChatFormatting.RED));
        }
        Network.Settings settings = Network.shown();
        List<ItemStack> places = List.of(stack);
        int place = 0;
        if (viewer != null) {
            List<ItemStack> held = Gems.places(viewer);
            for (int i = 0; i < held.size(); i++) {
                if (held.get(i) == stack) {
                    places = held;
                    place = i;
                }
            }
        }
        List<GemSocket> sockets =
                Gems.sockets(
                                registries,
                                places,
                                settings.gemsPerWeapon(),
                                settings.activeGems(),
                                viewer != null && DualWield.paired(viewer))
                        .get(place);
        int free =
                Gems.slots(registries, stack, settings.gemsPerWeapon())
                        - Weapons.data(stack).gems().size();
        GearTooltip.gems(lines, sockets, Math.max(0, free));
    }
}
