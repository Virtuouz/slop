package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.MagicWeaponItem;
import io.github.virtuouz.slop.weapons.impl.Parts;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Which gems are at work for a player, and what reaches them. */
public final class Gems {
    private Gems() {}

    public static void register() {
        GemTypes.register();
        GemItem.register();
        BloodDebt.register();
        Shade.register();
        GemParticles.register();
        GemLoot.register();
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.GEMS.server(server -> {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        BloodDebt.tick(player);
                        Shade.tick(player);
                    }
                }));
    }

    /** What is wrong with a gem file, or nothing. */
    public static <D> String codecError(DynamicOps<D> ops, D file) {
        return Loaded.codec(GemData.CODEC).parse(ops, file).result().map(Loaded::error).orElse("");
    }

    /** Where a player's gems count, the first first. Trinkets would be added here. */
    public static List<ItemStack> places(Player player) {
        return List.of(player.getMainHandItem(), player.getOffhandItem());
    }

    public static GearSlot kind(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.getItem() instanceof MagicWeaponItem) return GearSlot.MAGIC;
        boolean ranged =
                stack.getItem() instanceof LooseBlade
                        ? LooseBlade.kind(registries, stack)
                                .filter(k -> k.type().ranged())
                                .isPresent()
                        : WeaponRegistries.typeOf(registries, stack.getItem())
                                .filter(type -> type.ranged())
                                .isPresent();
        return ranged ? GearSlot.RANGED : GearSlot.WEAPON;
    }

    /** How many gems this weapon can have at work. */
    public static int slots(HolderLookup.Provider registries, ItemStack weapon, int perWeapon) {
        int rolled =
                Weapons.data(weapon)
                        .rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id))
                        .map(Rarity::gems)
                        .orElse(0);
        return Math.min(rolled, perWeapon);
    }

    /** As {@link #sockets} for hands that aren't a pair of weapons. */
    public static List<List<GemSocket>> sockets(
            HolderLookup.Provider registries, List<ItemStack> places, int perWeapon, int atOnce) {
        return sockets(registries, places, perWeapon, atOnce, false);
    }

    /**
     * The gems of each place, in order, and why each of them sleeps.
     *
     * @param perWeapon the most gems one weapon has at work
     * @param atOnce the most gems at work for one player
     * @param paired whether the off hand's weapon fights too, so that a two-handed one doesn't take
     *     that hand
     */
    public static List<List<GemSocket>> sockets(
            HolderLookup.Provider registries,
            List<ItemStack> places,
            int perWeapon,
            int atOnce,
            boolean paired) {
        return ActiveGems.sockets(
                registries, WeaponGear.pieces(registries, places, perWeapon, paired), atOnce, 0);
    }
}
