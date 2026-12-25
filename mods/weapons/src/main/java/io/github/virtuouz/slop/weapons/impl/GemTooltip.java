package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
        for (GemSocket socket : sockets) {
            MutableComponent name = GemItem.name(socket.id());
            socket.asleep().ifPresent(reason -> name.append(" - ").append(reason));
            boolean awake = socket.asleep().isEmpty();
            lines.add(
                    awake
                            ? name.withStyle(
                                    style -> style.withColor(socket.data().orElseThrow().color()))
                            : name.withStyle(ChatFormatting.GRAY));
            socket.data()
                    .ifPresent(gem ->
                            gem.behavior()
                                    .describe()
                                    .forEach(line ->
                                            Details.add(
                                                    lines,
                                                    Component.literal(" ")
                                                            .append(line)
                                                            .withStyle(
                                                                    awake
                                                                            ? ChatFormatting.GRAY
                                                                            : ChatFormatting
                                                                                    .DARK_GRAY))));
        }
        int free =
                Gems.slots(registries, stack, settings.gemsPerWeapon())
                        - Weapons.data(stack).gems().size();
        for (int i = 0; i < free; i++) {
            lines.add(
                    Component.translatable("tooltip.slop_weapons.empty_slot")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
