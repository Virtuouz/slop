package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

public final class WeaponRollGameTest implements FabricGameTest {
    private static final int ROLLS = 10_000;
    private static final Set<String> FOUND =
            Set.of(
                    "slop_weapons:copper",
                    "slop_weapons:iron",
                    "slop_weapons:diamond",
                    "slop_weapons:netherite",
                    "slop_weapons:bone",
                    "slop_weapons:wither_bone",
                    "slop_weapons:boss_bone");

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheAskedTiersAreRolled(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(72);
        double maxShare = WeaponConfig.file().get().maxShare();
        Map<Item, Integer> items = new HashMap<>();
        int fives = 0;
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(4, 5, null), registries, random);
            WeaponData data = Weapons.data(stack);
            int tier = Tiers.of(Weapons.score(stack, registries));
            helper.assertTrue(tier == 4 || tier == 5, "Tier " + tier + " of " + data);
            fives += tier == 5 ? 1 : 0;
            items.merge(stack.getItem(), 1, Integer::sum);
            helper.assertTrue(
                    data.material().isPresent()
                            && data.blade().isPresent()
                            && data.handle().isPresent(),
                    "Something is missing: " + data);
            double shares =
                    Stream.of(data.blade(), data.handle())
                            .mapToDouble(id ->
                                    WeaponRegistries.get(
                                                    registries,
                                                    WeaponRegistries.PARTS,
                                                    id.orElseThrow())
                                            .orElseThrow()
                                            .share())
                            .sum();
            helper.assertTrue(shares <= maxShare + 1e-9, "Shares " + shares);
        }
        // Only the best of what bosses drop reaches tier V.
        helper.assertTrue(fives > ROLLS / 20 && fives < ROLLS / 2, "Tier V: " + fives);
        helper.assertTrue(items.size() == 3, "Types: " + items);
        items.values().forEach(count -> near(helper, ROLLS / 3, count, "One type"));

        // Both ends of each tier, with the lowest and highest rolls there are.
        for (int tier = 1; tier <= 5; tier++) {
            for (double edge : new double[] {0, Math.nextDown(1.0)}) {
                double score = Tiers.score(tier, tier, edge);
                helper.assertTrue(Tiers.of(score) == tier, "Edge of tier " + tier);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void raritiesMatchTheirChances(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(2);
        Map<String, Integer> found = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(1, 5, null), registries, random);
            found.merge(Weapons.data(stack).rarity().orElseThrow().getPath(), 1, Integer::sum);
        }
        Map<String, Integer> percent =
                Map.of("common", 45, "uncommon", 30, "rare", 15, "epic", 8, "legendary", 2);
        helper.assertTrue(found.keySet().equals(percent.keySet()), "Rarities " + found);
        percent.forEach(
                (name, chance) -> near(helper, ROLLS * chance / 100, found.get(name), name));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSameSeedMakesTheSameFinishedWeapon(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (int seed = 0; seed < 50; seed++) {
            ItemStack first = roll(request(1, 5, null), registries, RandomSource.create(seed));
            ItemStack second = roll(request(1, 5, null), registries, RandomSource.create(seed));
            helper.assertTrue(ItemStack.matches(first, second), "Seed " + seed);

            // Nothing is left for a tick to write.
            ItemStack ticked = first.copy();
            Weapons.refresh(ticked, registries);
            helper.assertTrue(ItemStack.matches(first, ticked), "Not finished: " + first);
            // Now and then the handle is of another material and counts a third.
            int durability = Weapons.durability(registries, first).orElseThrow();
            helper.assertTrue(first.getMaxDamage() == durability, "Durability");
            helper.assertTrue(
                    !first.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty(),
                    "No damage");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fewFindsAreMixedAndNoneIsOfAMaterialWithoutWeight(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(4);
        int mixed = 0;
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(1, 5, null), registries, random);
            WeaponData data = Weapons.data(stack);
            for (Part.Slot slot : Part.Slot.values()) {
                String material = data.material(slot).orElseThrow().toString();
                helper.assertTrue(FOUND.contains(material), "Found " + material);
            }
            if (data.handleMaterial().isPresent()) {
                mixed++;
                int head = durability(registries, data, Part.Slot.BLADE);
                int handle = durability(registries, data, Part.Slot.HANDLE);
                double crafted = (head * 2 + handle) / 3.0;
                helper.assertTrue(
                        stack.getMaxDamage()
                                == Math.round(crafted * data.base().orElseThrow().durability()),
                        "Durability " + stack.getMaxDamage());
            }
        }
        near(helper, ROLLS / 10, mixed, "Mixed");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void effectsFillTheRarityWithinTheShareLimit(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(3);
        List<GearRolls.EffectChoice> choices =
                Stream.of("a", "b", "c", "d")
                        .map(name -> new GearRolls.EffectChoice(id(name), 0.15, 0.25, 10))
                        .toList();
        double maxShare = WeaponConfig.file().get().maxShare();
        boolean shrunk = false;
        for (int i = 0; i < 1000; i++) {
            ItemStack stack =
                    WeaponRoller.roll(request(3, 3, "hammer"), registries, random, type -> choices)
                            .orElseThrow();
            WeaponData data = Weapons.data(stack);
            int wanted =
                    WeaponRegistries.get(
                                    registries,
                                    WeaponRegistries.RARITIES,
                                    data.rarity().orElseThrow())
                            .orElseThrow()
                            .effects();
            helper.assertTrue(data.effects().size() == wanted, "Effects: " + data);
            helper.assertTrue(
                    data.effects().stream().map(RolledEffect::id).distinct().count() == wanted,
                    "An effect twice: " + data);
            double sum =
                    data.effects().stream().mapToDouble(RolledEffect::share).sum()
                            + WeaponRegistries.get(
                                            registries,
                                            WeaponRegistries.PARTS,
                                            data.handle().orElseThrow())
                                    .orElseThrow()
                                    .share();
            helper.assertTrue(sum <= maxShare + 1e-9, "Shares " + sum);
            shrunk |= wanted == 3;
        }
        helper.assertTrue(shrunk, "Three effects never came up");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void requestsAreAnsweredOrLeftEmpty(GameTestHelper helper) {
        var level = helper.getLevel();
        RandomSource random = RandomSource.create(4);
        List<ItemStack> loot = LootRequests.create(request(2, 2, "dagger"), level, null, random);
        helper.assertTrue(
                loot.size() == 1 && loot.getFirst().is(WeaponItems.DAGGER), "Loot " + loot);

        for (LootRequest unanswered :
                List.of(
                        request(0, 2, null),
                        request(3, 2, null),
                        request(4, 6, null),
                        request(1, 1, "gone"),
                        new LootRequest(
                                1, 1, Optional.empty(), Optional.of(id("p")), Optional.empty()),
                        new LootRequest(
                                1, 1, Optional.empty(), Optional.empty(), Optional.of(id("n"))))) {
            helper.assertTrue(
                    LootRequests.create(unanswered, level, null, random).isEmpty(),
                    "Answered " + unanswered);
        }
        helper.assertTrue(
                WeaponRoller.roll(
                                request(1, 1, null),
                                HolderLookup.Provider.create(Stream.empty()),
                                random)
                        .isEmpty(),
                "A weapon without any data");

        // A type whose tags are empty still gives a weapon, only without parts.
        ItemStack bare =
                roll(
                        new LootRequest(
                                1,
                                1,
                                Optional.of(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons_test", "bare")),
                                Optional.empty(),
                                Optional.empty()),
                        level.registryAccess(),
                        random);
        helper.assertTrue(
                bare.is(Items.SHEARS)
                        && bare.has(WeaponComponent.TYPE)
                        && Weapons.data(bare).blade().isEmpty()
                        && Weapons.data(bare).material().isPresent(),
                "Bare weapon " + bare);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLootTableDropsARolledWeapon(GameTestHelper helper) {
        var level = helper.getLevel();
        var table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(
                                ResourceKey.create(
                                        Registries.LOOT_TABLE,
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons_test", "weapon")));
        var drops =
                table.getRandomItems(
                        new LootParams.Builder(level).create(LootContextParamSets.EMPTY), 5);
        helper.assertTrue(
                drops.size() == 1 && drops.getFirst().is(WeaponItems.HAMMER), "Drops " + drops);
        helper.assertTrue(
                Tiers.of(Weapons.score(drops.getFirst(), level.registryAccess())) >= 4, "Tier");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyOperatorsGiveWeapons(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            run(helper, player, 0, "slopweapons give 4");
            run(helper, player, 2, "slopweapons give 6");
            helper.assertTrue(player.getInventory().isEmpty(), "Nothing should be given");
            run(helper, player, 2, "slopweapons give 4-5 slop_weapons:sword");
            ItemStack given = player.getInventory().getItem(0);
            helper.assertTrue(given.is(WeaponItems.SWORD), "Given " + given);
            helper.assertTrue(Tiers.of(Weapons.score(given, player.registryAccess())) >= 4, "Tier");
            run(helper, player, 2, "slopweapons give 1");
            helper.assertTrue(!player.getInventory().getItem(1).isEmpty(), "Any type");
            run(helper, player, 2, "slopweapons give 1 slop_weapons:hammer slop_weapons:fabled");
            helper.assertTrue(player.getInventory().getItem(2).isEmpty(), "Unknown rarity");
            run(helper, player, 2, "slopweapons give 1 slop_weapons:hammer slop_weapons:legendary");
            ItemStack legendary = player.getInventory().getItem(2);
            helper.assertTrue(
                    Weapons.form(legendary, player.registryAccess()) == 5
                            && Weapons.data(legendary).effects().size() == 3,
                    "Not legendary: " + Weapons.data(legendary));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static int durability(
            HolderLookup.Provider registries, WeaponData data, Part.Slot slot) {
        return WeaponRegistries.get(
                        registries, WeaponRegistries.MATERIALS, data.material(slot).orElseThrow())
                .orElseThrow()
                .durability();
    }

    private static void run(
            GameTestHelper helper, ServerPlayer player, int permission, String command) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(permission), command);
    }

    private static ItemStack roll(
            LootRequest request, HolderLookup.Provider registries, RandomSource random) {
        return WeaponRoller.roll(request, registries, random).orElseThrow();
    }

    private static LootRequest request(int min, int max, String type) {
        return new LootRequest(
                min,
                max,
                Optional.ofNullable(type).map(WeaponRollGameTest::id),
                Optional.empty(),
                Optional.empty());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    /** Within 1.5% of all rolls; the seeds are fixed, so this never flickers. */
    private static void near(GameTestHelper helper, int want, int got, String what) {
        helper.assertTrue(
                Math.abs(want - got) <= ROLLS * 3 / 200,
                what + ": expected about " + want + ", got " + got);
    }
}
