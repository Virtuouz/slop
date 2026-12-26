package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The trims of Slop Bosses with what Slop Armor makes of them and the rolls of Slop Combat. */
public final class BossTrimRollGameTest implements FabricGameTest {
    private static final List<Item> IRON =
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

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "trim-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        return player;
    }

    private static void wear(ServerPlayer player, String boss) {
        var registries = player.registryAccess();
        var trim =
                new ArmorTrim(
                        registries
                                .registryOrThrow(Registries.TRIM_MATERIAL)
                                .getHolderOrThrow(
                                        ResourceKey.create(
                                                Registries.TRIM_MATERIAL,
                                                ResourceLocation.parse("gold"))),
                        registries
                                .registryOrThrow(Registries.TRIM_PATTERN)
                                .getHolderOrThrow(
                                        ResourceKey.create(
                                                Registries.TRIM_PATTERN,
                                                ResourceLocation.fromNamespaceAndPath(
                                                        "slop_bosses", boss))));
        for (int i = 0; i < 4; i++) {
            ItemStack stack = new ItemStack(IRON.get(i));
            stack.set(DataComponents.TRIM, trim);
            player.setItemSlot(SLOTS.get(i), stack);
        }
        player.doTick();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aRealRollLightsTheFireAndItsEndTheRing(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        ServerPlayer player = player(helper, new Vec3(4, 2, 4));
        for (String boss :
                List.of("aveline", "celophane", "ondine", "frater", "bula", "morwenna")) {
            wear(player, boss);
            int step =
                    Trims.step(player, ResourceLocation.fromNamespaceAndPath("slop_bosses", boss));
            helper.assertTrue(step >= 4, boss + " is at " + step);
        }
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 4));
        helper.runAfterDelay(
                5,
                () -> {
                    player.setOnGround(true);
                    helper.assertTrue(Rolls.roll(player, 1, 0, 2), "Roll refused");
                    helper.assertTrue(gets(husk, player), "A ring before the roll is over");
                });
        helper.runAfterDelay(
                30,
                () -> {
                    helper.assertTrue(!Rolls.isRolling(player), "It rolls on");
                    helper.assertTrue(!gets(husk, player), "No ring");
                    player.server.getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    /** Whether a mob comes from the side to where only a ring would stop it. */
    private static boolean gets(Mob husk, ServerPlayer player) {
        husk.setPos(player.position().add(-3.9, 0, 0));
        for (int i = 0; i < 20; i++) {
            husk.move(MoverType.SELF, new Vec3(0.12, 0, 0));
        }
        return husk.getX() > player.getX() - 2;
    }
}
