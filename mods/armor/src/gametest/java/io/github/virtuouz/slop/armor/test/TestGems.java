package io.github.virtuouz.slop.armor.test;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Another mod's gems for armor: quartz whose custom data names one. */
public final class TestGems implements ModInitializer, GearMod {
    private static final String KEY = "slop_armor_test:gem";
    private static final ResourceKey<Registry<Loaded<GemData>>> GEMS =
            ResourceKey.createRegistryKey(TestArmor.id("gem"));

    @Override
    public void onInitialize() {
        DynamicRegistries.registerSynced(GEMS, Loaded.codec(GemData.CODEC));
        GemBehaviors.register(Nothing.ID, MapCodec.unit(new Nothing()));
        Gear.register(TestArmor.id("gems"), this);
    }

    static ItemStack gem(String name) {
        ItemStack stack = new ItemStack(Items.QUARTZ);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> tag.putString(KEY, TestArmor.id(name).toString()));
        return stack;
    }

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return ArmorRegistries.EFFECTS;
    }

    @Override
    public Optional<ResourceKey<Registry<Loaded<GemData>>>> gems() {
        return Optional.of(GEMS);
    }

    @Override
    public Optional<ResourceLocation> gemOf(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.contains(KEY)
                ? Optional.of(ResourceLocation.parse(data.copyTag().getString(KEY)))
                : Optional.empty();
    }

    @Override
    public List<GearPiece> worn(Player player) {
        return List.of();
    }

    private record Nothing() implements GemBehavior {
        static final ResourceLocation ID = TestArmor.id("nothing_at_all");

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public List<Component> describe() {
            return List.of();
        }
    }
}
