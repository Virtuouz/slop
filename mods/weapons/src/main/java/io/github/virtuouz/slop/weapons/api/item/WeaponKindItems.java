package io.github.virtuouz.slop.weapons.api.item;

import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Items for new kinds of weapons, for mods with code. What the kind is, a file says: {@code
 * data/<mod>/slop_weapons/weapon_type/<name>.json}.
 */
public final class WeaponKindItems {
    private WeaponKindItems() {}

    /**
     * Registers the item of a kind of weapon. Call it while the mod starts.
     *
     * <p>A mod without code names its items in its {@code fabric.mod.json} instead, see the mod's
     * README.
     */
    public static Item register(ResourceLocation id) {
        return WeaponItems.register(id);
    }
}
