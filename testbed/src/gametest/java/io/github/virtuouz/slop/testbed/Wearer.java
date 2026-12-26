package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A player in survival mode for the tests of armor weight, who looks south. */
record Wearer(GameTestHelper helper, ServerPlayer player, EmbeddedChannel sent) {
    static final Vec3 SPOT = new Vec3(3.5, 2, 1.5);

    /** New players can't be hurt for this long. */
    static final int SAFE = 61;

    static final List<Item> LIGHT =
            List.of(
                    Items.LEATHER_HELMET,
                    Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS,
                    Items.LEATHER_BOOTS);
    static final List<Item> MEDIUM =
            List.of(
                    Items.NETHERITE_HELMET,
                    Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS);
    static final List<Item> HEAVY =
            List.of(
                    Items.IRON_HELMET,
                    Items.IRON_CHESTPLATE,
                    Items.IRON_LEGGINGS,
                    Items.IRON_BOOTS);
    private static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);

    static Wearer join(GameTestHelper helper, List<Item> armor) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "wearer"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel sent = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(SPOT);
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
        player.setYHeadRot(0);
        player.setOnGround(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        Wearer wearer = new Wearer(helper, player, sent);
        wearer.wear(armor);
        return wearer;
    }

    void wear(List<Item> armor) {
        wearStacks(armor.stream().map(ItemStack::new).toList());
    }

    void wearStacks(List<ItemStack> armor) {
        for (int i = 0; i < 4; i++) {
            ItemStack piece = armor.get(i);
            if (!piece.isEmpty()) {
                piece.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
            }
            player.setItemSlot(SLOTS.get(i), piece);
        }
        // Nobody ticks these players, and only then does the game count what armor adds.
        player.doTick();
        player.setOnGround(true);
    }

    void leave() {
        helper.getLevel().getServer().getPlayerList().remove(player);
        sent.releaseOutbound();
    }
}
