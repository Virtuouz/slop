package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Any item of any metals: its custom data says which, and how much of each. */
public final class TestMetals implements ModInitializer, GearMod {
    private static final String KEY = "slop_combat_test_metals";

    static ItemStack of(Item item, String metal) {
        return of(item, Map.of(metal, 1.0));
    }

    static ItemStack of(Item item, Map<String, Double> metals) {
        CompoundTag tag = new CompoundTag();
        metals.forEach((metal, share) -> tag.putDouble("slop_trait_test:" + metal, share));
        CompoundTag data = new CompoundTag();
        data.put(KEY, tag);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    @Override
    public void onInitialize() {
        Gear.register(ResourceLocation.parse("slop_combat_test:metals"), this);
    }

    @Override
    public Map<ResourceLocation, Double> metals(ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag data =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getCompound(KEY);
        Map<ResourceLocation, Double> metals = new HashMap<>();
        for (String metal : data.getAllKeys()) {
            metals.put(ResourceLocation.parse(metal), data.getDouble(metal));
        }
        return metals;
    }

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return ResourceKey.createRegistryKey(ResourceLocation.parse("slop_combat_test:none"));
    }

    @Override
    public List<GearPiece> worn(Player player) {
        return List.of();
    }
}
