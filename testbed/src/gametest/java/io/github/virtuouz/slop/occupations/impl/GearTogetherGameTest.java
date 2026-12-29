package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import io.github.virtuouz.slop.fortune.impl.FindsAt;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;

/** What mobs with an occupation carry with all gear mods and Slop Fortune there. */
public final class GearTogetherGameTest implements FabricGameTest {
    private static final double[] SCORES = {60, 100, 133, 165};
    private static final int DRAWS = 10_000;

    private static TagKey<Item> kind(ResourceLocation name) {
        return TagKey.create(Registries.ITEM, name.withPrefix("kind/"));
    }

    private static Pool pool(GameTestHelper helper, double score) {
        return new Pool(
                helper.getLevel(), GearRules.DEFAULT, Optional.of(FindsAt.score(helper, score)));
    }

    /** The kinds of gear of our own occupations. */
    private static Set<ResourceLocation> kinds(Occupation occupation) {
        Set<ResourceLocation> kinds = new HashSet<>();
        occupation.kit().values().forEach(kinds::addAll);
        return kinds;
    }

    private static Map<ResourceLocation, Occupation> ours() {
        Map<ResourceLocation, Occupation> ours = new TreeMap<>(OccupationFiles.all());
        ours.keySet().removeIf(id -> !id.getNamespace().equals(SlopOccupations.MOD_ID));
        return ours;
    }

