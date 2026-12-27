package io.github.virtuouz.slop.fortune.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.fortune.SlopFortune;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** The odds with all mods together, which roll the finds and have the tiers of mobs. */
public final class FortuneTogetherGameTest implements FabricGameTest {
    private static final Item[] GEAR = {
        Items.IRON_SWORD,
        Items.IRON_HELMET,
        Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,
        Items.IRON_BOOTS
    };
    private static final double ENCHANTED = 27;

    private static ChestFinds finds(GameTestHelper helper, double score) {
        return new ChestFinds(score, FortuneFiles.get(), helper.getLevel().registryAccess());
    }

    private static void say(String text, Object... values) {
        SlopFortune.LOGGER.info(String.format(Locale.ROOT, text, values));
    }

    /** A new metal's axe counts like the one it strikes as. Its other tools count as little. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void axesOfNewMetalsHaveTheirWorth(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        String[][] pairs = {{"copper", "stone"}, {"steel", "iron"}};
        for (String[] pair : pairs) {
            for (String tool : List.of("axe", "pickaxe")) {
                ItemStack ours = item("slop_metals:" + pair[0] + "_" + tool);
                ItemStack games = item("minecraft:" + pair[1] + "_" + tool);
                helper.assertValueEqual(
                        Worth.of(ours, registries),
                        Worth.of(games, registries),
                        "worth of " + ours);
                helper.assertTrue(
                        Worth.of(ours, registries).isPresent() == tool.equals("axe"),
                        "Whether " + ours + " counts");
            }
        }
        helper.succeed();
    }

    private static ItemStack item(String id) {
        return new ItemStack(
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow());
    }

    private static void near(
            GameTestHelper helper, String what, double is, double should, double off) {
        helper.assertTrue(
                Math.abs(is - should) <= off, what + " is " + is + " instead of " + should);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void findsHaveTheOddsOfTheIssue(GameTestHelper helper) {
        RandomSource random = RandomSource.create(490);
        int n = 5_000;
        for (double score : new double[] {60, 80, 100, 117, 133, 150, 165}) {
            List<ItemStack> found = new ArrayList<>();
            double most = 0;
            int rolled = 0;
            for (int i = 0; i < n; i++) {
                ItemStack stack =
                        finds(helper, score)
                                .find(new ItemStack(GEAR[random.nextInt(GEAR.length)]), random);
                found.add(stack);
                most =
                        Math.max(
                                most,
                                Worth.of(stack, helper.getLevel().registryAccess()).orElseThrow());
                rolled += Gear.isRolled(stack) ? 1 : 0;
            }
            FortuneCommand.Finds odds =
                    FortuneCommand.Finds.of(found, score, helper.getLevel().registryAccess());
            say(
                    "finds at %.0f: %.1f worse, %.1f same, %.1f better, %.1f far; best %.0f,"
                            + " rolled %.0f%%",
                    score,
                    odds.worse(),
                    odds.same(),
                    odds.better(),
                    odds.far(),
                    most,
                    100.0 * rolled / n);
            helper.assertTrue(most <= 165 + 1e-6, "An ordinary chest gave " + most);
            if (score >= 100 && score <= 133) {
                near(helper, "Worse at " + score, odds.worse(), 48, 4);
                near(helper, "Same at " + score, odds.same(), 39, 4);
                near(helper, "Better at " + score, odds.better(), 13, 3);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsHaveTheOddsOfTheIssue(GameTestHelper helper) {
        RandomSource random = RandomSource.create(490);
        String[] tiers = {"leather", "gold", "iron", "diamond", "netherite", "nether_star"};
        double[][] table = {
            {60, 12, 4.5, 1.3, 0.2, 0, 0},
            {100, 16, 8, 3, 0.9, 0.09, 0.01},
            {133, 20, 14, 10, 3.6, 0.35, 0.05},
            {165, 18, 20, 23, 8, 0.85, 0.15},
            {210, 12, 22, 38, 16, 1.6, 0.4}
        };
        int n = 400_000;
        for (double[] row : table) {
            var factors = FortuneFiles.get().mobs().factors(row[0]);
            Map<String, Integer> counts = new HashMap<>();
            for (int i = 0; i < n; i++) {
                counts.merge(Fortune.dice().orElseThrow().roll(factors, random), 1, Integer::sum);
            }
            StringBuilder said = new StringBuilder();
            for (int i = 0; i < tiers.length; i++) {
                double wanted = row[i + 1] / 100;
                int count = counts.getOrDefault(tiers[i], 0);
                said.append(String.format(Locale.ROOT, " %s %.3f", tiers[i], 100.0 * count / n));
                near(
                        helper,
                        tiers[i] + " at " + row[0],
                        count,
                        n * wanted,
                        5 * Math.sqrt(n * wanted * (1 - wanted)));
            }
            say("mobs at %.0f:%s", row[0], said);
        }
        helper.succeed();
    }

    private static ServerPlayer dressed(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "fortune"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(1, 2, 1)));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        Players.update(player, 0);
        return player;
    }

    /** Share of iron mobs or higher among zombies that come into the world this way. */
    private static double strong(GameTestHelper helper, MobSpawnType reason, int n) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(6, 2, 6));
        RandomSource seeds = RandomSource.create(490);
        int strong = 0;
        for (int i = 0; i < n; i++) {
            Zombie zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(pos, 0, 0);
            zombie.getRandom().setSeed(seeds.nextLong());
            zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
            AffixedMobs.onFirstSpawn(zombie);
            Tier tier = AffixedMobs.get(zombie).tier();
            strong += tier.compareTo(Tier.IRON) >= 0 ? 1 : 0;
            zombie.discard();
        }
        return 100.0 * strong / n;
    }

    /**
     * Through the real way a mob takes. Whatever is still locked counts as the highest open one.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_spawns")
    public void naturalMobsFollowThePlayerAndSpawnersDoNot(GameTestHelper helper) {
        ServerPlayer player = dressed(helper);
        try {
            double natural = strong(helper, MobSpawnType.NATURAL, 5_000);
            double generated = strong(helper, MobSpawnType.CHUNK_GENERATION, 5_000);
            double spawner = strong(helper, MobSpawnType.SPAWNER, 5_000);
            double raid = strong(helper, MobSpawnType.EVENT, 5_000);
            Fortune.provide(null);
            double without = strong(helper, MobSpawnType.NATURAL, 5_000);
            say(
                    "iron or higher: natural %.1f, generated %.1f, spawner %.1f, raid %.1f,"
                            + " without the mod %.1f",
                    natural, generated, spawner, raid, without);
            near(helper, "Natural", natural, 14, 2.5);
            near(helper, "Generated", generated, 14, 2.5);
            near(helper, "Spawner", spawner, 4, 1.4);
            near(helper, "Raid", raid, 4, 1.4);
            near(helper, "Without the mod", without, 4, 1.4);
        } finally {
            Fortune.provide(new Odds());
            player.discard();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /**
     * How fast the score climbs for somebody who always puts on the best they find.
     *
     * @param room how much better the finds are there
     * @param enchanted what each piece worn has on top
     * @param counted whether finds go by that too, as they do
     */
    private static double[] climb(
            GameTestHelper helper,
            double start,
            double room,
            double enchanted,
            boolean counted,
            int[] stops) {
        RandomSource random = RandomSource.create(490);
        int players = 60;
        double[] scores = new double[stops.length];
        for (int p = 0; p < players; p++) {
            double[] worn = new double[GEAR.length];
            Arrays.fill(worn, start + enchanted);
            int stop = 0;
            for (int found = 0; stop < stops.length; found++) {
                double score = 0.4 * worn[0] + 0.6 * (worn[1] + worn[2] + worn[3] + worn[4]) / 4;
                if (found == stops[stop]) {
                    scores[stop++] += score / players;
                }
                int slot = random.nextInt(GEAR.length);
                ItemStack stack =
                        finds(helper, score + room - (counted ? 0 : enchanted))
                                .find(new ItemStack(GEAR[slot]), random);
                double worth =
                        Worth.of(stack, helper.getLevel().registryAccess()).orElseThrow()
                                + enchanted;
                worn[slot] = Math.max(worn[slot], worth);
            }
        }
        return scores;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void alwaysWearingTheBestEndsAtTheLimitOfChests(GameTestHelper helper) {
        int[] stops = {0, 5, 10, 20, 40, 80, 160, 320};
        double[][] cases = {
            {100, 0, 0, 1},
            {133, 0, 0, 1},
            {100, 20, 0, 1},
            {100, 0, ENCHANTED, 1},
            {133, 0, ENCHANTED, 1},
            // To compare: finds that leave the enchantments out.
            {100, 0, ENCHANTED, 0},
            {133, 0, ENCHANTED, 0}
        };
        for (double[] each : cases) {
            double[] scores = climb(helper, each[0], each[1], each[2], each[3] == 1, stops);
            StringBuilder said = new StringBuilder();
            for (int i = 0; i < stops.length; i++) {
                said.append(String.format(Locale.ROOT, " %d: %.0f", stops[i], scores[i]));
                helper.assertTrue(
                        scores[i] <= 165 + each[2] + 1e-6, "Chests alone bring " + scores[i]);
            }
            say(
                    "climb from %.0f, room %+.0f, enchantments %.0f (%s), finds of gear:%s",
                    each[0], each[1], each[2], each[3] == 1 ? "counted" : "left out", said);
        }
        helper.succeed();
    }

    private static double micros(int times, Runnable what) {
        for (int i = 0; i < times; i++) {
            what.run(); // Once for the compiler.
        }
        long start = System.nanoTime();
        for (int i = 0; i < times; i++) {
            what.run();
        }
        return (System.nanoTime() - start) / 1000.0 / times;
    }

    /** Only written down, as a busy machine must not fail a test. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_cost")
    public void whatItCosts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            players.add(dressed(helper));
        }
        Function<String, LootTable> table =
                id ->
                        level.getServer()
                                .reloadableRegistries()
                                .getLootTable(
                                        ResourceKey.create(
                                                Registries.LOOT_TABLE, ResourceLocation.parse(id)));
        Vec3 at = helper.absoluteVec(Vec3.ZERO);
        try {
            Odds odds = new Odds();
            BlockPos pos = BlockPos.containing(at);
            say(
                    "cost of the odds of one mob beside 10 players: %.2f us",
                    micros(20_000, () -> odds.tiers(level, pos, MobSpawnType.NATURAL)));
            say(
                    "cost of one player each second: %.1f us",
                    micros(5_000, () -> Players.update(players.get(0), 0)));
            say(
                    "whole spawn: with %.1f us",
                    micros(1, () -> strong(helper, MobSpawnType.NATURAL, 3_000)) / 3_000);
            for (String id :
                    List.of(
                            "minecraft:chests/simple_dungeon",
                            "minecraft:chests/abandoned_mineshaft",
                            "minecraft:chests/village/village_weaponsmith",
                            "minecraft:chests/village/village_armorer",
                            "minecraft:chests/stronghold_corridor",
                            "minecraft:chests/bastion_other",
                            "minecraft:chests/end_city_treasure",
                            "slop_poi:chests/armory",
                            "slop_poi:chests/hoard")) {
                LootTable chest = table.apply(id);
                Runnable open = () -> openOnce(level, at, chest, players.get(0));
                double with = micros(1_000, open);
                Fortune.provide(null);
                double without = micros(1_000, open);
                Fortune.provide(new Odds());
                List<ItemStack> found = FortuneCommand.open(level, at, chest, 133, 2_000);
                say(
                        "%s: %.0f us, without the mod %.0f us; %.2f pieces of gear in a chest",
                        id, with, without, found.size() / 2_000.0);
            }
            Fortune.provide(null);
            say(
                    "whole spawn: without %.1f us",
                    micros(1, () -> strong(helper, MobSpawnType.NATURAL, 3_000)) / 3_000);
        } finally {
            Fortune.provide(new Odds());
            players.forEach(level.getServer().getPlayerList()::remove);
        }
        helper.succeed();
    }

    private static void openOnce(ServerLevel level, Vec3 at, LootTable table, ServerPlayer by) {
        table.getRandomItems(
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, at)
                        .withParameter(LootContextParams.THIS_ENTITY, by)
                        .create(LootContextParamSets.CHEST));
    }
}
