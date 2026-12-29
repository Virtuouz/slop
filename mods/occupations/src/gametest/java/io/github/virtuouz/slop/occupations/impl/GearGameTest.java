package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** What mobs with an occupation carry and drop, with vanilla's gear only. */
public final class GearGameTest implements FabricGameTest {
    private static final ResourceLocation SEXTON = TestMobs.test("sexton");
    private static final ResourceLocation VERGER = TestMobs.test("verger");

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldLimit(GameTestHelper helper) throws IOException {
        var folder = Files.createTempDirectory(Path.of("."), "occupation-settings");
        try {
            var path = folder.resolve("settings.json");
            var file =
                    new ConfigFile<>(
                            "test",
                            path,
                            OccupationConfig.CODEC,
                            OccupationConfig.DEFAULT,
                            OccupationConfig.UPGRADE);
            for (int limit : List.of(150, 140)) {
                Files.writeString(
                        path, "{\"gear\":{\"best_score\":" + limit + ",\"drop_percent\":7}}");
                helper.assertTrue(file.load(), "Upgrade failed");
                var gear = file.get().gear();
                helper.assertTrue(
                        gear.bestScore() == (limit == 150 ? 0 : limit) && gear.dropPercent() == 7,
                        "Changed custom settings");
            }
            Files.writeString(path, "{\"config_version\":1,\"gear\":{\"best_score\":150}}");
            helper.assertTrue(
                    file.load() && file.get().gear().bestScore() == 150, "Lost explicit 150");
        } finally {
            try (var files = Files.list(folder)) {
                for (var file : files.toList()) Files.delete(file);
            }
            Files.delete(folder);
        }
        helper.succeed();
    }

    /** Finds that are all of one score. */
    private record Always(double score) implements Fortune.Finds {
        @Override
        public ItemStack find(ItemStack stack, RandomSource random) {
            return stack;
        }

        @Override
        public ScoreRange score(Optional<ScoreRange> asked, RandomSource random) {
            return new ScoreRange(score, score);
        }
    }

    private static TagKey<Item> kind(String name) {
        return TagKey.create(Registries.ITEM, SlopOccupations.id("kind/" + name));
    }

    private static GearRules odds(double from, double to) {
        return new GearRules(5, 20, 165, List.of(new GearRules.Step(from, to, 1)));
    }

