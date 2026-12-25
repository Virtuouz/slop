package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import java.util.List;
import net.minecraft.world.entity.player.Player;

/** The effects a player's gear has together. */
final class GearEffects {
    private GearEffects() {}

    static List<GearEffect> of(Player player) {
        return Gear.worn(player).stream().flatMap(piece -> piece.effects().stream()).toList();
    }
}
