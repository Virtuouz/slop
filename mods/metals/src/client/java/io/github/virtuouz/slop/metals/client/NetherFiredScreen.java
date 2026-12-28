package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.NetherFiredMenu;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** A furnace's screen in the look of the block: dark stone, bronze, and a fire that moves. */
final class NetherFiredScreen extends AbstractFurnaceScreen<NetherFiredMenu> {
    NetherFiredScreen(NetherFiredMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                new NetherFiredRecipeBook(),
                inventory,
                title,
                SlopMetals.id("textures/gui/container/nether_fired_furnace.png"),
                SlopMetals.id("container/nether_fired_furnace/lit_progress"),
                SlopMetals.id("container/nether_fired_furnace/burn_progress"));
    }
}
