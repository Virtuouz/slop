package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.WornGems;
import io.github.virtuouz.slop.armor.impl.trim.SmeltedDrops;
import io.github.virtuouz.slop.armor.impl.trim.WaterBorn;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;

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
        Pool pool = pool(helper, score);
        if (occupation.kit().isEmpty()) {
            // Only the scout has a fixed signature and no random equipment draws.
            helper.assertValueEqual(id, SlopOccupations.id("scout"), "occupation without a kit");
            var horn = occupation.signature().orElseThrow();
            helper.assertTrue(horn.carryPercent() == 100 && horn.dropPercent() == 0, "Horn odds");
            Mob scout = EntityType.PIGLIN.create(helper.getLevel());
            scout.getRandom().setSeed(631);
            Kits.equip(helper.getLevel(), scout, occupation, GearRules.DEFAULT, pool);
            helper.assertTrue(
                    scout.getMainHandItem().is(Items.GOAT_HORN), "Wrong horn at " + score);
            return;
        }
        if (!occupation.requireArmor()) {
            draws(helper, id.getPath(), pool, kinds(occupation).stream().sorted().toList(), score);
            return;
        }
        // A fixed crossbow can't follow armor odds. Keep testing the original tools on their own.
        var armor =
                occupation.kit().entrySet().stream()
                        .filter(entry -> entry.getKey().isArmor())
                        .flatMap(entry -> entry.getValue().stream())
                        .sorted()
                        .toList();
        helper.assertTrue(armor.size() >= 3, "Missing armor for " + id);
        draws(helper, id.getPath() + " armor", pool, armor, score);
        var tools = occupation.kit().getOrDefault(EquipmentSlot.MAINHAND, List.of());
        if (tools.isEmpty()) {
            // The brewer always gets its signature bottle, whatever the nearby loot score.
            boolean castle = occupation.suits(EntityType.PIGLIN);
            helper.assertValueEqual(
                    id,
                    SlopOccupations.id(castle ? "castle_brewer" : "brewer"),
                    "occupation without a draw");
            helper.assertTrue(
                    occupation.signature().orElseThrow().carryPercent() == 100, "Bottle odds");
            Mob brewer =
                    castle
                            ? EntityType.PIGLIN.create(helper.getLevel())
                            : EntityType.PILLAGER.create(helper.getLevel());
            helper.assertTrue(occupation.suits(brewer), "Wrong brewer for " + id);
            brewer.getRandom().setSeed(548);
            Kits.equip(helper.getLevel(), brewer, occupation, GearRules.DEFAULT, pool);
            ItemStack bottle = brewer.getMainHandItem();
            helper.assertTrue(
                    bottle.is(Items.SPLASH_POTION)
                            && bottle.getOrDefault(
                                            DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                                    .is(Potions.HARMING),
                    "Wrong bottle at " + score);
        } else {
            draws(helper, id.getPath(), pool, tools, score);
        }
    }

    private static void draws(
            GameTestHelper helper,
            String name,
            Pool pool,
            List<ResourceLocation> kinds,
            double score) {
        RandomSource random = RandomSource.create(546);
        double[] sides = new double[3];
        double sum = 0;
        double best = 0;
        Map<String, Integer> items = new TreeMap<>();
        for (int i = 0; i < DRAWS; i++) {
            ItemStack stack = pool.draw(kind(kinds.get(i % kinds.size())), random);
            helper.assertFalse(stack.isEmpty(), "Nothing drawn");
            helper.assertFalse(Gear.isSpecial(stack), name + " got the special " + stack);
            helper.assertFalse(
                    Weapons.material(helper.getLevel().registryAccess(), stack)
                            .filter(Material::isSpecial)
                            .isPresent(),
                    name + " got a boss's bones: " + stack);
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
                        name,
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
                        "slop_metals:bloodiron_pickaxe",
                        "slop_metals:bloodiron_sword",
                        "slop_metals:cobalt_axe",
                        "slop_metals:cobalt_pickaxe",
                        "slop_metals:cobalt_sword",
                        "slop_metals:copper_axe",
                        "slop_metals:copper_pickaxe",
                        "slop_metals:steel_axe",
                        "slop_metals:steel_pickaxe",
                        "slop_metals:wraithsteel_axe",
                        "slop_metals:wraithsteel_pickaxe",
                        "slop_metals:wraithsteel_sword",
                        "slop_metals:wrathsteel_axe",
                        "slop_metals:wrathsteel_pickaxe",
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void guardsWearTheirFinds(GameTestHelper helper) {
        var level = helper.getLevel();
        var guard = OccupationFiles.get(SlopOccupations.id("guard")).orElseThrow();
        var rules = GearRules.DEFAULT;
        for (int score : new int[] {60, 100, 200, 300}) {
            // Low scores rarely draw armor with sockets.
            int guards = score <= 100 ? 20_000 : 5_000;
            Pool pool = pool(helper, score);
            RandomSource seeds = RandomSource.create(695);
            int armor = 0,
                    trimmed = 0,
                    slots = 0,
                    gems = 0,
                    gemmed = 0,
                    full = 0,
                    both = 0,
                    lucky = 0,
                    metals = 0;
            for (int i = 0; i < guards; i++) {
                Mob mob = EntityType.PIGLIN.create(level);
                mob.getRandom().setSeed(seeds.nextLong());
                Kits.equip(level, mob, guard, rules, pool);
                int before = full;
                int seen = 0;
                for (ItemStack stack : mob.getArmorSlots()) {
                    if (stack.isEmpty()) continue;
                    armor++;
                    helper.assertFalse(Gear.isSpecial(stack), "Special armor or trim");
                    var trim = stack.get(DataComponents.TRIM);
                    if (trim != null) {
                        trimmed++;
                        if (trim.material()
                                .unwrapKey()
                                .orElseThrow()
                                .location()
                                .getNamespace()
                                .equals("slop_metals")) metals++;
                    }
                    var roll = ArmorRoll.read(stack);
                    if (roll.isEmpty()) continue;
                    int places =
                            roll.get()
                                    .rarity()
                                    .flatMap(id ->
                                            Loaded.get(
                                                    level.registryAccess(),
                                                    ArmorRegistries.RARITIES,
                                                    id))
                                    .map(Rarity::gems)
                                    .orElse(0);
                    slots += places;
                    var set = roll.get().gems();
                    helper.assertTrue(
                            set.size() <= places && new HashSet<>(set).size() == set.size(),
                            "Invalid sockets " + set);
                    if (set.isEmpty()) continue;
                    gems += set.size();
                    seen += set.size();
                    gemmed++;
                    if (trim != null) {
                        both++;
                        if (set.size() == places) full++;
                    }
                }
                if (full > before) lucky++;
                var looks = WornGems.of(mob);
                helper.assertValueEqual(looks.size(), seen, "visible gems");
                helper.assertTrue(looks.stream().allMatch(g -> g.look() > 0), "Unknown gem");
            }
            SlopOccupations.LOGGER.info(
                    "Guard sample score={} guards={} armor={} trimmed={} slots={} gems={} gemmed={} both={} full={} lucky={} metals={}",
                    score,
                    guards,
                    armor,
                    trimmed,
                    slots,
                    gems,
                    gemmed,
                    both,
                    full,
                    lucky,
                    metals);
            near(
                    helper,
                    "trim rate",
                    100.0 * trimmed / armor,
                    rules.trimPercent() * score / 100,
                    2);
            near(helper, "socket rate", 100.0 * gems / slots, rules.gemPercent() * score / 100, 6);
            helper.assertTrue(
                    metals > 0 && metals < trimmed,
                    "Expected both Slop and vanilla trim materials");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachFreeSocketRollsSeparately(GameTestHelper helper) {
        var random = RandomSource.create(695);
        var chest = new ItemStack(Items.IRON_CHESTPLATE);
        var legendary = Optional.of(ResourceLocation.parse("slop_armor:legendary"));
        new ArmorRoll(Optional.empty(), legendary, List.of(), List.of()).write(chest);
        for (int score : new int[] {60, 100, 200, 300}) {
            Pool pool = pool(helper, score);
            int[] counts = new int[3];
            for (int i = 0; i < 4000; i++) {
                ItemStack result = pool.adorn(chest.copy(), random);
                counts[ArmorRoll.read(result).orElseThrow().gems().size()]++;
            }
            double chance = GearRules.DEFAULT.gemPercent() * score / 10000;
            near(helper, "both slots filled", counts[2] / 4000.0, chance * chance, 0.03);
            near(helper, "one slot filled", counts[1] / 4000.0, 2 * chance * (1 - chance), 0.03);
        }
        var gem = ResourceLocation.parse("slop_armor:old_grudge");
        new ArmorRoll(Optional.empty(), legendary, List.of(), List.of(gem)).write(chest);
        var always = new GearRules(5, 35, 0, GearRules.DEFAULT.odds(), 100, 100);
        var pool = new Pool(helper.getLevel(), always, Optional.empty());
        var capped = new GearRules(5, 35, pool.worth(chest), GearRules.DEFAULT.odds(), 0, 100);
        var limited = new Pool(helper.getLevel(), capped, Optional.of(FindsAt.score(helper, 300)));
        helper.assertTrue(
                ItemStack.isSameItemSameComponents(chest, limited.adorn(chest.copy(), random)),
                "Gems exceeded the limit or a disabled trim rolled");
        var filled = pool.adorn(chest, random);
        var set = ArmorRoll.read(filled).orElseThrow().gems();
        helper.assertTrue(
                set.size() == 2 && set.getFirst().equals(gem) && !set.getLast().equals(gem),
                "Existing gem changed or repeated");
        var trim = filled.get(DataComponents.TRIM);
        helper.assertTrue(
                trim != null
                        && ItemStack.isSameItemSameComponents(
                                filled, pool.adorn(filled.copy(), random)),
                "Replaced an existing trim or gem");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGuardsTrimsActOnTheWearer(GameTestHelper helper) {
        var level = helper.getLevel();
        Mob mob = EntityType.PILLAGER.create(level);
        mob.getRandom().setSeed(695);
        helper.assertTrue(Occupied.give(mob, SlopOccupations.id("guard")), "No occupation");
        for (var slot : EquipmentSlot.values()) {
            if (slot.isArmor()) mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        mob.setItemSlot(EquipmentSlot.CHEST, chest);
        var iron =
                level.registryAccess()
                        .registryOrThrow(Registries.TRIM_MATERIAL)
                        .getHolderOrThrow(TrimMaterials.IRON);
        var patterns = level.registryAccess().registryOrThrow(Registries.TRIM_PATTERN);
        chest.set(
                DataComponents.TRIM,
                new ArmorTrim(iron, patterns.getHolderOrThrow(TrimPatterns.WARD)));
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
        helper.assertValueEqual(
                mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration(), 110, "Ward with iron");
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        helper.assertValueEqual(
                mob.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), 200, "beneficial effect");
        chest.set(
                DataComponents.TRIM,
                new ArmorTrim(iron, patterns.getHolderOrThrow(TrimPatterns.TIDE)));
        near(helper, "swimming", WaterBorn.speed(mob), 1.65, 0.001);
        int air = 100;
        for (int tick = 0; tick < 30; tick++) {
            mob.tickCount = tick;
            air = WaterBorn.breathe(mob, air, left -> left - 1);
        }
        helper.assertValueEqual(air, 90, "Tide breath");
        List<ItemStack> drops = new ArrayList<>();
        chest.set(
                DataComponents.TRIM,
                new ArmorTrim(iron, patterns.getHolderOrThrow(TrimPatterns.RIB)));
        SmeltedDrops.killed(drops::add, level, mob).accept(new ItemStack(Items.BEEF));
        helper.assertTrue(drops.getFirst().is(Items.COOKED_BEEF), "Rib left raw meat");
        chest.set(
                DataComponents.TRIM,
                new ArmorTrim(iron, patterns.getHolderOrThrow(TrimPatterns.SHAPER)));
        near(helper, "no Tide", WaterBorn.speed(mob), 1, 0);
        mob.removeAllEffects();
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
        helper.assertValueEqual(
                mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration(), 200, "no Ward");
        chest.set(
                DataComponents.TRIM,
                new ArmorTrim(iron, patterns.getHolderOrThrow(TrimPatterns.TIDE)));
        Occupied.take(mob);
        near(helper, "Tide after losing the occupation", WaterBorn.speed(mob), 1, 0);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void aGuardDropsTheGemsAndTrimItWore(GameTestHelper helper) {
        var level = helper.getLevel();
        var rules = new GearRules(100, 0, 0, GearRules.DEFAULT.odds(), 100, 100);
        var pool = new Pool(level, rules, Optional.of(FindsAt.score(helper, 300)));
        // Give it the job before the world has a chance to roll a tier.
        Mob mob = EntityType.VINDICATOR.create(level);
        mob.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2, 2, 2)));
        mob.getRandom().setSeed(695);
        helper.assertTrue(Occupied.give(mob, SlopOccupations.id("guard")), "No guard");
        var guard = OccupationFiles.get(SlopOccupations.id("guard")).orElseThrow();
        for (int i = 0; i < 100; i++) {
            mob.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            Kits.equip(level, mob, guard, rules, pool);
            if (WornGems.of(mob).stream()
                    .anyMatch(g -> g.slot() == EquipmentSlot.CHEST && g.place() == 1)) break;
        }
        ItemStack worn = mob.getItemBySlot(EquipmentSlot.CHEST).copy();
        helper.assertTrue(worn.has(DataComponents.TRIM), "No trim");
        helper.assertValueEqual(ArmorRoll.read(worn).orElseThrow().gems().size(), 2, "gems");
        helper.assertTrue(level.addFreshEntity(mob), "Could not spawn guard");
        var player = helper.makeMockServerPlayerInLevel();
        try {
            mob.hurt(level.damageSources().playerAttack(player), 10000);
            var items = level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3));
            helper.assertTrue(
                    items.stream()
                            .anyMatch(item -> {
                                var dropped = item.getItem().copy();
                                dropped.setDamageValue(worn.getDamageValue());
                                return ItemStack.isSameItemSameComponents(worn, dropped);
                            }),
                    "Lost the rolled chestplate, its gems or its trim");
            items.forEach(ItemEntity::discard);
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
