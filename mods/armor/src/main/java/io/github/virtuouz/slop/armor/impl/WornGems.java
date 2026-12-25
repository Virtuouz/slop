package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The gems on someone's armor, as everyone else sees them. */
public final class WornGems {
    /** Each kind of piece has this many places for a gem. */
    public static final int PLACES = 2;

    // A gem that no file describes.
    private static final int UNKNOWN = 0x7A7A82;

    private WornGems() {}

    /**
     * @param place 0 or 1, in the order in which the gems were set
     * @param look the number of its look, as for its item
     * @param awake whether it is at work. On mobs and armor stands: whether it would be, if a
     *     player wore just this
     */
    public record Seen(EquipmentSlot slot, int place, int color, int look, boolean awake) {}

    public static List<Seen> of(LivingEntity wearer) {
        if (!any(wearer)) {
            return List.of();
        }
        // On a player, a gem elsewhere, such as in the weapon, can be why one sleeps.
        List<GearPiece> pieces =
                wearer instanceof Player player ? Gear.worn(player) : ArmorGear.pieces(wearer);
        List<List<GemSocket>> sockets = Gear.sockets(wearer.registryAccess(), pieces);
        List<Seen> seen = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            EquipmentSlot slot = slot(wearer, pieces.get(i).stack());
            if (slot == null) {
                continue;
            }
            for (int place = 0; place < Math.min(sockets.get(i).size(), PLACES); place++) {
                GemSocket gem = sockets.get(i).get(place);
                seen.add(
                        new Seen(
                                slot,
                                place,
                                gem.data()
                                        .map(GemData::color)
                                        .map(color -> color.getValue())
                                        .orElse(UNKNOWN),
                                gem.data().map(GemData::model).orElse(0),
                                gem.asleep().isEmpty()));
            }
        }
        return List.copyOf(seen);
    }

    /** Almost no armor has a gem, so that is asked first. */
    private static boolean any(LivingEntity wearer) {
        for (EquipmentSlot slot : ArmorGear.SLOTS) {
            if (!Armor.roll(wearer.getItemBySlot(slot)).gems().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static EquipmentSlot slot(LivingEntity wearer, ItemStack stack) {
        for (EquipmentSlot slot : ArmorGear.SLOTS) {
            if (wearer.getItemBySlot(slot) == stack) {
                return slot;
            }
        }
        return null;
    }
}
