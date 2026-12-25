package io.github.virtuouz.slop.core.api.gear.bench;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** What choosing a row would do, or why it can't be done. */
public sealed interface BenchOffer {
    /** Nothing changes. */
    record Refused(Component why) implements BenchOffer {
        public Refused {
            Objects.requireNonNull(why);
        }
    }

    /**
     * @param result the changed copy of the item. Only what {@link BenchTab#changes} names differs
     * @param materials how many items it takes from the material slot
     * @param parts how many it takes from the part slot
     * @param breaks what is lost, such as the gem that was there. The server refuses if that isn't
     *     what the player saw
     * @param says what will happen, said before the button is pressed. Two lines fit on the screen,
     *     each of about 25 letters, so what is lost goes first; all of it is the button's tooltip
     * @param warning set if the player should think twice; it is added to that tooltip
     */
    record Change(
            ItemStack result,
            int materials,
            int parts,
            Optional<ResourceLocation> breaks,
            Component says,
            Optional<Component> warning)
            implements BenchOffer {
        // Said here, where it still counts as the tab's mistake.
        public Change {
            Objects.requireNonNull(result);
            Objects.requireNonNull(breaks);
            Objects.requireNonNull(says);
            Objects.requireNonNull(warning);
        }
    }
}
