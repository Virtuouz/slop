package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/** A bow the combat engine can animate, interrupt and charge for holding. */
public interface DrawnBow {
    /** Distances on the picture as fractions of its width. The grip is the origin of the draw. */
    record Shape(float gripX, float brace, float travel, float nockHeight) {
        public float string(float pull) {
            return brace + travel * pull;
        }
    }

    Shape shape(ItemStack stack);

    int drawTicks(ItemStack stack, HolderLookup.Provider registries);

    /** Lift first. Both fists and the model use the same amount of bend. */
    static float pull(float ticks, int full) {
        float t = Math.clamp((ticks - 4) / (full - 4), 0, 1);
        return t * t * (3 - 2 * t);
    }

    default int shakeAfter(int full) {
        return full + 20;
    }
}
