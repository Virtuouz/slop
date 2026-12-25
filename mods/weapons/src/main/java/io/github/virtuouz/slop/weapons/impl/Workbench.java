package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.bench.BenchBlock;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Part;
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

/** Registers the weapon workbench, and what can be done to weapons at any bench. */
public final class Workbench {
    public static final MenuType<BenchMenu> MENU = Benches.menu();
    public static final Block BLOCK =
            new BenchBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_BLACK)
                            .strength(2.5F)
                            .sound(SoundType.WOOD)
                            .noOcclusion(),
                    Shapes.or(
                            Block.box(0, 10, 0, 16, 14, 16),
                            Block.box(1, 0, 1, 4, 10, 4),
                            Block.box(12, 0, 1, 15, 10, 4),
                            Block.box(1, 0, 12, 4, 10, 15),
                            Block.box(12, 0, 12, 15, 10, 15)),
                    () -> MENU,
                    Component.translatable("container.slop_weapons.weapon_workbench"));
    public static final Item ITEM = new BlockItem(BLOCK, new Item.Properties());

    public static final ResourceLocation BLADE_TAB = id("blade");
    public static final ResourceLocation HANDLE_TAB = id("handle");
    public static final ResourceLocation GEM_TAB = id("gems");

    private Workbench() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    static void register() {
        ResourceLocation id = id("weapon_workbench");
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, ITEM);
        Registry.register(BuiltInRegistries.MENU, id, MENU);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(ITEM));
        Benches.register(BLADE_TAB, new PartTab(Part.Slot.BLADE));
        Benches.register(HANDLE_TAB, new PartTab(Part.Slot.HANDLE));
        Benches.register(GEM_TAB, new WeaponGemTab());
    }
}
