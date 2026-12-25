package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.bench.BenchBlock;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;

/** Registers the armor workbench, and what can be done to armor at any bench. */
public final class ArmorWorkbench {
    public static final MenuType<BenchMenu> MENU = Benches.menu();
    public static final Block BLOCK =
            new BenchBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_BLACK)
                            .strength(2.5F)
                            .sound(SoundType.DEEPSLATE)
                            .noOcclusion(),
                    Shapes.or(
                            Block.box(1, 0, 1, 15, 2, 15),
                            Block.box(3, 2, 3, 13, 6, 13),
                            Block.box(0, 6, 0, 16, 9, 16),
                            Block.box(4, 9, 4, 12, 16, 12)),
                    () -> MENU,
                    Component.translatable("container.slop_armor.armor_workbench"));
    public static final Item ITEM = new BlockItem(BLOCK, new Item.Properties());

    public static final ResourceLocation GEM_TAB = SlopArmor.id("gems");

    private ArmorWorkbench() {}

    static void register() {
        ResourceLocation id = SlopArmor.id("armor_workbench");
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, ITEM);
        Registry.register(BuiltInRegistries.MENU, id, MENU);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(ITEM));
        Benches.register(GEM_TAB, new ArmorGemTab());
    }
}
