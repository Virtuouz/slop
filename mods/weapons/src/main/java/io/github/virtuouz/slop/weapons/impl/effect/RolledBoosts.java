package io.github.virtuouz.slop.weapons.impl.effect;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.EffectData;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/**
 * Stat boosts of vanilla's and other mods' weapons. Ours carry theirs in their attributes, which
 * stay untouched on other items, so the player gets these while the weapon is in the main hand.
 */
final class RolledBoosts {
    private static final Map<ServerPlayer, Map<ResourceLocation, Holder<Attribute>>> APPLIED =
            new WeakHashMap<>();

    private RolledBoosts() {}

    static void tick(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        boolean rolled = Weapons.isRolled(stack);
        Map<ResourceLocation, Holder<Attribute>> before = APPLIED.get(player);
        if (!rolled && before == null) {
            return;
        }
        Map<ResourceLocation, Holder<Attribute>> now = new HashMap<>();
        if (rolled) {
            for (Weapons.Rolled effect : Weapons.effects(stack, player.registryAccess())) {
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
                                            SlopWeapons.MOD_ID,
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
