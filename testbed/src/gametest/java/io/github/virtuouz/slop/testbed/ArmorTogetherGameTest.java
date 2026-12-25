package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.bosses.possession.PossessionTypes;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Slop Armor next to the mods it shares the core with. */
public final class ArmorTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void armorComesNextToWeaponsAndNeverInstead(GameTestHelper helper) {
        int armor = 0;
        for (int i = 0; i < 2000; i++) {
            List<ItemStack> reward = ask(helper, Optional.empty());
            helper.assertTrue(reward.getFirst().has(WeaponComponent.TYPE), "No weapon: " + reward);
            for (ItemStack extra : reward.subList(1, reward.size())) {
                armor++;
                helper.assertTrue(Armor.tier(extra) >= 4, "Added " + extra);
            }
            List<ItemStack> boots = ask(helper, Optional.of(SlopArmor.id("feet")));
            helper.assertTrue(
                    boots.size() == 1 && Armor.tier(boots.getFirst()) >= 4, "Asked: " + boots);
        }
        // One in ten.
        helper.assertTrue(armor > 110 && armor < 300, "Armor " + armor + " of 2000");
        helper.succeed();
    }

    private static List<ItemStack> ask(GameTestHelper helper, Optional<ResourceLocation> type) {
        return LootRequests.create(
                new LootRequest(4, 5, type, Optional.empty(), Optional.empty()),
                helper.getLevel(),
                null,
                helper.getLevel().getRandom());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPossessedPlayerCountsAsHeld(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        // Whoever is alone is never possessed.
        ServerPlayer other = join(helper);
        try {
            helper.assertFalse(Held.is(player), "Held too early");
            Possessions.Result result =
                    Possessions.possess(player, null, PossessionTypes.get(PossessionTypes.DEFAULT));
            helper.assertTrue(result == Possessions.Result.POSSESSED, "" + result);
            helper.assertTrue(Held.is(player) && !Held.is(other), "Not held");
            Possessions.release(player);
            helper.assertFalse(Held.is(player), "Still held");
        } finally {
            Possessions.release(player);
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.getLevel().getServer().getPlayerList().remove(other);
        }
        helper.succeed();
    }

    /** The game's mock player always counts as creative, and those can't be possessed. */
    private static ServerPlayer join(GameTestHelper helper) {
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
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
        return player;
    }
}
