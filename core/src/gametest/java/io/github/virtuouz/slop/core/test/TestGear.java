package io.github.virtuouz.slop.core.test;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * A mod with armor as its gear, the way another mod would add one. A piece is any item whose custom
 * data lists effects, each with its strength, and gems.
 */
public final class TestGear implements ModInitializer, GearMod {
    static final String KEY = "slop_core_test";

    private static final ResourceKey<Registry<Loaded<EffectData>>> EFFECTS =
            ResourceKey.createRegistryKey(id("effect"));
    private static final ResourceKey<Registry<Loaded<GemData>>> GEMS =
            ResourceKey.createRegistryKey(id("gem"));

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(KEY, path);
    }

    @Override
    public void onInitialize() {
        PlainUnique.register(id("unique"));
        DynamicRegistries.registerSynced(EFFECTS, Loaded.codec(EffectData.CODEC));
        DynamicRegistries.registerSynced(GEMS, Loaded.codec(GemData.CODEC));
        GemBehaviors.register(Halve.ID, MapCodec.unit(new Halve()));
        Gear.register(id("armor"), this);
        Gear.register(id("listener"), new FortuneGameTest.Listener());
    }

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return EFFECTS;
    }

    @Override
    public Optional<ResourceKey<Registry<Loaded<GemData>>>> gems() {
        return Optional.of(GEMS);
    }

    @Override
    public List<GearPiece> worn(Player player) {
        List<GearPiece> pieces = new ArrayList<>();
        add(pieces, player, EquipmentSlot.HEAD, GearSlot.HEAD);
        add(pieces, player, EquipmentSlot.CHEST, GearSlot.CHEST);
        add(pieces, player, EquipmentSlot.LEGS, GearSlot.LEGS);
        add(pieces, player, EquipmentSlot.FEET, GearSlot.FEET);
        return pieces;
    }

    private static void add(
            List<GearPiece> pieces, Player player, EquipmentSlot worn, GearSlot slot) {
        ItemStack stack = player.getItemBySlot(worn);
        CompoundTag data =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getCompound(KEY);
        if (!data.isEmpty()) {
            pieces.add(new Piece(player, slot, stack, data));
        }
    }

    private record Piece(Player player, GearSlot slot, ItemStack stack, CompoundTag data)
            implements GearPiece {
        @Override
        public List<GearEffect> effects() {
            return data.getList("effects", Tag.TAG_COMPOUND).stream()
                    .map(tag -> (CompoundTag) tag)
                    .map(tag -> {
                        ResourceLocation effect = ResourceLocation.parse(tag.getString("id"));
                        return new GearEffect(
                                effect,
                                Gear.effect(player.registryAccess(), effect),
                                tag.getDouble("strength"),
                                Optional.<Component>empty());
                    })
                    .toList();
        }

        @Override
        public List<ResourceLocation> gems() {
            return data.getList("gems", Tag.TAG_STRING).stream()
                    .map(tag -> ResourceLocation.parse(tag.getAsString()))
                    .toList();
        }

        @Override
        public int gemSlots() {
            return 1;
        }
    }

    /** A piece of this item with these effects, each with its strength. */
    static ItemStack piece(ItemStack stack, Object... effectsAndStrengths) {
        ListTag effects = new ListTag();
        for (int i = 0; i < effectsAndStrengths.length; i += 2) {
            CompoundTag effect = new CompoundTag();
            effect.putString("id", id((String) effectsAndStrengths[i]).toString());
            effect.putDouble("strength", (Integer) effectsAndStrengths[i + 1]);
            effects.add(effect);
        }
        return with(stack, "effects", effects);
    }

    /** The same piece with these gems. */
    static ItemStack gems(ItemStack stack, ResourceLocation... gems) {
        ListTag list = new ListTag();
        for (ResourceLocation gem : gems) {
            list.add(StringTag.valueOf(gem.toString()));
        }
        return with(stack, "gems", list);
    }

    private static ItemStack with(ItemStack stack, String field, ListTag value) {
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    CompoundTag data = tag.getCompound(KEY);
                    data.put(field, value);
                    tag.put(KEY, data);
                });
        return stack;
    }

    private record Halve() implements GemBehavior {
        static final ResourceLocation ID = TestGear.id("halve");

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public List<Component> describe() {
            return List.of(Component.literal("Halves damage"));
        }

        @Override
        public float damaged(GemContext gem, DamageSource source, float amount) {
            return amount / 2;
        }
    }
}
