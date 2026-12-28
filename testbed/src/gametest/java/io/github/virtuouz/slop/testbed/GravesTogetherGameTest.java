package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Slop Graves next to Slop Downed, which it doesn't know. */
public final class GravesTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheRealDeathMakesAGrave(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "buried"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
            // Nothing hurts a player in their first three seconds.
            for (int i = 0; i < 61; i++) {
                player.tick();
            }
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            strike(player);
            helper.assertTrue(player.isAlive() && Downed.is(player), "Not down");
            helper.assertTrue(graves(player).isEmpty(), "A grave for somebody who is only down");
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 40, "Lost items");
            strike(player);
            helper.assertTrue(player.isDeadOrDying(), "Not dead");
            helper.assertTrue(graves(player).size() == 1, "No grave");
            Grave grave = graves(player).getFirst();
            helper.assertTrue(grave.items().getFirst().getCount() == 40, "Not all in it");
            player = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            Graves.give(player, grave.id());
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 40, "Not back");
            helper.assertTrue(graves(player).isEmpty(), "It is still there");
        } finally {
            server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static List<Grave> graves(ServerPlayer player) {
        return Graves.of(player.server, player.getUUID());
    }

    private static void strike(ServerPlayer player) {
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().cactus(), 1000);
    }
}