    private static void near(
            GameTestHelper helper, String what, double is, double should, double off) {
        helper.assertTrue(
                Math.abs(is - should) <= off, what + " is " + is + " instead of " + should);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void drawsHaveTheOddsOfLoot(GameTestHelper helper) {
        ours().forEach((id, occupation) -> {
            for (double score : SCORES) {
                odds(helper, id, occupation, score);
            }
        });
        helper.succeed();
    }

    private static void odds(
            GameTestHelper helper, ResourceLocation id, Occupation occupation, double score) {
        RandomSource random = RandomSource.create(546);
        Pool pool = pool(helper, score);
        List<ResourceLocation> kinds = kinds(occupation).stream().sorted().toList();
        double[] sides = new double[3];
        double sum = 0;
        double best = 0;
        Map<String, Integer> items = new TreeMap<>();
        for (int i = 0; i < DRAWS; i++) {
            ItemStack stack = pool.draw(kind(kinds.get(i % kinds.size())), random);
            helper.assertFalse(stack.isEmpty(), "Nothing drawn");
            helper.assertFalse(Gear.isSpecial(stack), id + " got the special " + stack);
            helper.assertFalse(
                    Weapons.material(helper.getLevel().registryAccess(), stack)
                            .filter(Material::isSpecial)
                            .isPresent(),
                    id + " got a boss's bones: " + stack);
            double worth = pool.worth(stack);
            sides[worth < score - 10 ? 0 : worth <= score + 10 ? 1 : 2] += 100.0 / DRAWS;
            sum += worth;
            best = Math.max(best, worth);
            items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), 1, Integer::sum);
        }
        String said =
                String.format(
                        Locale.ROOT,
                        "%s at %.0f: %.1f worse, %.1f same, %.1f better; average %.0f, best %.0f",
                        id.getPath(),
                        score,
                        sides[0],
                        sides[1],
                        sides[2],
                        sum / DRAWS,
                        best);
        SlopOccupations.LOGGER.info("{} {}", said, items);
        if (score == 165 && kinds.size() > 1) helper.assertTrue(best > 150, said);
        // There is but one crossbow, so nobody can have a worse one.
        if (kinds.size() > 1 && score >= 100 && score <= 133) {
            near(helper, said + " worse", sides[0], 48, 5);
            near(helper, said + " same", sides[1], 39, 5);
            near(helper, said + " better", sides[2], 13, 4);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void explicitLimitStillWorks(GameTestHelper helper) {
        var rules = GearRules.DEFAULT;
        var capped = new GearRules(rules.dropPercent(), rules.barePercent(), 150, rules.odds());
        Pool pool = new Pool(helper.getLevel(), capped, Optional.of(FindsAt.score(helper, 165)));
        var random = RandomSource.create(546);
        for (var occupation : ours().values()) {
            for (var name : kinds(occupation)) {
                for (int i = 0; i < 512; i++) {
                    var piece = pool.draw(kind(name), random);
                    helper.assertTrue(
                            pool.worth(piece) <= 150 + 1e-6, "Exceeded configured limit " + piece);
                }
            }
        }
        helper.succeed();
    }

    /** Every item there is, so that a new one of a boss can't slip in. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsSpecialIsMarked(GameTestHelper helper) {
        Set<Item> pool = new HashSet<>();
        for (Occupation occupation : ours().values()) {
            for (ResourceLocation kind : kinds(occupation)) {
                for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(kind(kind))) {
                    pool.add(item.value());
                }
            }
        }
        List<String> drawn = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            boolean special = Gear.isSpecial(new ItemStack(item));
            boolean ofABoss =
                    id.getNamespace().equals("slop_bosses") && !id.getPath().contains("spawn_egg");
            helper.assertTrue(special || !ofABoss, id + " is a boss's and not marked as special");
            if (pool.contains(item) && !special && id.getNamespace().startsWith("slop_")) {
                drawn.add(id.toString());
            }
        }
        // A new weapon or armor of ours belongs here, or into the tag slop_core:special.
        helper.assertValueEqual(
                drawn.stream().sorted().toList(),
                List.of(
                        "slop_armor:shell_boots",
                        "slop_armor:shell_chestplate",
                        "slop_armor:shell_helmet",
                        "slop_armor:shell_leggings",
                        "slop_metals:bloodiron_axe",
                        "slop_metals:bloodiron_sword",
                        "slop_metals:cobalt_axe",
                        "slop_metals:cobalt_sword",
                        "slop_metals:copper_axe",
                        "slop_metals:steel_axe",
                        "slop_metals:wraithsteel_axe",
                        "slop_metals:wraithsteel_sword",
                        "slop_metals:wrathsteel_axe",
                        "slop_metals:wrathsteel_sword",
                        "slop_weapons:dagger",
                        "slop_weapons:hammer",
                        "slop_weapons:sword"),
                "our items that chance may give");

        ItemStack gravemaker =
                LootRequests.create(
                                new LootRequest(
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(
                                                ResourceLocation.parse("slop_weapons:gravemaker")),
                                        Optional.empty()),
                                helper.getLevel(),
                                null,
                                RandomSource.create(1))
                        .getFirst();
        helper.assertTrue(Gear.isSpecial(gravemaker), "A named weapon is special");
        var registries = helper.getLevel().registryAccess();
        registries
                .registryOrThrow(Registries.TRIM_PATTERN)
                .holders()
                .forEach(pattern -> {
                    ItemStack trimmed = new ItemStack(Items.IRON_CHESTPLATE);
                    trimmed.set(
                            DataComponents.TRIM,
                            new ArmorTrim(
                                    registries
                                            .registryOrThrow(Registries.TRIM_MATERIAL)
                                            .holders()
                                            .findFirst()
                                            .orElseThrow(),
                                    pattern));
                    helper.assertValueEqual(
                            Gear.isSpecial(trimmed),
                            pattern.key().location().getNamespace().equals("slop_bosses"),
                            "special with the trim " + pattern.key().location());
                });
        helper.succeed();
    }

    /** What falls is what everybody saw, so its roll is drawn as the mob gets it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gearHasItsRollFromTheStart(GameTestHelper helper) {
        RandomSource random = RandomSource.create(546);
        Pool pool = pool(helper, 100);
        int rolled = 0;
        for (int i = 0; i < 1_000; i++) {
            ItemStack stack = pool.draw(kind(SlopOccupations.id("chestplate")), random);
            rolled += stack.is(Items.IRON_CHESTPLATE) && Gear.isRolled(stack) ? 1 : 0;
        }
        helper.assertTrue(rolled > 0, "No iron chestplate has a roll");
        helper.succeed();
    }

    /** A player whose gear is all of one score. */
    private record Prepared(double score, double blow, double armor, double toughness) {}

    private static double absorbed(double damage, double armor, double toughness) {
        double left = armor - damage / (2 + toughness / 4);
        return damage * (1 - Math.clamp(left, armor / 5, 20) / 25);
    }

    /** Its blows on the player times the player's blows that it takes. */
    private record Strength(double health, double blow, double hits, double hurts) {
        static Strength of(Mob mob, Prepared player) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                mob.getItemBySlot(slot)
                        .forEachModifier(
                                slot,
                                (attribute, modifier) -> {
                                    var had = mob.getAttribute(attribute);
                                    if (had != null) {
                                        had.addOrUpdateTransientModifier(modifier);
                                    }
                                });
            }
            double health = mob.getMaxHealth();
            double blow = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double taken =
                    absorbed(
                            player.blow,
                            mob.getAttributeValue(Attributes.ARMOR),
                            mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            return new Strength(
                    health, blow, health / taken, absorbed(blow, player.armor, player.toughness));
        }

        double both() {
            return hits * hurts;
        }
    }

