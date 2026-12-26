package io.github.virtuouz.slop.weapons.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Which of its five drawings a weapon has. */
public final class FormGameTest implements FabricGameTest {
    private static final List<String> RARITIES =
            List.of("common", "uncommon", "rare", "epic", "legendary");

    /** A sword as it is stored, with more in front of the closing brace. */
    private static ItemStack sword(HolderLookup.Provider registries, double score, String more) {
        String json =
                ("{'score':%s,'material':'slop_weapons:bone',"
                                + "'blade':'slop_weapons:straight_blade',"
                                + "'handle':'slop_weapons:short_grip'%s}")
                        .formatted(score, more);
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.TYPE
                        .codecOrThrow()
                        .parse(
                                registries.createSerializationContext(JsonOps.INSTANCE),
                                JsonParser.parseString(json))
                        .getOrThrow());
        Weapons.refresh(stack, registries);
        return stack;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theRarityGivesTheFormAndTheScoreDoesNot(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (double score : new double[] {0.05, 0.95}) {
            ItemStack bare = sword(registries, score, "");
            helper.assertTrue(Weapons.form(bare, registries) == 1, "Without a rarity");
            for (int i = 0; i < 5; i++) {
                ItemStack sword =
                        sword(
                                registries,
                                score,
                                ",'rarity':'slop_weapons:" + RARITIES.get(i) + "'");
                helper.assertTrue(
                        Weapons.form(sword, registries) == i + 1,
                        RARITIES.get(i) + " has form " + Weapons.form(sword, registries));
                helper.assertTrue(
                        sword.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                .equals(bare.get(DataComponents.ATTRIBUTE_MODIFIERS)),
                        "The form changes numbers");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPacksOwnRarityChooses(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // One says it, one leaves it out, one isn't there any more.
        Map<String, Integer> forms = Map.of("heirloom", 4, "formless", 3, "lost", 1);
        forms.forEach((name, form) -> {
            ItemStack sword = sword(registries, 0.5, ",'rarity':'slop_weapons_test:" + name + "'");
            helper.assertTrue(
                    Weapons.form(sword, registries) == form,
                    name + " has form " + Weapons.form(sword, registries));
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
            ItemStack weapon = sword(registries, 0.5, ",'rarity':'slop_weapons:legendary'");
            Map<String, Integer> seen = new HashMap<>();
            Set<Boolean> ways = new HashSet<>();
            for (int i = 0; i < 100; i++) {
                helper.setBlock(at, Blocks.ANVIL);
                player.experienceLevel = 100;
                int before = Weapons.form(weapon, registries);
                menu.getSlot(0).set(weapon);
                menu.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                ItemStack preview = menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
                helper.assertTrue(
                        !preview.isEmpty() && Weapons.form(preview, registries) == 1,
                        "The preview has form " + Weapons.form(preview, registries));
                menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                weapon = menu.getCarried().copy();
                menu.setCarried(ItemStack.EMPTY);
                int after = Weapons.form(weapon, registries);
                seen.put(Weapons.data(weapon).rarity().orElseThrow().getPath(), after);
                if (after != before) {
                    ways.add(after > before);
                }
            }
            helper.assertTrue(ways.size() == 2, "Only grander or only plainer");
            seen.forEach((rarity, form) ->
                    helper.assertTrue(
                            RARITIES.indexOf(rarity) + 1 == form, rarity + " has form " + form));
        } finally {
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
