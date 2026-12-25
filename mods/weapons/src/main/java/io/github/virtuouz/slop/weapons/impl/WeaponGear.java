package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Weapons as the core sees them: the one in the main hand is what a player's effects are on. */
final class WeaponGear implements GearMod {
    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return WeaponRegistries.EFFECTS;
    }

    @Override
    public List<GearPiece> worn(Player player) {
        return List.of(new Held(player, player.getMainHandItem()));
    }

    private record Held(Player player, ItemStack stack) implements GearPiece {
        @Override
        public GearSlot slot() {
            return GearSlot.WEAPON;
        }

        @Override
        public List<GearEffect> effects() {
            return Weapons.effects(stack, player.registryAccess());
        }

        @Override
        public boolean carriesBoosts() {
            return stack.getItem() instanceof WeaponItem;
        }
    }
}
