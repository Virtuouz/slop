package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Stat boosts of gear whose items don't carry them, such as vanilla's and other mods' weapons: the
 * player gets these while the piece is worn.
 */
final class RolledBoosts {
    private static final Map<ServerPlayer, Map<ResourceLocation, Holder<Attribute>>> APPLIED =
            new WeakHashMap<>();

    private RolledBoosts() {}

    /**
     * What the items don't give by themselves: what all pieces give together, less what the items
     * that carry their boosts already add.
     */
    private static List<GearEffect> owed(List<GearPiece> pieces) {
        List<GearEffect> missing =
                GearEffects.combined(
                        pieces.stream().filter(piece -> !piece.carriesBoosts()).toList());
        if (missing.isEmpty()) {
            return missing;
        }
        List<GearEffect> carried =
                pieces.stream()
                        .filter(GearPiece::carriesBoosts)
                        .flatMap(piece -> piece.effects().stream())
                        .filter(effect -> effect.asleep().isEmpty())
                        .toList();
        if (carried.isEmpty()) {
            return missing;
        }
        Map<ResourceLocation, Double> together = new HashMap<>();
        GearEffects.combined(pieces)
                .forEach(effect -> together.put(effect.id(), effect.strength()));
        return missing.stream()
                .map(effect -> {
                    double given =
                            carried.stream()
                                    .filter(other -> other.id().equals(effect.id()))
                                    .mapToDouble(GearEffect::strength)
                                    .sum();
                    return new GearEffect(
                            effect.id(),
                            effect.data(),
                            together.get(effect.id()) - given,
                            effect.asleep());
                })
                .toList();
    }

    static void tick(ServerPlayer player) {
        List<GearEffect> effects = owed(Gear.worn(player));
        Map<ResourceLocation, Holder<Attribute>> before = APPLIED.get(player);
        if (effects.isEmpty() && before == null) {
            return;
        }
        Map<ResourceLocation, Holder<Attribute>> now = new HashMap<>();
        for (GearEffect effect : effects) {
            if (effect.asleep().isPresent() || !(effect.strength() > 0)) {
                continue;
            }
            EffectData data = effect.data().orElse(null);
            if (data == null || data.attribute().isEmpty()) {
                continue;
            }
            BuiltInRegistries.ATTRIBUTE
                    .getHolder(data.attribute().get())
                    .ifPresent(attribute -> {
                        AttributeInstance instance = player.getAttribute(attribute);
                        if (instance == null) {
                            return;
                        }
                        ResourceLocation id =
                                ResourceLocation.fromNamespaceAndPath(
                                        EffectTypes.NAMESPACE,
                                        "rolled/"
                                                + effect.id().getNamespace()
                                                + "/"
                                                + effect.id().getPath());
                        AttributeModifier modifier =
                                new AttributeModifier(
                                        id, effect.strength(), data.operation().orElseThrow());
                        if (!modifier.equals(instance.getModifier(id))) {
                            instance.removeModifier(id);
                            instance.addTransientModifier(modifier);
                        }
                        now.put(id, attribute);
                    });
        }
        if (before != null) {
            before.forEach((id, attribute) -> {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null && !now.containsKey(id)) {
                    instance.removeModifier(id);
                }
            });
        }
        if (now.isEmpty()) {
            APPLIED.remove(player);
        } else {
            APPLIED.put(player, now);
        }
    }
}
