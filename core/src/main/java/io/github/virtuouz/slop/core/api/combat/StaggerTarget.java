package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.world.entity.Mob;

/** A kind of mob with a stagger bar. */
public interface StaggerTarget {
    /** Points needed to fill the bar, or 0 while it can't be filled. */
    double capacity(Mob mob);

    /** The bar is full. */
    void onFull(Mob mob);
}
