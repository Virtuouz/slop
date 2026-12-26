package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.armor.impl.trim.WornTrims;
import io.github.virtuouz.slop.bosses.possession.PossessionTypes;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.downed.api.GettingUp;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Slop Downed next to the other mods, which only know it through the core. */
public final class DownedTogetherGameTest implements FabricGameTest {
    private static final ResourceLocation UP = ResourceLocation.parse("slop_testbed:up");

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
    public void whoeverIsDownNeitherSwingsNorBlocksNorRollsNorUsesGems(GameTestHelper helper) {
        ServerPlayer player = join(helper, 3);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                sword,
                tag -> {
                    CompoundTag roll = new CompoundTag();
                    roll.putString("rarity", "slop_weapons:legendary");
                    ListTag gems = new ListTag();
                    gems.add(StringTag.valueOf("slop_weapons:left_behind_shade"));
                    roll.put("gems", gems);
                    tag.put("slop_weapons:roll", roll);
                });
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        player.setOnGround(true);
        helper.assertTrue(ActiveGems.of(player).size() == 1, "The gem doesn't work standing");
        strike(player, player.damageSources().cactus());
        helper.assertTrue(player.isAlive() && Downed.is(player), "Not down");
        helper.assertFalse(Swings.attack(player, 1, AttackMessage.LIGHT), "Swings");
        helper.assertFalse(Blocks.raise(player, 1), "Blocks");
        helper.assertFalse(Rolls.roll(player, 1, 1, 0), "Rolls");
        helper.assertTrue(ActiveGems.of(player).isEmpty(), "A gem works");
        ActiveGems.skill(player);
        helper.assertTrue(Shade.state(player).isEmpty(), "The skill key works");
        helper.assertTrue(
                WornTrims.of(player).isEmpty() && WornTrims.gear(player).isEmpty(), "Trims");
        GettingUp.now(player, UP, player, 1);
        helper.assertTrue(Swings.attack(player, 2, AttackMessage.LIGHT), "Can't swing standing");
        leave(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theGreatBeamsAndDoomKillForGood(GameTestHelper helper) {
        for (String type : new String[] {"great_beam", "celophane_light", "doom"}) {
            ServerPlayer player = join(helper, 3);
            strike(player, source(player, "slop_bosses:" + type));
            helper.assertTrue(player.isDeadOrDying(), type + " only brought them down");
            leave(player);
        }
        ServerPlayer player = join(helper, 3);
        strike(player, source(player, "slop_bosses:black_flame"));
        helper.assertTrue(player.isAlive() && Downed.is(player), "Every other attack kills too");
        leave(player);
        helper.succeed();
    }

    // Alone, as the players of other tests are company too.
    @GameTest(template = EMPTY_STRUCTURE, batch = "downed_possessed")
    public void thePossessedDieAndTheDownedArentPossessed(GameTestHelper helper) {
        ServerPlayer player = join(helper, 3);
        ServerPlayer other = join(helper, 5);
        try {
            strike(other, other.damageSources().cactus());
            var type = PossessionTypes.get(PossessionTypes.DEFAULT);
            helper.assertTrue(
                    Possessions.possess(other, null, type) == Possessions.Result.NOT_POSSIBLE,
                    "Took over somebody who is down");
            helper.assertTrue(
                    Possessions.possess(player, null, type) == Possessions.Result.ALONE,
                    "Somebody who is down counts as company");
            GettingUp.now(other, UP, other, 1);
            helper.assertTrue(
                    Possessions.possess(player, null, type) == Possessions.Result.POSSESSED,
                    "Not possessed");
            LivingEntity body = Possessions.body(player);
            body.invulnerableTime = 0;
            body.hurt(body.damageSources().cactus(), 1000);
            helper.assertTrue(player.isDeadOrDying() && !Downed.is(player), "Down while possessed");
        } finally {
            Possessions.release(player);
            leave(player);
            leave(other);
        }
        helper.succeed();
    }

    private static DamageSource source(ServerPlayer player, String type) {
        return new DamageSource(
                player.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.DAMAGE_TYPE, ResourceLocation.parse(type))));
    }

    private static void strike(ServerPlayer player, DamageSource source) {
        player.invulnerableTime = 0;
        player.hurt(source, 1000);
    }

    private static void leave(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }

    private static ServerPlayer join(GameTestHelper helper, double x) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "falls"), false);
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
        player.setPos(helper.absoluteVec(new Vec3(x, 2, 4)));
        // Nothing hurts a player in their first three seconds.
        for (int i = 0; i < 61; i++) {
            player.tick();
        }
        return player;
    }
}
