package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemAbilityGameTest implements FabricGameTest {
    private static final String CUT = "slop_combat:passing_cut";
    private static final String SPELL = "slop_weapons:skill/effect/slop_testbed/mend";
    private static final String SHADE = "slop_weapons:skill/gem/slop_weapons/left_behind_shade";

    private static ItemStack sword(String fields) {
        var json =
                JsonParser.parseString(
                        """
                        {"score":0.4,"rarity":"slop_weapons:epic","material":"slop_weapons:amethyst",
                         "blade":"slop_weapons:straight_blade","handle":"slop_weapons:short_grip",
                        """
                                + fields
                                + "}");
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        return stack;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer hold(GameTestHelper helper, ItemStack sword) {
        var player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setOnGround(true);
        player.setHealth(6);
        return player;
    }

    private static void slots(GameTestHelper helper, ServerPlayer player, String... expected) {
        var ids =
                AbilityData.slots(player).stream()
                        .map(slot -> slot.orElseThrow().toString())
                        .toList();
        helper.assertTrue(ids.equals(List.of(expected)), "Wrong slots " + ids);
    }

    private static boolean press(ServerPlayer player, int number, int slot) {
        return PlayerMoves.input(
                player,
                new InputMessage(number, InputMessage.Kind.ABILITY, Steering.NONE.code(), slot));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void baseSpellAndShadeChainIndependently(GameTestHelper helper) {
        var sword =
                sword(
                        """
                        "spell":"slop_testbed:mend","gems":["slop_weapons:left_behind_shade"]
                        """);
        var player = hold(helper, sword);
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                sword(
                        """
                        "named":"slop_weapons:zergit","spell":"slop_testbed:mend",
                        "gems":["slop_weapons:left_behind_shade"]
                        """));
        slots(helper, player, CUT, "slop_weapons:overrun", SPELL, SHADE);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        slots(helper, player, CUT, SPELL, SHADE);
        helper.assertTrue(press(player, 1, 2) && player.getHealth() == 8, "The spell did not heal");
        ActiveGems.wornSkill(player);
        helper.assertTrue(Shade.state(player).isEmpty(), "Spell or armor key left a shade");
        helper.assertTrue(press(player, 2, 3) && Shade.state(player).isPresent(), "No shade");
        helper.assertTrue(!press(player, 3, 2), "Ignored the spell cooldown");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        slots(helper, player, CUT, "slop_combat:answer", "slop_combat:feint");
        var previousShade = Shade.state(player);
        helper.assertTrue(press(player, 4, 3), "Feint refused");
        helper.assertValueEqual(Shade.state(player), previousShade, "Off hand answered");
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldSwordNeedsNoSpellOrAbilityFields(GameTestHelper helper) {
        var sword = sword("\"gems\":[\"slop_weapons:left_behind_shade\"]");
        var original = sword.copy();
        var player = hold(helper, sword);
        slots(helper, player, CUT, SHADE);
        helper.assertTrue(
                press(player, 1, 2) && Shade.state(player).isPresent(), "Old shade asleep");
        helper.assertTrue(ItemStack.matches(original, sword), "Rewrote old item");
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                sword(
                        """
                        "spell":"slop_weapons:echo","gems":["slop_weapons:blood_debt"]
                        """));
        slots(helper, player, CUT);
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldUsePackGetsItsOwnKey(GameTestHelper helper) {
        var player =
                hold(
                        helper,
                        sword(
                                """
                                "spell":"slop_testbed:mend","effects":[{"id":"slop_testbed:old_use","share":0.1}],
                                "gems":["slop_weapons:left_behind_shade"]
                                """));
        slots(helper, player, CUT, SPELL, "slop_weapons:skill/effect/slop_testbed/old_use", SHADE);
        helper.assertTrue(
                press(player, 1, 3) && player.getHealth() == 7, "V fired the wrong effect");
        helper.assertTrue(press(player, 2, 2) && player.getHealth() == 9, "V effects shared a key");
        helper.assertTrue(
                press(player, 3, 4) && Shade.state(player).isPresent(), "Fourth key lost");
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }
}
