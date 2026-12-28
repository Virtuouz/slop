package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.impl.NetherFiredMenu;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Looks like a blast furnace's until it gets pictures of its own. */
final class NetherFiredScreen extends AbstractFurnaceScreen<NetherFiredMenu> {
    NetherFiredScreen(NetherFiredMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                new NetherFiredRecipeBook(),
                inventory,
                title,
                ResourceLocation.withDefaultNamespace("textures/gui/container/blast_furnace.png"),
                ResourceLocation.withDefaultNamespace("container/blast_furnace/lit_progress"),
                ResourceLocation.withDefaultNamespace("container/blast_furnace/burn_progress"));
    }
}
