package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Registers the weapon workbench. */
public final class Workbench {
    public static final Block BLOCK =
            new WorkbenchBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_BLACK)
                            .strength(2.5F)
                            .sound(SoundType.WOOD)
                            .noOcclusion());
    public static final Item ITEM = new BlockItem(BLOCK, new Item.Properties());
    public static final MenuType<WorkbenchMenu> MENU =
            new MenuType<>(WorkbenchMenu::new, FeatureFlags.VANILLA_SET);

    private Workbench() {}

    static void register() {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapon_workbench");
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, ITEM);
        Registry.register(BuiltInRegistries.MENU, id, MENU);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(ITEM));
        // Vanilla saves players before it closes their screens when the server stops.
        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> server.getPlayerList().getPlayers().forEach(Workbench::close));
    }

    private static void close(ServerPlayer player) {
        if (player.containerMenu instanceof WorkbenchMenu) {
            player.doCloseContainer();
        }
    }
}
