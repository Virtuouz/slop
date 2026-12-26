package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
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
    @GameTest(template = EMPTY_STRUCTURE)
    public void theKindDecidesNotHowGoodTheWeaponIs(GameTestHelper helper) {
        for (double score : new double[] {0, 0.3, 0.7, 1}) {
            expect(helper, weapon(WeaponItems.HAMMER, score), 1.35);
            expect(helper, weapon(WeaponItems.SWORD, score), null);
            expect(helper, weapon(WeaponItems.DAGGER, score), null);
        }
        // From a plain /give.
        expect(helper, new ItemStack(WeaponItems.SWORD), null);
        helper.succeed();
    }

    /** Only the look goes by the size: a weapon of the same data does and reaches the same. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSizeChangesNothingButTheLook(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (Item item : List.of(WeaponItems.SWORD, WeaponItems.HAMMER, WeaponItems.DAGGER)) {
            ItemStack small = sized(weapon(item, 0.9), "normal");
            ItemStack huge = sized(weapon(item, 0.9), "huge");
            Weapons.refresh(small, registries);
            Weapons.refresh(huge, registries);
            huge.set(WeaponComponent.SIZE, small.get(WeaponComponent.SIZE));
            helper.assertTrue(ItemStack.matches(small, huge), small + " and " + huge);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theItemsOwnSizeCountsFirst(GameTestHelper helper) {
        expect(helper, sized(weapon(WeaponItems.SWORD, 0.1), "slop_weapons:huge"), 1.7);
        expect(helper, sized(weapon(WeaponItems.SWORD, 0.1), "large"), 1.35);
        expect(helper, sized(weapon(WeaponItems.DAGGER, 0.9), "large"), 1.25);
        expect(helper, sized(weapon(WeaponItems.DAGGER, 0.9), "huge"), 1.5);
        expect(helper, sized(weapon(WeaponItems.HAMMER, 0.9), "slop_weapons:normal"), null);
        // A size that isn't there is normal, not the type's.
        expect(helper, sized(weapon(WeaponItems.HAMMER, 0.9), "enormous"), null);
        expect(helper, sized(weapon(WeaponItems.HAMMER, 0.9), "No Such Size"), null);
        helper.succeed();
    }

    /** One from before named weapons had sizes of their own gets it too. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gravemakerLooksAsItAlwaysDid(GameTestHelper helper) {
        ItemStack hammer =
                weapon(WeaponItems.HAMMER, 0.95, Optional.of(id("slop_weapons", "gravemaker")));
        expect(helper, hammer, 1.451);
        float first = Sizes.firstPerson(hammer, helper.getLevel().registryAccess());
        helper.assertTrue(first == 1.15F, "In the first person " + first);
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
        ItemStack sword = weapon(WeaponItems.SWORD, 0.5);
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
                                        new ScoreRange(0, 115),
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

    /** Some kinds are longer than others. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aKindMayBeHeldLarger(GameTestHelper helper) {
        Item war = BuiltInRegistries.ITEM.get(id("slop_weapons_test", "war_sickle"));
        expect(helper, weapon(war, 0.1), 1.5);
        expect(helper, weapon(war, 0.9), 1.5);
        // On top of a size.
        expect(helper, sized(weapon(war, 0.1), "huge"), 1.5 * 1.7);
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

    private static ItemStack weapon(Item item, double score) {
        return weapon(item, score, Optional.empty());
    }

    private static ItemStack weapon(Item item, double score, Optional<ResourceLocation> named) {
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
                                named,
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
