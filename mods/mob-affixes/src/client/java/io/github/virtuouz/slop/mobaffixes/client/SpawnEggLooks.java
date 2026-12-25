package io.github.virtuouz.slop.mobaffixes.client;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/** Our eggs in their family's colors, with the mark of their tier. */
public final class SpawnEggLooks {
    private SpawnEggLooks() {}

    static void register() {
        ModelLoadingPlugin.register(context ->
                context.addModels(SpawnEggs.TIERS.stream().map(SpawnEggLooks::model).toList()));
        // In place of vanilla's colors, which every other egg of these mobs keeps.
        ColorProviderRegistry.ITEM.register(
                SpawnEggLooks::color,
                SpawnEggs.FAMILIES.stream()
                        .map(family -> SpawnEggItem.byId(family.type()))
                        .toArray(SpawnEggItem[]::new));
    }

    /** The model of the eggs of a tier: vanilla's egg with the mark on it. */
    public static ResourceLocation model(Tier tier) {
        return SlopMobAffixes.id("item/spawn_egg_" + tier.getSerializedName());
    }

    private static int color(ItemStack stack, int layer) {
        SpawnEggItem egg = (SpawnEggItem) stack.getItem();
        int color =
                SpawnEggs.tier(stack).isEmpty()
                        ? egg.getColor(layer)
                        : SpawnEggs.family(egg.getType(stack))
                                .map(family ->
                                        switch (layer) {
                                            case 0 -> family.shell();
                                            case 1 -> family.spots();
                                            default -> 0xffffff; // the mark is drawn in color
                                        })
                                .orElse(egg.getColor(layer));
        return FastColor.ARGB32.opaque(color);
    }
}
