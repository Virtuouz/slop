package io.github.virtuouz.slop.graves.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.testbed.GearWorthGameTest;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A grave with our own gear in it, saved or not when its time is up. */
public final class SavedGraveGameTest implements FabricGameTest {
    private static Grave.State endOf(GameTestHelper helper, List<ItemStack> gear) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "judged"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        GraveStore store = GraveStore.of(server);
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
            for (int i = 0; i < gear.size(); i++) {
                player.getInventory().setItem(i, gear.get(i).copy());
            }
            player.kill();
            UUID id = Graves.of(server, player.getUUID()).getFirst().id();
            store.clocks().set(id, 1);
            GraveKeeper.run(store, store.find(id));
            return Graves.get(server, id).orElseThrow().state();
        } finally {
            for (Grave view : Graves.of(server, player.getUUID())) {
                GraveRecord grave = store.find(view.id());
                store.put(grave.with(grave.state(), List.of(), 0, List.of()));
            }
            server.getPlayerList().remove(player);
        }
    }

    private static List<ItemStack> ours(GameTestHelper helper, String material, Item... armor) {
        return GearWorthGameTest.set(helper, material, RandomSource.create(513), armor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ourDiamondIsSavedAndOurIronPops(GameTestHelper helper) {
        Grave.State diamond =
                endOf(
                        helper,
                        ours(
                                helper,
                                "diamond",
                                Items.DIAMOND_HELMET,
                                Items.DIAMOND_CHESTPLATE,
                                Items.DIAMOND_LEGGINGS,
                                Items.DIAMOND_BOOTS));
        Grave.State iron =
                endOf(
                        helper,
                        ours(
                                helper,
                                "iron",
                                Items.IRON_HELMET,
                                Items.IRON_CHESTPLATE,
                                Items.IRON_LEGGINGS,
                                Items.IRON_BOOTS));
        helper.assertTrue(diamond == Grave.State.SAVED, "Diamond: " + diamond);
        helper.assertTrue(iron == Grave.State.DUE, "Iron: " + iron);
        helper.succeed();
    }
}
