package io.github.virtuouz.slop.graves.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.packs.impl.PackContents;
import io.github.virtuouz.slop.packs.impl.PackItem;
import io.github.virtuouz.slop.packs.impl.PackItems;
import io.github.virtuouz.slop.packs.impl.PackKind;
import io.github.virtuouz.slop.packs.impl.PackMenu;
import io.github.virtuouz.slop.packs.impl.WornPacks;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** A worn pack of Slop Packs in a grave of Slop Graves. Here, as {@link Step} is not for others. */
public final class PackInGraveGameTest implements FabricGameTest {
    private static final class Crash extends Error {
        private static final long serialVersionUID = 1;
    }

    private static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(
                        helper.getLevel().getServer(),
                        helper.getLevel(),
                        profile,
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    /** Wears an open Coffin with 40 apples, 20 of which hang on the cursor. */
    private static ServerPlayer wearing(GameTestHelper helper) {
        ServerPlayer player = join(helper, new GameProfile(UUID.randomUUID(), "packed"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
        WornPacks.wear(player, new ItemStack(PackItems.item(PackKind.NETHERITE)));
        player.getInventory().setItem(9, new ItemStack(Items.APPLE, 40));
        PackMenu.openWorn(player);
        player.containerMenu.quickMoveStack(player, PackKind.NETHERITE.ordinal() * 9 + 9);
        helper.assertTrue(apples(WornPacks.worn(player)) == 40, "Not in the pack");
        Moves.save(player);
        player.containerMenu.clicked(0, 1, ClickType.PICKUP, player);
        return player;
    }

    private static int apples(ItemStack stack) {
        int inside =
                PackContents.of(stack)
                        .copies()
                        .filter(one -> one.is(Items.APPLE))
                        .mapToInt(ItemStack::getCount)
                        .sum();
        return inside + (stack.is(Items.APPLE) ? stack.getCount() : 0);
    }

    private static List<Grave> graves(ServerPlayer player) {
        return Graves.of(player.server, player.getUUID());
    }

    private static ServerPlayer rise(ServerPlayer player) {
        return player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
    }

    /**
     * All packs and apples there are: on the back, in the inventory, in graves and lying around.
     */
    private static void whole(GameTestHelper helper, ServerPlayer player, String when) {
        var inventory = player.getInventory();
        List<ItemStack> all =
                Stream.of(
                                Stream.of(WornPacks.worn(player)),
                                inventory.items.stream(),
                                graves(player).stream().flatMap(one -> one.items().stream()),
                                helper
                                        .getLevel()
                                        .getEntitiesOfClass(
                                                ItemEntity.class, helper.getBounds().inflate(3))
                                        .stream()
                                        .map(ItemEntity::getItem))
                        .flatMap(one -> one)
                        .toList();
        long packs = all.stream().filter(one -> one.getItem() instanceof PackItem).count();
        int apples = all.stream().mapToInt(PackInGraveGameTest::apples).sum();
        helper.assertTrue(packs == 1, packs + " packs " + when);
        helper.assertTrue(apples == 40, apples + " apples " + when);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void backOntoTheBack(GameTestHelper helper) {
        ServerPlayer player = wearing(helper);
        try {
            player.kill();
            whole(helper, player, "after the death");
            helper.assertTrue(WornPacks.worn(player).isEmpty(), "Still worn");
            player = rise(player);
            // With no room in the inventory: the back is free.
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            Graves.give(player, graves(player).getFirst().id());
            helper.assertTrue(apples(WornPacks.worn(player)) == 20, "Not back as it was");
            whole(helper, player, "after taking");
        } finally {
            end(player);
        }
        helper.succeed();
    }

    /** Another pack is worn by then, which stays. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void intoTheInventoryIfTheBackIsTaken(GameTestHelper helper) {
        ServerPlayer player = wearing(helper);
        try {
            player.kill();
            player = rise(player);
            WornPacks.wear(player, new ItemStack(PackItems.item(PackKind.LEATHER)));
            Graves.give(player, graves(player).getFirst().id());
            helper.assertTrue(
                    WornPacks.worn(player).is(PackItems.item(PackKind.LEATHER)), "Swapped");
            helper.assertTrue(
                    player.getInventory().countItem(PackItems.item(PackKind.NETHERITE)) == 1,
                    "Not in the inventory");
            WornPacks.wear(player, ItemStack.EMPTY);
            whole(helper, player, "after taking");
        } finally {
            end(player);
        }
        helper.succeed();
    }

    private static void end(ServerPlayer player) {
        var server = player.server;
        graves(player).forEach(one -> GraveStore.of(server).put(empty(server, one.id())));
        server.getPlayerList().remove(player);
    }

    private static GraveRecord empty(net.minecraft.server.MinecraftServer server, UUID id) {
        GraveRecord grave = GraveStore.of(server).find(id);
        return grave.with(grave.state(), List.of(), 0, List.of());
    }

    /** The server dies at this step and starts again from what is on disk. */
    private static ServerPlayer crash(
            GameTestHelper helper, Step step, ServerPlayer player, Runnable during)
            throws IOException {
        Path file =
                player.server
                        .getWorldPath(LevelResource.PLAYER_DATA_DIR)
                        .resolve(player.getStringUUID() + ".dat");
        boolean crashed = false;
        byte[][] saved = new byte[1][];
        Step.test =
                now -> {
                    if (now == step) {
                        try {
                            saved[0] = Files.readAllBytes(file);
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                        throw new Crash();
                    }
                };
        try {
            during.run();
        } catch (Crash e) {
            crashed = true;
        } finally {
            Step.test = now -> {};
        }
        helper.assertTrue(crashed, step + " never came");
        player.server.getPlayerList().remove(player);
        Files.write(file, saved[0]);
        GraveStore.forget();
        return join(helper, player.getGameProfile());
    }

    private static void crash(GameTestHelper helper, Step step, boolean death, boolean happened) {
        ServerPlayer player = wearing(helper);
        try {
            if (death) {
                ServerPlayer dying = player;
                player = crash(helper, step, player, dying::kill);
            } else {
                player.kill();
                ServerPlayer taking = rise(player);
                Moves.save(taking);
                UUID grave = graves(taking).getFirst().id();
                player = crash(helper, step, taking, () -> Graves.give(taking, grave));
            }
            whole(helper, player, "after " + step);
            boolean worn = death != happened;
            helper.assertTrue(
                    WornPacks.worn(player).isEmpty() != worn, "The wrong side has it: " + step);
            helper.assertTrue(graves(player).size() == (worn ? 0 : 1), "Graves after " + step);
            if (!worn) {
                player = death ? rise(player) : player;
                Graves.give(player, graves(player).getFirst().id());
                helper.assertTrue(!WornPacks.worn(player).isEmpty(), "Not back: " + step);
                whole(helper, player, "at the end of " + step);
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        } finally {
            end(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashAtAnyStep(GameTestHelper helper) {
        crash(helper, Step.DEATH_WRITTEN, true, false);
        crash(helper, Step.DEATH_ON_PLAYER, true, false);
        crash(helper, Step.DEATH_DONE, true, true);
        crash(helper, Step.TAKE_WRITTEN, false, false);
        crash(helper, Step.TAKE_ON_PLAYER, false, false);
        crash(helper, Step.TAKE_PLAYER_SAVED, false, true);
        crash(helper, Step.TAKE_DONE, false, true);
        helper.succeed();
    }
}
