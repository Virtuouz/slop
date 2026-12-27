package io.github.virtuouz.slop.fortune.impl;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The survival players of one test. Closing it takes them off the server. */
final class Party implements AutoCloseable {
    static final Item[] IRON = {
        Items.IRON_SWORD,
        Items.IRON_HELMET,
        Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,
        Items.IRON_BOOTS
    };
    static final Item[] NETHERITE = {
        Items.NETHERITE_SWORD,
        Items.NETHERITE_HELMET,
        Items.NETHERITE_CHESTPLATE,
        Items.NETHERITE_LEGGINGS,
        Items.NETHERITE_BOOTS
    };

    private final GameTestHelper helper;
    private final List<ServerPlayer> all = new ArrayList<>();

    Party(GameTestHelper helper) {
        this.helper = helper;
    }

    ServerPlayer join(double x, Item... gear) {
        ServerPlayer player = join(new GameProfile(UUID.randomUUID(), "f" + all.size()));
        player.setPos(helper.absoluteVec(new Vec3(x, 2, 0)));
        wear(player, gear);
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
        player.setGameMode(GameType.SURVIVAL);
        all.add(player);
        return player;
    }

    /** A weapon and four pieces of armor, or nothing at all. */
    static void wear(ServerPlayer player, Item... gear) {
        player.getInventory().clearContent();
        EquipmentSlot[] slots = {
            EquipmentSlot.MAINHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
        };
        for (int i = 0; i < gear.length; i++) {
            player.setItemSlot(slots[i], new ItemStack(gear[i]));
        }
    }

    void leave(ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        all.remove(player);
    }

    @Override
    public void close() {
        List.copyOf(all).forEach(this::leave);
    }

    static void near(GameTestHelper helper, String what, double is, double should, double off) {
        helper.assertTrue(
                Math.abs(is - should) <= off, what + " is " + is + " instead of " + should);
    }
}
