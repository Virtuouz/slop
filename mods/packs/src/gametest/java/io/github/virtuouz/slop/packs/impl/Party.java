package io.github.virtuouz.slop.packs.impl;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The players of one test, who click as their games would. Closing it takes them off the server.
 */
final class Party implements AutoCloseable {
    final GameTestHelper helper;
    private final List<ServerPlayer> all = new ArrayList<>();

    Party(GameTestHelper helper) {
        this.helper = helper;
    }

    ServerPlayer join() {
        ServerPlayer player = join(new GameProfile(UUID.randomUUID(), "p" + all.size()));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
        return player;
    }

    /** With what the server saved of them. */
    ServerPlayer join(GameProfile profile) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        all.add(player);
        return player;
    }

    void leave(ServerPlayer player) {
        // As the game does when a connection ends.
        player.disconnect();
        helper.getLevel().getServer().getPlayerList().remove(player);
        all.remove(player);
    }

    /** Leaves, and comes back from the file. */
    ServerPlayer again(ServerPlayer player) {
        leave(player);
        return join(player.getGameProfile());
    }

    ServerPlayer rise(ServerPlayer dead) {
        all.remove(dead);
        ServerPlayer risen =
                helper.getLevel()
                        .getServer()
                        .getPlayerList()
                        .respawn(
                                dead,
                                false,
                                net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        all.add(risen);
        return risen;
    }

    static ItemStack pack(PackKind kind, ItemStack... inside) {
        ItemStack pack = new ItemStack(PackItems.item(kind));
        if (inside.length > 0) {
            pack.set(PackItems.CONTENTS, PackContents.of(List.of(inside), java.util.Map.of()));
        }
        return pack;
    }

    static void click(ServerPlayer player, int slot, int button, ClickType type) {
        var menu = player.containerMenu;
        player.connection.handleContainerClick(
                new ServerboundContainerClickPacket(
                        menu.containerId,
                        menu.getStateId(),
                        slot,
                        button,
                        type,
                        ItemStack.EMPTY,
                        Int2ObjectMaps.emptyMap()));
    }

    static void drop(ServerPlayer player) {
        player.connection.handlePlayerAction(
                new ServerboundPlayerActionPacket(
                        ServerboundPlayerActionPacket.Action.DROP_ITEM,
                        BlockPos.ZERO,
                        Direction.DOWN));
    }

    /** The place of an inventory slot in the open window. */
    static int slot(ServerPlayer player, int inventorySlot) {
        return player.containerMenu.slots.stream()
                .filter(slot ->
                        slot.container == player.getInventory()
                                && slot.getContainerSlot() == inventorySlot)
                .findFirst()
                .orElseThrow()
                .index;
    }

    /**
     * What lies in this test's own place. The next test stands five blocks beside it and runs at
     * the same time, so anything wider counts and clears away what that one dropped.
     */
    List<ItemEntity> dropped() {
        return helper.getLevel()
                .getEntities(EntityType.ITEM, helper.getBounds().inflate(2), item -> true);
    }

    /**
     * How many there are of an item, wherever: with these players, in their packs, on the ground.
     */
    int count(Item item, ServerPlayer... players) {
        int count = 0;
        for (ItemEntity entity : dropped()) {
            count += count(item, entity.getItem());
        }
        for (ServerPlayer player : players) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                count += count(item, player.getInventory().getItem(i));
            }
            count += count(item, WornPacks.worn(player));
            count += count(item, player.containerMenu.getCarried());
        }
        return count;
    }

    static int count(Item item, ItemStack stack) {
        int inside =
                PackContents.of(stack)
                        .copies()
                        .filter(one -> one.is(item))
                        .mapToInt(ItemStack::getCount)
                        .sum();
        return inside + (stack.is(item) ? stack.getCount() : 0);
    }

    void same(Object is, Object should, String what) {
        helper.assertTrue(is.equals(should), what + " is " + is + " instead of " + should);
    }

    @Override
    public void close() {
        List.copyOf(all).forEach(this::leave);
        dropped().forEach(ItemEntity::discard);
    }
}
