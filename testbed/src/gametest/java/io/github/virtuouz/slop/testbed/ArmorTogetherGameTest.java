package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.gem.Coffin;
import io.github.virtuouz.slop.armor.impl.gem.GallowsThread;
import io.github.virtuouz.slop.armor.impl.gem.PatientShell;
import io.github.virtuouz.slop.bosses.possession.PossessionTypes;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
                new LootRequest(new ScoreRange(170, 265), type, Optional.empty(), Optional.empty()),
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

    @GameTest(template = EMPTY_STRUCTURE)
    public void sneakingAndTheSkillKeyAreTheThreadsAlone(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        try {
            gems(
                    player,
                    EquipmentSlot.MAINHAND,
                    Items.IRON_SWORD,
                    "slop_weapons:left_behind_shade");
            gems(player, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE, "slop_armor:gallows_thread");
            player.setOnGround(true);
            player.setXRot(0);
            player.setYRot(0);
            helper.setBlock(new BlockPos(4, 3, 7), Blocks.STONE);
            player.setShiftKeyDown(true);
            ActiveGems.skill(player);
            helper.assertTrue(GallowsThread.pulls(player), "The thread doesn't pull");
            helper.assertTrue(Shade.state(player).isEmpty(), "One press left a shade too");
            player.setShiftKeyDown(false);
            ActiveGems.skill(player);
            helper.assertTrue(Shade.state(player).isPresent(), "No shade without sneaking");
            player.setShiftKeyDown(true);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            helper.assertFalse(ActiveGems.sneakSkill(player), "Kept without the gem");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aSwingAtNothingBreaksThePlatesAndASleeperCantSwing(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        gems(
                player,
                EquipmentSlot.CHEST,
                Items.IRON_CHESTPLATE,
                "slop_armor:patient_shell",
                "slop_armor:coffin_sleep");
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(
                75,
                () -> {
                    helper.assertTrue(PatientShell.plates(player) == 1, "No plate");
                    helper.assertTrue(Coffin.sleep(player), "Doesn't sleep");
                    helper.assertFalse(
                            Swings.attack(player, 1, AttackMessage.LIGHT), "Swings in their sleep");
                    helper.assertTrue(PatientShell.plates(player) == 1, "Refused, but it counted");
                });
        helper.runAfterDelay(
                125,
                () -> {
                    helper.assertTrue(
                            Swings.attack(player, 2, AttackMessage.LIGHT), "Can't swing awake");
                    helper.assertTrue(PatientShell.plates(player) == 0, "The plates hold");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    /** Puts on something legendary with these gems. */
    private static void gems(ServerPlayer player, EquipmentSlot slot, Item item, String... gems) {
        String mod = slot == EquipmentSlot.MAINHAND ? "slop_weapons" : "slop_armor";
        ItemStack stack = new ItemStack(item);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    CompoundTag roll = new CompoundTag();
                    roll.putString("rarity", mod + ":legendary");
                    ListTag list = new ListTag();
                    for (String gem : gems) {
                        list.add(StringTag.valueOf(gem));
                    }
                    roll.put("gems", list);
                    tag.put(mod + ":roll", roll);
                });
        player.setItemSlot(slot, stack);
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
