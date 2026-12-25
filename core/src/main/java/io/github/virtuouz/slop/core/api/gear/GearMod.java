package io.github.virtuouz.slop.core.api.gear;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;

/** What a mod with a kind of gear tells the core. See {@link Gear#register}. */
public interface GearMod {
    /**
     * The mod's own data pack registry of effects, which it registers itself. An effect is looked
     * up by its ID in those of all gear mods.
     */
    ResourceKey<Registry<Loaded<EffectData>>> effects();

    /** The pieces of this kind the player holds or wears, the most important first. */
    List<GearPiece> worn(Player player);
}
