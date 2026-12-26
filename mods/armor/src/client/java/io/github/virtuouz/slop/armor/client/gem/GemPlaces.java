package io.github.virtuouz.slop.armor.client.gem;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** For armor with a model of its own: where its gems sit instead of the usual places. */
public final class GemPlaces {
    private static final List<Chooser> CHOOSERS = new ArrayList<>();

    private GemPlaces() {}

    @FunctionalInterface
    public interface Chooser {
        /**
         * Asked in every frame for every gem in sight.
         *
         * @param place 0 for the first gem, 1 for the second
         * @return null for armor that isn't yours
         */
        GemPlace choose(ItemStack stack, EquipmentSlot slot, int place);
    }

    /** Call while the game starts. The first that answers counts. */
    public static void register(Chooser chooser) {
        CHOOSERS.add(chooser);
    }

    static GemPlace of(ItemStack stack, EquipmentSlot slot, int place, GemPlace usual) {
        for (Chooser chooser : CHOOSERS) {
            GemPlace chosen = chooser.choose(stack, slot, place);
            if (chosen != null) {
                return chosen;
            }
        }
        return usual;
    }
}