    /** How often each item comes in this many draws. */
    private static Map<String, Integer> draws(Pool pool, String kind, int count) {
        RandomSource random = RandomSource.create(546);
        Map<String, Integer> drawn = new TreeMap<>();
        for (int i = 0; i < count; i++) {
            ItemStack stack = pool.draw(kind(kind), random);
            drawn.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), 1, Integer::sum);
        }
        return drawn;
    }

    private static void only(GameTestHelper helper, Map<String, Integer> drawn, String... items) {
        helper.assertValueEqual(
                new ArrayList<>(drawn.keySet()), List.of(items), "what is drawn from the pool");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gearIsAsGoodAsTheOddsSay(GameTestHelper helper) {
        var level = helper.getLevel();
        Pool bad = new Pool(level, odds(68, 70), Optional.empty());
        only(helper, draws(bad, "sword", 200), "golden_sword", "wooden_sword");
        Pool good = new Pool(level, odds(133, 133), Optional.empty());
        only(helper, draws(good, "sword", 200), "netherite_sword");
        only(helper, draws(good, "chestplate", 200), "netherite_chestplate");
        // An axe is a mob's iron weapon as much as a sword is, though a player strikes slower.
        Pool iron = new Pool(level, odds(100, 100), Optional.empty());
        helper.assertTrue(draws(iron, "axe", 200).containsKey("iron_axe"), "No iron axes");
        helper.assertFalse(draws(iron, "axe", 200).containsKey("netherite_axe"), "Too good");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theUsualGearIsNoBetterThanSomeDiamond(GameTestHelper helper) {
        Pool usual = new Pool(helper.getLevel(), GearRules.DEFAULT, Optional.empty());
        Map<String, Integer> swords = draws(usual, "sword", 10_000);
        SlopOccupations.LOGGER.info("Usual swords: {}", swords);
        int diamond = swords.getOrDefault("diamond_sword", 0);
        helper.assertTrue(diamond > 300 && diamond < 1_500, diamond + " are of diamond");
        helper.assertFalse(swords.containsKey("netherite_sword"), "Netherite is out of reach");
        helper.succeed();
    }

    /** Whoever makes finds follow the players decides, and the settings only cap it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gearFollowsThePlayersUpToTheBestScore(GameTestHelper helper) {
        var level = helper.getLevel();
        Optional<Fortune.Finds> rich = Optional.of(new Always(150));
        only(helper, draws(new Pool(level, odds(68, 70), rich), "helmet", 200), "netherite_helmet");
        GearRules capped = new GearRules(5, 20, 117, GearRules.DEFAULT.odds());
        only(helper, draws(new Pool(level, capped, rich), "helmet", 200), "diamond_helmet");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyWearsWhatIsSpecial(GameTestHelper helper) {
        ItemStack turtle = new ItemStack(Items.TURTLE_HELMET);
        helper.assertTrue(turtle.is(kind("helmet")), "It would be in the pool");
        helper.assertTrue(Gear.isSpecial(turtle), "It is marked");
        // As good as an iron one, so it would come up.
        Pool pool = new Pool(helper.getLevel(), odds(100, 100), Optional.empty());
        helper.assertFalse(
                draws(pool, "helmet", 2_000).containsKey("turtle_helmet"), "A special helmet");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyAFileAsksForASignature(GameTestHelper helper) {
        // Seeds in a row would all begin alike.
        RandomSource seeds = RandomSource.create(546);
        int carried = 0;
        for (int i = 0; i < 400; i++) {
            Mob verger = TestMobs.plain(helper, EntityType.PIGLIN);
            verger.getRandom().setSeed(seeds.nextLong());
            Occupied.give(verger, VERGER);
            ItemStack held = verger.getMainHandItem();
            helper.assertTrue(
                    held.is(Items.LANTERN) || held.is(Items.IRON_SHOVEL), "It holds " + held);
            carried += held.is(Items.LANTERN) ? 1 : 0;
            verger.discard();
        }
        helper.assertTrue(Math.abs(carried - 120) < 40, carried + " of 400 carry it, not 30%");
        helper.succeed();
    }

    private static void settings(double drop, double bare, Runnable run) {
        GearRules usual = GearRules.DEFAULT;
        OccupationsGameTest.settings(
                new OccupationConfig(
                        OccupationConfig.DEFAULT.version(),
                        true,
                        2,
                        true,
                        40,
                        35,
                        25,
                        4,
                        new GearRules(drop, bare, usual.bestScore(), usual.odds()),
                        Spawns.DEFAULT,
                        Mining.DEFAULT),
                run);
    }

    /** Kills it as a player does, and returns what fell. */
    private static List<ItemStack> killed(GameTestHelper helper, Mob mob, ServerPlayer player) {
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 10_000);
        List<ItemStack> fell = new ArrayList<>();
        helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3))
                .forEach(item -> {
                    fell.add(item.getItem());
                    item.discard();
                });
        mob.discard();
        return fell;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatItHasMayFall(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(new Vec3(4, 0, 6));
            settings(
                    100,
                    0,
                    () -> {
                        Mob guard = TestMobs.with(helper, EntityType.PIGLIN, TestMobs.GUARD);
                        List<Item> had = new ArrayList<>();
                        guard.getAllSlots().forEach(stack -> had.add(stack.getItem()));
                        had.removeIf(item -> item == Items.AIR);
                        helper.assertValueEqual(had.size(), 5, "pieces with no place bare");
                        List<ItemStack> fell = killed(helper, guard, player);
                        for (Item item : had) {
                            helper.assertTrue(
                                    fell.stream().anyMatch(stack -> stack.is(item)),
                                    "No " + item + " fell");
                        }
                    });
            settings(
                    0,
                    0,
                    () -> {
                        Mob guard = TestMobs.with(helper, EntityType.PIGLIN, TestMobs.GUARD);
                        helper.assertTrue(
                                killed(helper, guard, player).isEmpty(), "Something fell");
                        // Its own chance is what the file says.
                        Mob sexton = TestMobs.with(helper, EntityType.PIGLIN, SEXTON);
                        helper.assertTrue(
                                killed(helper, sexton, player).stream()
                                        .anyMatch(stack -> stack.is(Items.LANTERN)),
                                "The signature item didn't fall");
                    });
        }
        helper.succeed();
    }

    /** What a player's own item is falls also where too many were killed. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aFarmYieldsNoGear(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(new Vec3(4, 0, 6));
            try {
                Mobs.provideFarmLimit((killer, mob) -> false);
                settings(
                        100,
                        0,
                        () -> {
                            Mob guard = TestMobs.with(helper, EntityType.PIGLIN, TestMobs.GUARD);
                            helper.assertTrue(
                                    killed(helper, guard, player).isEmpty(), "A farm yields gear");
                            Mob thief = TestMobs.with(helper, EntityType.PIGLIN, TestMobs.GUARD);
                            thief.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
                            thief.setGuaranteedDrop(EquipmentSlot.MAINHAND);
                            helper.assertTrue(
                                    killed(helper, thief, player).stream()
                                            .anyMatch(stack -> stack.is(Items.TRIDENT)),
                                    "A player's trident is gone");
                        });
            } finally {
                Mobs.provideFarmLimit((killer, mob) -> true);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyGivesUpASignature(GameTestHelper helper) {
        Mob sexton = TestMobs.with(helper, EntityType.PIGLIN, SEXTON);
        helper.assertTrue(
                Occupied.wouldGiveUpWeapon(
                        sexton, new ItemStack(Items.IRON_SHOVEL), sexton.getMainHandItem()),
                "It takes a shovel instead");
        sexton.discard();
        helper.succeed();
    }
}