    private static String told(String who, List<Strength> all) {
        double[] both = all.stream().mapToDouble(Strength::both).sorted().toArray();
        return String.format(
                Locale.ROOT,
                "%-22s health %5.1f, blow %4.1f, dies in %4.1f blows, a blow costs %4.1f; strength"
                        + " %5.1f, one in twenty over %5.1f",
                who,
                all.stream().mapToDouble(Strength::health).average().orElseThrow(),
                all.stream().mapToDouble(Strength::blow).average().orElseThrow(),
                all.stream().mapToDouble(Strength::hits).average().orElseThrow(),
                all.stream().mapToDouble(Strength::hurts).average().orElseThrow(),
                Arrays.stream(both).average().orElseThrow(),
                both[both.length * 19 / 20]);
    }

    private static String kindOf(ItemStack weapon) {
        String path = BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath();
        return path.substring(path.lastIndexOf('_') + 1);
    }

    private static double average(List<Strength> all) {
        return all.stream().mapToDouble(Strength::both).average().orElseThrow();
    }

    /**
     * Below Iron up to a score of 100, and below Diamond above it. A pillager with a tier shoots,
     * so it is given a sword here to be comparable.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void aWellArmedMobIsNoStrongerThanATier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Prepared, Tier> players =
                Map.of(
                        new Prepared(60, 5, 7, 0), Tier.IRON,
                        new Prepared(100, 6, 15, 0), Tier.IRON,
                        new Prepared(133, 8, 20, 12), Tier.DIAMOND,
                        new Prepared(165, 10, 20, 12), Tier.DIAMOND);
        for (Prepared player :
                players.keySet().stream()
                        .sorted((a, b) -> Double.compare(a.score, b.score))
                        .toList()) {
            Pool pool = pool(helper, player.score);
            for (EntityType<? extends Mob> type :
                    List.of(EntityType.PIGLIN, EntityType.VINDICATOR, EntityType.PILLAGER)) {
                // Seeds in a row would all begin alike.
                RandomSource seeds = RandomSource.create(546);
                List<Strength> armed = new ArrayList<>();
                Map<String, List<Strength>> byWeapon = new TreeMap<>();
                double set = 0;
                for (int i = 0; i < 1_000; i++) {
                    Mob mob = type.create(level);
                    mob.getRandom().setSeed(seeds.nextLong());
                    Kits.equip(
                            level,
                            mob,
                            OccupationFiles.get(SlopOccupations.id("guard")).orElseThrow(),
                            GearRules.DEFAULT,
                            pool);
                    set += GearWorth.set(mob.getAllSlots(), level.registryAccess()) / 1_000;
                    Strength strength = Strength.of(mob, player);
                    armed.add(strength);
                    byWeapon.computeIfAbsent(
                                    kindOf(mob.getMainHandItem()), kind -> new ArrayList<>())
                            .add(strength);
                }
                String at =
                        String.format(Locale.ROOT, "%3.0f %s ", player.score, type.toShortString());
                SlopOccupations.LOGGER.info(
                        "Strength at {}(set {})", told(at + "guard", armed), Math.round(set));
                byWeapon.forEach((weapon, all) ->
                        SlopOccupations.LOGGER.info("Strength at {}", told(at + weapon, all)));
                double[] tiers = new double[Tier.values().length];
                for (Tier tier : List.of(Tier.NONE, Tier.IRON, Tier.DIAMOND)) {
                    List<Strength> tiered = new ArrayList<>();
                    for (int i = 0; i < 300; i++) {
                        Mob mob = type.create(level);
                        mob.setItemSlot(
                                EquipmentSlot.MAINHAND,
                                new ItemStack(
                                        type == EntityType.PIGLIN
                                                ? Items.GOLDEN_SWORD
                                                : type == EntityType.VINDICATOR
                                                        ? Items.IRON_AXE
                                                        : Items.IRON_SWORD));
                        if (tier != Tier.NONE) {
                            AffixedMobs.give(mob, tier, List.of());
                        }
                        tiered.add(Strength.of(mob, player));
                    }
                    tiers[tier.ordinal()] = average(tiered);
                    SlopOccupations.LOGGER.info(
                            "Strength at {}",
                            told(at + tier.name().toLowerCase(Locale.ROOT), tiered));
                }
                double limit = tiers[players.get(player).ordinal()];
                helper.assertTrue(
                        average(armed) <= limit,
                        at + "guard: " + average(armed) + ", a tier: " + limit);
            }
        }
        helper.succeed();
    }

    /** For what Slop Weapons makes, as a file of a pack would ask for it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void ourWeaponsAreMadeToOrder(GameTestHelper helper) {
        for (String item : List.of("slop_weapons:hammer", "slop_armor:shell_helmet")) {
            for (double score : new double[] {100, 133, 160}) {
                ItemStack made =
                        LootRequests.create(
                                        new LootRequest(
                                                Optional.of(new ScoreRange(score - 2, score + 2)),
                                                Optional.of(ResourceLocation.parse(item)),
                                                Optional.empty(),
                                                Optional.empty(),
                                                Optional.of(GearSource.MOB)),
                                        helper.getLevel(),
                                        null,
                                        RandomSource.create(7))
                                .getFirst();
                helper.assertValueEqual(
                        BuiltInRegistries.ITEM.getKey(made.getItem()).toString(), item, "item");
                near(
                        helper,
                        item,
                        GearWorth.of(made, helper.getLevel().registryAccess()).orElseThrow(),
                        score,
                        12);
            }
        }
        helper.succeed();
    }

    /** A plain sword in a guard's hand doesn't turn into a better one as it falls. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingIsRolledAsItFalls(GameTestHelper helper) {
        for (boolean guard : new boolean[] {true, false}) {
            Mob mob = EntityType.PIGLIN.create(helper.getLevel());
            mob.getRandom().setSeed(546);
            if (guard) {
                helper.assertTrue(
                        Occupied.give(mob, SlopOccupations.id("guard")), "It is no guard");
            }
            int rolled = 0;
            for (int i = 0; i < 500; i++) {
                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                GearDraws.dropped(mob, sword);
                rolled += Gear.isRolled(sword) ? 1 : 0;
            }
            helper.assertTrue(guard == (rolled == 0), rolled + " rolled, a guard: " + guard);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSignatureMayBeANamedWeapon(GameTestHelper helper) {
        Mob mob = EntityType.PIGLIN.create(helper.getLevel());
        helper.assertTrue(
                Occupied.give(
                        mob, ResourceLocation.fromNamespaceAndPath("slop_testbed", "undertaker")),
                "It has no occupation");
        helper.assertValueEqual(
                Gear.identity(mob.getMainHandItem()).named(),
                Optional.of(ResourceLocation.parse("slop_weapons:gravemaker")),
                "the weapon in its hand");
        helper.succeed();
    }
}
