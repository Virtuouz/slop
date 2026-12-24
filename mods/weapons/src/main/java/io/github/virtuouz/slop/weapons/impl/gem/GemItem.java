package io.github.virtuouz.slop.weapons.impl.gem;

import io.github.virtuouz.slop.weapons.impl.data.GemData;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A gem that isn't set yet. Which one it is stands in its component. */
public final class GemItem extends Item {
    public static final DataComponentType<ResourceLocation> GEM =
            DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .build();
    public static final Item ITEM = new GemItem();

    private GemItem() {
        super(new Item.Properties().stacksTo(16));
    }

    static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, GemTypes.id("gem"), GEM);
        Registry.register(BuiltInRegistries.ITEM, GemTypes.id("gem"), ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries ->
                        entries.getContext()
                                .holders()
                                .lookup(WeaponRegistries.GEMS)
                                .ifPresent(gems ->
                                        gems.listElements()
                                                .filter(holder ->
                                                        holder.value().value().isPresent())
                                                .forEach(holder ->
                                                        entries.accept(
                                                                of(holder.key().location())))));
    }

    public static ItemStack of(ResourceLocation gem) {
        ItemStack stack = new ItemStack(ITEM);
        stack.set(GEM, gem);
        return stack;
    }

    /** Which gem this stack is, if it is one with a file. */
    public static Optional<GemData> data(HolderLookup.Provider registries, ItemStack stack) {
        return Optional.ofNullable(stack.get(GEM))
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.GEMS, id));
    }

    public static MutableComponent name(ResourceLocation gem) {
        return Component.translatableWithFallback(
                Util.makeDescriptionId("gem", gem), gem.toString());
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation gem = stack.get(GEM);
        return gem == null ? super.getName(stack) : name(gem);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        HolderLookup.Provider registries = context.registries();
        if (registries == null) {
            return;
        }
        data(registries, stack)
                .ifPresentOrElse(
                        gem -> {
                            gem.behavior()
                                    .describe()
                                    .forEach(line ->
                                            lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
                            lines.add(
                                    Component.translatable("tooltip.slop_weapons.gem_use")
                                            .withStyle(ChatFormatting.DARK_GRAY));
                        },
                        () ->
                                lines.add(
                                        Component.translatable(
                                                        "tooltip.slop_weapons.unknown.gem",
                                                        String.valueOf(stack.get(GEM)))
                                                .withStyle(ChatFormatting.DARK_GRAY)));
    }
}
