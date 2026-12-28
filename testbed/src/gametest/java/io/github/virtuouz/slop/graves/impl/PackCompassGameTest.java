package io.github.virtuouz.slop.graves.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.packs.impl.PackContents;
import io.github.virtuouz.slop.packs.impl.PackItems;
import io.github.virtuouz.slop.packs.impl.PackKind;
import io.github.virtuouz.slop.packs.impl.PackMenu;
import io.github.virtuouz.slop.packs.impl.WornPacks;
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

/** The compass to a grave in a backpack of Slop Packs. */
public final class PackCompassGameTest implements FabricGameTest {
    private static ServerPlayer die(ServerPlayer player, GameTestHelper helper) {
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 3));
        player.kill();
        ServerPlayer fresh =
                player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        fresh.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
        return fresh;
    }

    /** What happens within half a second of play. */
    private static void look(ServerPlayer player) {
        Compasses.clean(player);
        Compasses.hand(player);
    }

    private static List<ItemStack> loose(ServerPlayer player) {
        return player.getInventory().items.stream().filter(CompassItem::is).toList();
    }

    private static List<ItemStack> inside(ItemStack pack) {
        return PackContents.of(pack).copies().filter(CompassItem::is).toList();
    }

    /** Moves the first loose compass into the pack that is open. */
    private static void stow(GameTestHelper helper, ServerPlayer player) {
        for (var slot : player.containerMenu.slots) {
            if (slot.container == player.getInventory() && CompassItem.is(slot.getItem())) {
                player.containerMenu.quickMoveStack(player, slot.index);
                return;
            }
        }
        helper.fail("No compass to put away");
    }

    private static List<Grave> graves(ServerPlayer player) {
        return Graves.of(player.server, player.getUUID());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void inAPackThereIsStillOnlyOne(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "pointed"), false);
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
            player = die(player, helper);
            UUID first = graves(player).getFirst().id();

            WornPacks.wear(player, new ItemStack(PackItems.item(PackKind.NETHERITE)));
            PackMenu.openWorn(player);
            stow(helper, player);
            look(player);
            look(player);
            helper.assertTrue(loose(player).isEmpty(), "Another while one is in the pack");
            helper.assertTrue(inside(WornPacks.worn(player)).size() == 1, "Gone from the pack");
            ItemStack old = inside(WornPacks.worn(player)).getFirst();
            player.closeContainer();

            // A death with it in the worn pack: it doesn't go along into the grave.
            player = die(player, helper);
            look(player);
            helper.assertTrue(loose(player).size() == 2, loose(player).size() + " for two graves");
            for (Grave grave : graves(player)) {
                helper.assertTrue(
                        grave.items().stream()
                                .allMatch(one -> !CompassItem.is(one) && inside(one).isEmpty()),
                        "In a grave");
            }

            // The one from before, smuggled back in, goes.
            WornPacks.wear(player, new ItemStack(PackItems.item(PackKind.LEATHER)));
            player.getInventory().setItem(21, old);
            PackMenu.openWorn(player);
            player.containerMenu.quickMoveStack(
                    player,
                    player.containerMenu.slots.stream()
                            .filter(slot -> slot.getItem() == old)
                            .findFirst()
                            .orElseThrow()
                            .index);
            player.closeContainer();
            helper.assertTrue(inside(WornPacks.worn(player)).size() == 1, "Not smuggled in");
            look(player);
            helper.assertTrue(inside(WornPacks.worn(player)).isEmpty(), "An old one stayed");

            // Both put away, then one grave is emptied: only its compass goes.
            PackMenu.openWorn(player);
            stow(helper, player);
            stow(helper, player);
            player.closeContainer();
            Graves.give(player, first);
            look(player);
            helper.assertTrue(
                    inside(WornPacks.worn(player)).size() == 1,
                    inside(WornPacks.worn(player)).size() + " in the pack after one grave");
            helper.assertTrue(loose(player).isEmpty(), "A second one for the other");

            // A pack thrown on the ground doesn't take it along.
            ItemStack pack = WornPacks.worn(player);
            WornPacks.wear(player, ItemStack.EMPTY);
            var thrown = player.drop(pack, false);
            look(player);
            helper.assertTrue(thrown == null || inside(thrown.getItem()).isEmpty(), "Thrown out");
            helper.assertTrue(loose(player).size() == 1, "Not back with its owner");
            if (thrown != null) {
                thrown.discard();
            }
        } finally {
            UUID owner = player.getUUID();
            for (Grave view : Graves.of(server, owner)) {
                GraveRecord grave = GraveStore.of(server).find(view.id());
                GraveStore.of(server).put(grave.with(grave.state(), List.of(), 0, List.of()));
            }
            server.getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
