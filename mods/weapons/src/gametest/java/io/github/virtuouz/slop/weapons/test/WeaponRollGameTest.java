package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.BowWeapon;
import io.github.virtuouz.slop.weapons.impl.LesserSpells;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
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
                    "slop_weapons:boss_bone",
                    "slop_weapons:lapis",
                    "slop_weapons:amethyst",
                    "slop_weapons:echo");

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheAskedScoresAreRolled(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(72);
        double maxShare = WeaponConfig.file().get().maxShare();
        Map<Item, Integer> items = new HashMap<>();
        int best = 0;
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(170, 265, null), registries, random);
            WeaponData data = Weapons.data(stack);
            double score = Weapons.score(stack, registries).orElseThrow();
            helper.assertTrue(
                    score >= 170 - 1e-6 && score <= 265, "Score " + score + " of " + data);
            best += score >= 205 ? 1 : 0;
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
        helper.assertTrue(best > ROLLS / 20 && best < ROLLS / 2, "Above 205: " + best);
        helper.assertTrue(
                items.keySet()
                        .equals(
                                Set.of(
                                        WeaponItems.SWORD,
                                        WeaponItems.DAGGER,
                                        WeaponItems.HAMMER,
                                        WeaponItems.ULTRA_GREATSWORD,
                                        WeaponItems.SHORT_BOW,
                                        WeaponItems.LONG_BOW)),
                "Types: " + items);
        items.values().forEach(count -> near(helper, ROLLS / 6, count, "One type"));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void raritiesMatchTheirChances(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(2);
        Map<String, Integer> found = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(0, 265, null), registries, random);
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
            ItemStack first = roll(request(0, 265, null), registries, RandomSource.create(seed));
            ItemStack second = roll(request(0, 265, null), registries, RandomSource.create(seed));
            helper.assertTrue(ItemStack.matches(first, second), "Seed " + seed);

            // Nothing is left for a tick to write.
            ItemStack ticked = first.copy();
            Weapons.refresh(ticked, registries);
            helper.assertTrue(ItemStack.matches(first, ticked), "Not finished: " + first);
            // Now and then the handle is of another material and counts a third.
            int durability = Weapons.durability(registries, first).orElseThrow();
            helper.assertTrue(first.getMaxDamage() == durability, "Durability");
            helper.assertTrue(
                    first.getItem() instanceof BowWeapon
                            ? first
                                            .getOrDefault(
                                                    DataComponents.ATTRIBUTE_MODIFIERS,
                                                    net.minecraft.world.item.component
                                                            .ItemAttributeModifiers.EMPTY)
                                            .modifiers()
                                            .stream()
                                            .noneMatch(m ->
                                                    m.attribute()
                                                            .equals(
                                                                    net.minecraft.world.entity.ai
                                                                            .attributes.Attributes
                                                                            .ATTACK_DAMAGE))
                                    && Weapons.data(first).base().orElseThrow().damage() > 0
                            : !first.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty(),
                    "No damage");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fewFindsAreMixedAndNoneIsOfAMaterialWithoutWeight(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(4);
        int mixed = 0;
        int melee = 0;
        Set<String> seen = new HashSet<>();
        Set<String> spells = new HashSet<>();
        int arcane = 0;
        int filled = 0;
        for (int i = 0; i < ROLLS; i++) {
            ItemStack stack = roll(request(0, 265, null), registries, random);
            WeaponData data = Weapons.data(stack);
            for (Part.Slot slot : Part.Slot.values()) {
                String material = data.material(slot).orElseThrow().toString();
                seen.add(material);
                helper.assertTrue(FOUND.contains(material), "Found " + material);
            }
            if (data.spell().isPresent()) {
                spells.add(data.spell().get().getPath());
                helper.assertTrue(LesserSpells.chance(registries, data) > 0, "No arcane part");
            }
            if (LesserSpells.chance(registries, data) == 0.5) {
                arcane++;
                if (data.spell().isPresent()) {
                    filled++;
                }
            }
            if (!(stack.getItem() instanceof BowWeapon)) melee++;
            else helper.assertTrue(data.handleMaterial().isEmpty(), "Mixed bow");
            if (data.handleMaterial().isPresent()) {
                mixed++;
                double head = durability(registries, data, Part.Slot.BLADE);
                double handle = durability(registries, data, Part.Slot.HANDLE);
                double crafted = (head * 2 + handle) / 3.0;
                helper.assertTrue(
                        stack.getMaxDamage()
                                == Math.round(crafted * data.base().orElseThrow().durability()),
                        "Durability " + stack.getMaxDamage());
            }
        }
        near(helper, melee / 10, mixed, "Mixed");
        helper.assertTrue(seen.equals(FOUND), "Materials " + seen);
        helper.assertTrue(
                spells.equals(Set.of("echo", "gathering_light")), "Without Combat " + spells);
        helper.assertTrue(
                arcane > 1000 && Math.abs(filled * 2 - arcane) < arcane * 0.1,
                "Spells on " + filled + " of " + arcane);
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
                    WeaponRoller.roll(
                                    request(130, 165, "hammer"),
                                    registries,
                                    random,
                                    type -> choices)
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
        List<ItemStack> loot =
                LootRequests.create(request(115, 130, "dagger"), level, null, random);
        helper.assertTrue(
                loot.size() == 1 && loot.getFirst().is(WeaponItems.DAGGER), "Loot " + loot);

        for (LootRequest unanswered :
                List.of(
                        request(0, 115, "gone"),
                        new LootRequest(
                                new ScoreRange(0, 115),
                                Optional.empty(),
                                Optional.of(id("p")),
                                Optional.empty()),
                        new LootRequest(
                                new ScoreRange(0, 115),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.of(id("n"))))) {
            helper.assertTrue(
                    LootRequests.create(unanswered, level, null, random).isEmpty(),
                    "Answered " + unanswered);
        }
        helper.assertTrue(
                WeaponRoller.roll(
                                request(0, 115, null),
                                HolderLookup.Provider.create(Stream.empty()),
                                random)
                        .isEmpty(),
                "A weapon without any data");

        // A type whose tags are empty still gives a weapon, only without parts.
        ItemStack bare =
                roll(
                        new LootRequest(
                                new ScoreRange(0, 115),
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
                Weapons.score(drops.getFirst(), level.registryAccess()).orElseThrow() >= 150 - 1e-6,
                "Score");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyOperatorsGiveWeapons(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            run(helper, player, 0, "slopweapons give boss");
            run(helper, player, 2, "slopweapons give best");
            helper.assertTrue(player.getInventory().isEmpty(), "Nothing should be given");
            run(helper, player, 2, "slopweapons give 150-200 slop_weapons:sword");
            ItemStack given = player.getInventory().getItem(0);
            helper.assertTrue(given.is(WeaponItems.SWORD), "Given " + given);
            helper.assertTrue(
                    Weapons.score(given, player.registryAccess()).orElseThrow() >= 150 - 1e-6,
                    "Score");
            run(helper, player, 2, "slopweapons give chest");
            helper.assertTrue(!player.getInventory().getItem(1).isEmpty(), "Any type");
            run(helper, player, 2, "slopweapons give 100 slop_weapons:hammer slop_weapons:fabled");
            helper.assertTrue(player.getInventory().getItem(2).isEmpty(), "Unknown rarity");
            run(
                    helper,
                    player,
                    2,
                    "slopweapons give 100 slop_weapons:hammer slop_weapons:legendary");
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

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void operatorsAreToldTheScore(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<Component> told = new ArrayList<>();
        CommandSource listener =
                new CommandSource() {
                    @Override
                    public void sendSystemMessage(Component message) {
                        told.add(message);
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
            for (String command :
                    List.of(
                            "slopweapons give 150-200",
                            "slopweapons give boss slop_weapons:sword slop_weapons:rare",
                            "slopweapons named slop_weapons:gravemaker",
                            "slopweapons score")) {
                if (!command.endsWith("score")) {
                    player.getInventory().clearContent();
                }
                told.clear();
                helper.getLevel()
                        .getServer()
                        .getCommands()
                        .performPrefixedCommand(
                                player.createCommandSourceStack()
                                        .withPermission(2)
                                        .withSource(listener),
                                command);
                long score =
                        Math.round(
                                Weapons.score(
                                                player.getInventory().getItem(0),
                                                player.registryAccess())
                                        .orElseThrow());
                helper.assertTrue(
                        told.size() == 1
                                && told.getFirst().getContents()
                                        instanceof TranslatableContents text
                                && List.of(text.getArgs()).contains(score),
                        command + " says " + told + ", not " + score);
            }
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static double durability(
            HolderLookup.Provider registries, WeaponData data, Part.Slot slot) {
        var material =
                WeaponRegistries.get(
                                registries,
                                WeaponRegistries.MATERIALS,
                                data.material(slot).orElseThrow())
                        .orElseThrow();
        return material.durability() * (material.family().getPath().equals("arcane") ? 0.67 : 1);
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

    private static LootRequest request(double min, double max, String type) {
        return new LootRequest(
                new ScoreRange(min, max),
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
