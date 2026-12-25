package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/** Which size a weapon is held at. */
public final class SizeGameTest implements FabricGameTest {
    // Large at tier V, which has a little on top.
    private static final double TOP = 1.35 * 1.075;

    @GameTest(template = EMPTY_STRUCTURE)
    public void theHighTiersOfSwordAndHammerAreLarge(GameTestHelper helper) {
        for (int tier = 1; tier <= 5; tier++) {
            for (Item item : List.of(WeaponItems.SWORD, WeaponItems.HAMMER)) {
                expect(helper, weapon(item, tier), tier < 4 ? null : tier == 4 ? 1.35 : TOP);
            }
            expect(helper, weapon(WeaponItems.DAGGER, tier), null);
        }
        // From a plain /give, and from before there were sizes.
        expect(helper, new ItemStack(WeaponItems.SWORD), null);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theItemsOwnSizeCountsFirst(GameTestHelper helper) {
        expect(helper, sized(weapon(WeaponItems.SWORD, 1), "slop_weapons:huge"), 1.7);
        expect(helper, sized(weapon(WeaponItems.SWORD, 1), "large"), 1.35);
        expect(helper, sized(weapon(WeaponItems.DAGGER, 5), "large"), 1.25 * 1.075);
        expect(helper, sized(weapon(WeaponItems.DAGGER, 5), "huge"), 1.5);
        expect(helper, sized(weapon(WeaponItems.HAMMER, 5), "slop_weapons:normal"), null);
        // A size that isn't there is normal, not the type's.
        expect(helper, sized(weapon(WeaponItems.SWORD, 5), "enormous"), null);
        expect(helper, sized(weapon(WeaponItems.SWORD, 5), "No Such Size"), null);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenSizeKeepsTheItem(GameTestHelper helper) throws Exception {
        CompoundTag saved =
                TagParser.parseTag(
                        "{id:\"slop_weapons:sword\",count:1,components:{\"slop_weapons:size\":5}}");
        ItemStack stack =
                ItemStack.parse(helper.getLevel().registryAccess(), saved).orElse(ItemStack.EMPTY);
        helper.assertTrue(stack.is(WeaponItems.SWORD), "The item is gone");
        expect(helper, stack, null);
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandSetsAndRemovesIt(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        ItemStack sword = weapon(WeaponItems.SWORD, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        command(helper, player, "slopweapons size huge");
        expect(helper, sword, 1.7);
        command(helper, player, "slopweapons size enormous");
        expect(helper, sword, 1.7);
        command(helper, player, "slopweapons size default");
        helper.assertTrue(!sword.has(WeaponComponent.SIZE), "Still set");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void namedWeaponsAndLootSetIt(GameTestHelper helper) {
        ItemStack dagger =
                LootRequests.create(
                                new LootRequest(
                                        1,
                                        1,
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(id("slop_weapons_test", "sized"))),
                                helper.getLevel(),
                                null,
                                helper.getLevel().getRandom())
                        .getFirst();
        expect(helper, dagger, 1.5);
        var server = helper.getLevel().getServer();
        List<ItemStack> loot =
                server.reloadableRegistries()
                        .getLootTable(
                                ResourceKey.create(
                                        Registries.LOOT_TABLE, id("slop_weapons_test", "sized")))
                        .getRandomItems(
                                new LootParams.Builder(helper.getLevel())
                                        .create(LootContextParamSets.EMPTY));
        helper.assertTrue(loot.size() == 1, "Loot " + loot);
        expect(helper, loot.getFirst(), 1.7);
        helper.succeed();
    }

    /** Some kinds are longer than others, whatever their tier. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aKindMayBeHeldLarger(GameTestHelper helper) {
        Item war = BuiltInRegistries.ITEM.get(id("slop_weapons_test", "war_sickle"));
        expect(helper, weapon(war, 1), 1.5);
        // On top of the tier's extra, or of a size.
        expect(helper, weapon(war, 4), 1.5 * 1.1F);
        expect(helper, weapon(war, 5), 1.5 * 1.35 * 1.075);
        expect(helper, sized(weapon(war, 1), "huge"), 1.5 * 1.7);
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, ItemStack stack, Double factor) {
        OptionalDouble got = Sizes.factor(stack, helper.getLevel().registryAccess());
        boolean right =
                factor == null
                        ? got.isEmpty()
                        : got.isPresent() && Math.abs(got.getAsDouble() - factor) < 1e-9;
        helper.assertTrue(
                right,
                stack
                        + " "
                        + Sizes.wanted(stack, helper.getLevel().registryAccess())
                        + ": expected "
                        + factor
                        + ", got "
                        + got);
    }

    private static ItemStack weapon(Item item, int tier) {
        double score = (tier - 1) / 5.0 + 0.1;
        if (Tiers.of(score) != tier) {
            throw new IllegalStateException("Score " + score + " is not tier " + tier);
        }
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                score,
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)));
        return stack;
    }

    private static ItemStack sized(ItemStack stack, String size) {
        stack.set(WeaponComponent.SIZE, size);
        return stack;
    }

    private static void command(GameTestHelper helper, ServerPlayer player, String command) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(2), command);
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
