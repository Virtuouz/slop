package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.GearChances;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The one draw of a weapon that was put together at a bench, with the chance of everything that is
 * crafted. A bench shows what it will do, so it can't draw: the weapon does as its owner takes it.
 * Until then it is marked, and nothing ever marks it again.
 */
final class Joined {
    /** On a weapon that nobody has taken from the bench yet. */
    static final DataComponentType<Unit> UNDRAWN =
            DataComponentType.<Unit>builder()
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE))
                    .build();

    private Joined() {}

    /** Only what a player made and what has no roll. A found blade had its own. */
    static void mark(ItemStack weapon) {
        WeaponData data = Weapons.data(weapon);
        if (data.base().filter(Base::crafted).isPresent() && data.rarity().isEmpty()) {
            weapon.set(UNDRAWN, Unit.INSTANCE);
        }
    }

    /** Every tick that somebody carries it. */
    static void draw(ItemStack weapon, Entity holder, Level level) {
        if (holder instanceof Player && weapon.has(UNDRAWN)) {
            draw(weapon, level, level.random);
        }
    }

    static void draw(ItemStack weapon, Level level, RandomSource random) {
        weapon.remove(UNDRAWN);
        GearChances chances = WeaponConfig.file().get().otherWeapons().chances();
        if (random.nextDouble() < chances.of(GearSource.CRAFTED)) {
            WeaponRoller.crafted(
                            weapon, level.registryAccess(), random, chances.craftedMaxRarity())
                    .ifPresent(data -> Weapons.write(weapon, data));
        }
    }
}
