package io.github.virtuouz.slop.armor.test;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Which of its five drawings a piece of our own armor has. */
public final class FormGameTest implements FabricGameTest {
    private static final ResourceLocation BONE = SlopArmor.id("bone_set");
    private static final List<String> RARITIES =
            List.of("common", "uncommon", "rare", "epic", "legendary");

    private static ItemStack piece(ShellArmor piece, int tier, Optional<ResourceLocation> rarity) {
        ItemStack stack = Shells.create(piece, BONE, Optional.empty(), tier);
        if (tier > 3 || rarity.isPresent()) {
            new ArmorRoll(
                            Optional.of(tier).filter(raised -> raised > 3),
                            rarity,
                            List.of(),
                            List.of())
                    .write(stack);
        }
        return stack;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachPieceFollowsItsOwnRarityAndNotItsTier(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (ShellArmor piece : Shells.PIECES) {
            for (int tier = 1; tier <= 5; tier++) {
                int plain = Armor.form(piece(piece, tier, Optional.empty()), registries);
                helper.assertTrue(plain == 1, "Without a rarity: " + plain);
                for (int i = 0; i < 5; i++) {
                    ItemStack stack =
                            piece(piece, tier, Optional.of(SlopArmor.id(RARITIES.get(i))));
                    helper.assertTrue(
                            Armor.form(stack, registries) == i + 1,
                            RARITIES.get(i) + " has form " + Armor.form(stack, registries));
                    helper.assertTrue(Armor.tier(stack) == tier, "The rarity changes the tier");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPacksOwnRarityChooses(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // One says it, one leaves it out, one isn't there any more.
        Map.of("heirloom", 4, "formless", 3, "lost", 1)
                .forEach((name, form) -> {
                    var id = ResourceLocation.fromNamespaceAndPath("slop_armor_test", name);
                    int has = Armor.form(piece(Shells.HELMET, 2, Optional.of(id)), registries);
                    helper.assertTrue(has == form, name + " has form " + has);
                });
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void anAnvilChangesTheFormAndItsPreviewTellsNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.getRandom().setSeed(335);
            var registries = player.registryAccess();
            var menu =
                    new AnvilMenu(
                            1,
                            player.getInventory(),
                            ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(at)));
            ItemStack boots = piece(Shells.BOOTS, 2, Optional.of(SlopArmor.id("legendary")));
            Set<Boolean> ways = new HashSet<>();
            for (int i = 0; i < 100; i++) {
                helper.setBlock(at, Blocks.ANVIL);
                player.experienceLevel = 100;
                int before = Armor.form(boots, registries);
                menu.getSlot(0).set(boots);
                menu.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                ItemStack preview = menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
                helper.assertTrue(
                        !preview.isEmpty() && Armor.form(preview, registries) == 1,
                        "The preview has form " + Armor.form(preview, registries));
                menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                boots = menu.getCarried().copy();
                menu.setCarried(ItemStack.EMPTY);
                int after = Armor.form(boots, registries);
                String rarity = Armor.rarityOf(boots).orElseThrow().getPath();
                helper.assertTrue(
                        RARITIES.indexOf(rarity) + 1 == after, rarity + " has form " + after);
                if (after != before) {
                    ways.add(after > before);
                }
            }
            helper.assertTrue(ways.size() == 2, "Only grander or only plainer");
        } finally {
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandsTakeARarity(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            run(helper, player, "sloparmor wear slop_armor:bone_set slop_armor:fabled");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "Unknown");
            run(helper, player, "sloparmor wear slop_armor:bone_set slop_armor:epic");
            for (ShellArmor piece : Shells.PIECES) {
                ItemStack worn = player.getItemBySlot(piece.getEquipmentSlot());
                helper.assertTrue(
                        Armor.form(worn, player.registryAccess()) == 4 && Armor.tier(worn) == 3,
                        "Wears " + worn + worn.getComponentsPatch());
            }
            run(helper, player, "sloparmor give 115-130 slop_armor:feet slop_armor:fabled");
            helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "Unknown");
            run(helper, player, "sloparmor give 115-130 slop_armor:feet slop_armor:legendary");
            ItemStack given = player.getInventory().getItem(0);
            helper.assertTrue(
                    Armor.rarityOf(given).equals(Optional.of(SlopArmor.id("legendary"))),
                    "Given " + given + given.getComponentsPatch());
        } finally {
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void run(GameTestHelper helper, ServerPlayer player, String command) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(2), command);
    }
}
