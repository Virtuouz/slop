package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The effects a player's gear has together: each once, however many pieces have it. The strongest
 * counts in full and every other one half, up to the effect's maximum. Of a free effect only the
 * strongest counts.
 */
final class GearEffects {
    private GearEffects() {}

    static List<GearEffect> of(Player player) {
        return combined(Gear.worn(player));
    }

    /** Those that act: not asleep, and for the slot their piece is in. */
    static List<GearEffect> combined(List<GearPiece> pieces) {
        Map<ResourceLocation, List<GearEffect>> byId = new LinkedHashMap<>();
        for (GearPiece piece : pieces) {
            for (GearEffect effect : piece.effects()) {
                boolean acts =
                        effect.asleep().isEmpty()
                                && effect.data()
                                        .map(data -> data.slots().contains(piece.slot()))
                                        .orElse(false);
                if (acts) {
                    byId.computeIfAbsent(effect.id(), id -> new ArrayList<>()).add(effect);
                }
            }
        }
        return byId.values().stream().map(GearEffects::together).toList();
    }

    private static GearEffect together(List<GearEffect> same) {
        if (same.size() == 1) {
            return same.getFirst();
        }
        List<GearEffect> strongestFirst =
                same.stream()
                        .sorted(Comparator.comparingDouble(GearEffect::strength).reversed())
                        .toList();
        GearEffect first = strongestFirst.getFirst();
        if (first.data().map(EffectData::free).orElse(false)) {
            return first;
        }
        double sum = first.strength();
        for (GearEffect other : strongestFirst.subList(1, strongestFirst.size())) {
            sum += other.strength() / 2;
        }
        double maximum = first.data().flatMap(EffectData::maximum).orElse(Double.POSITIVE_INFINITY);
        // Never less than the best piece gives alone.
        double strength = Math.max(first.strength(), Math.min(sum, maximum));
        return new GearEffect(first.id(), first.data(), strength, Optional.empty());
    }
}
