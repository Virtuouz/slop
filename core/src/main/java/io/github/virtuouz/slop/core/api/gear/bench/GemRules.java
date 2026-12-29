package io.github.virtuouz.slop.core.api.gear.bench;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Which gem goes where, the same for all gear. A gem costs nothing but itself. */
public final class GemRules {
    private GemRules() {}

    /**
     * Why this gem can't go into this slot.
     *
     * @param set the gems that are in the item, in order
     * @param slots how many gem slots it has
     * @param kind what the item is
     * @param gem any mod's gem item: which gear it is for stands in its gem's file
     */
    public static Optional<Component> refusal(
            HolderLookup.Provider registries,
            List<ResourceLocation> set,
            int slots,
            GearSlot kind,
            ItemStack gem,
            int slot) {
        if (slots == 0) {
            return refuse("no_gem_slot");
        }
        if (slot < 0 || slot >= slots) {
            return refuse("no_slot");
        }
        Optional<ResourceLocation> id = Gear.gemOf(gem);
        if (id.isEmpty()) {
            return refuse("missing");
        }
        Optional<GemData> data = Gear.gem(registries, id.get());
        if (data.isEmpty()) {
            return refuse("unknown");
        }
        if (!data.get().slots().contains(kind)) {
            return refuse(
                    switch (kind) {
                        case WEAPON -> "wrong_slot";
                        case RANGED, MAGIC -> "wrong_slot.kind";
                        default -> "wrong_slot.armor";
                    });
        }
        return set.contains(id.get()) ? refuse("twice") : Optional.empty();
    }

    /**
     * The gems once this one is set. One that was in the slot is gone.
     *
     * @param slot one that holds no gem fills the next free one
     */
    public static List<ResourceLocation> set(
            List<ResourceLocation> before, ResourceLocation gem, int slot) {
        List<ResourceLocation> gems = new ArrayList<>(before);
        if (slot < gems.size()) {
            gems.set(slot, gem);
        } else {
            gems.add(gem);
        }
        return gems;
    }

    static Component line(String key, Object... values) {
        // The prefix is history, as for all of gear.
        return Component.translatable("workbench.slop_weapons." + key, values);
    }

    private static Optional<Component> refuse(String why) {
        return Optional.of(line("gem." + why));
    }
}
