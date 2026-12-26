package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The operators' commands for free pieces, which work without the setting. */
public final class ShellCommandGameTest implements FabricGameTest {
    /** What a command came to: its number, or -1 if it can't be read, and what it said. */
    private record Answer(int result, String said) {}

    private static Answer run(ServerPlayer player, int permission, String command) {
        List<String> said = new ArrayList<>();
        CommandSource heard =
                new CommandSource() {
                    @Override
                    public void sendSystemMessage(Component message) {
                        said.add(message.getString());
                    }

                    @Override
                    public boolean acceptsSuccess() {
                        return true;
                    }

                    @Override
                    public boolean acceptsFailure() {
                        return true;
                    }

                    @Override
                    public boolean shouldInformAdmins() {
                        return false;
                    }
                };
        try {
            int result =
                    player.server
                            .getCommands()
                            .getDispatcher()
                            .execute(
                                    command,
                                    player.createCommandSourceStack()
                                            .withSource(heard)
                                            .withPermission(permission));
            return new Answer(result, String.join("\n", said));
        } catch (CommandSyntaxException e) {
            return new Answer(-1, e.getMessage());
        }
    }

    private static Answer run(ServerPlayer player, String command) {
        return run(player, 2, command);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void assemblePutsFourPiecesOn(GameTestHelper helper) {
        helper.assertFalse(ArmorConfig.file().get().freePieces(), "The setting is on");
        ServerPlayer player = ShellGameTest.player(helper);
        for (int form : new int[] {1, 3, 5}) {
            boolean lined = form == 5;
            Answer answer =
                    run(
                            player,
                            "sloparmor assemble slop_armor:mail slop_core:bone slop_armor:"
                                    + List.of("common", "uncommon", "rare", "epic", "legendary")
                                            .get(form - 1)
                                    + (lined ? " slop_armor:marrow_fat" : ""));
            helper.assertTrue(
                    answer.result == 1 && answer.said.contains("Bone Mail"), "Said " + answer);
            Fit fit =
                    new Fit(
                            SlopArmor.id("mail"),
                            MaterialFamily.BONE,
                            lined ? Optional.of(SlopArmor.id("marrow_fat")) : Optional.empty());
            for (ShellArmor piece : Shells.PIECES) {
                ItemStack worn = player.getItemBySlot(piece.getEquipmentSlot());
                helper.assertTrue(
                        worn.is(piece) && ShellArmor.fit(worn).equals(fit),
                        piece + " is " + ShellArmor.fit(worn));
                near(helper, Armor.tier(worn), 3, piece + ": tier");
                near(helper, Armor.form(worn, player.registryAccess()), form, piece + ": form");
            }
        }
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void assembleRefusesWhatItDoesNotKnow(GameTestHelper helper) {
        ServerPlayer player = ShellGameTest.player(helper);
        for (String[] bad :
                new String[][] {
                    {"slop_armor:nothing slop_core:bone slop_armor:rare", "No such cut"},
                    {"slop_armor:mail slop_core:nothing slop_armor:rare", "No such material"},
                    {
                        "slop_armor:mail slop_core:bone slop_armor:rare slop_armor:nothing",
                        "No such lining"
                    },
                    {
                        "slop_armor:mail slop_core:bone slop_armor:nothing",
                        "There is no such rarity"
                    },
                    {"slop_armor:mail slop_core:bone 3", "There is no such rarity"}
                }) {
            Answer answer = run(player, "sloparmor assemble " + bad[0]);
            helper.assertTrue(
                    answer.result == 0 && answer.said.equals(bad[1]), bad[0] + ": " + answer);
        }
        for (String unread :
                List.of(
                        "",
                        " slop_armor:mail",
                        " slop_armor:mail slop_core:bone",
                        " slop_armor:mail slop_core:bone slop_armor:RARE",
                        " slop_armor:MAIL slop_core:bone slop_armor:rare")) {
            helper.assertTrue(
                    run(player, "sloparmor assemble" + unread).result == -1,
                    "It took \"" + unread + "\"");
        }
        helper.assertTrue(
                run(player, 0, "sloparmor assemble slop_armor:mail slop_core:bone slop_armor:rare")
                                .result
                        == -1,
                "Anyone may use it");
        for (ShellArmor piece : Shells.PIECES) {
            helper.assertTrue(
                    player.getItemBySlot(piece.getEquipmentSlot()).isEmpty(), "Wears " + piece);
        }
        ShellGameTest.done(helper, player);
    }

    private static void hold(ServerPlayer player, ItemStack main, ItemStack off) {
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void refitShellTakesItsPriceOrNothing(GameTestHelper helper) {
        ServerPlayer player = ShellGameTest.player(helper);
        ItemStack free =
                Shells.create(
                        helper.getLevel().registryAccess(),
                        Shells.HELMET,
                        new Fit.Parts(SlopArmor.id("plate"), MaterialFamily.METAL),
                        Optional.empty(),
                        3);
        ItemStack set = Shells.create(Shells.HELMET, SlopArmor.id("rift_set"), Optional.empty(), 3);
        ItemStack bones = new ItemStack(Items.BONE, 9);

        hold(player, free.copy(), bones.copy());
        Answer answer = run(player, "sloparmor refit shell slop_armor:mail");
        helper.assertTrue(
                answer.result == 1 && answer.said.contains("Bone Mail"), "Said " + answer);
        helper.assertTrue(
                ShellArmor.fit(player.getMainHandItem())
                        .equals(
                                new Fit(
                                        SlopArmor.id("mail"),
                                        MaterialFamily.BONE,
                                        Optional.empty())),
                "It is " + ShellArmor.fit(player.getMainHandItem()));
        near(helper, player.getOffhandItem().getCount(), 3, "Bones left");

        record Bad(ItemStack main, ItemStack off, String cut) {}
        for (Bad bad :
                List.of(
                        new Bad(ItemStack.EMPTY, bones, "mail"),
                        new Bad(new ItemStack(Items.IRON_HELMET), bones, "mail"),
                        new Bad(set, bones, "mail"),
                        new Bad(free, bones, "nothing"),
                        new Bad(free, bones.copyWithCount(5), "mail"),
                        new Bad(free, ItemStack.EMPTY, "mail"),
                        new Bad(free, new ItemStack(Items.DIRT, 9), "mail"),
                        new Bad(free, new ItemStack(Items.IRON_INGOT, 9), "plate"))) {
            hold(player, bad.main.copy(), bad.off.copy());
            Answer refused = run(player, "sloparmor refit shell slop_armor:" + bad.cut);
            helper.assertTrue(
                    refused.result == 0
                            && !refused.said.isEmpty()
                            && !refused.said.contains("slop_armor."),
                    bad + ": " + refused);
            helper.assertTrue(
                    ItemStack.matches(player.getMainHandItem(), bad.main)
                            && ItemStack.matches(player.getOffhandItem(), bad.off),
                    bad + " changed something");
        }
        helper.assertTrue(run(player, "sloparmor refit shell").result == -1, "Without a cut");
        ShellGameTest.done(helper, player);
    }
}
