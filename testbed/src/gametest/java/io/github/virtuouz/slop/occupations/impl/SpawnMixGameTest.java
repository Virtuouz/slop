package io.github.virtuouz.slop.occupations.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.Reward;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.mixin.MobAccessor;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleUnaryOperator;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Count the same rolls with one or four survival players at each saved score. */
public final class SpawnMixGameTest implements FabricGameTest {
    private static final int DRAWS = 100_000;

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_mix", timeoutTicks = 1200)
    public void mix(GameTestHelper helper) {
        List<ServerPlayer> players = new ArrayList<>();
        try {
            for (int size : List.of(1, 4)) {
                while (players.size() < size) players.add(join(helper, players.size()));
                for (int score : List.of(0, 60, 100, 200, 300)) {
                    for (ServerPlayer player : players) {
                        CompoundTag saved = player.saveWithoutId(new CompoundTag());
                        CompoundTag attachments = saved.getCompound("fabric:attachments");
                        attachments.putDouble("slop_fortune:score", score);
                        saved.put("fabric:attachments", attachments);
                        player.load(saved);
                    }
                    if (size == 1 && score == 60) {
                        Patrols.count(helper);
                        rewards(helper);
                    }
                    int kind = 0;
                    for (EntityType<? extends Mob> type :
                            List.of(
                                    EntityType.PILLAGER,
                                    EntityType.VINDICATOR,
                                    EntityType.PIGLIN,
                                    EntityType.ZOMBIE)) {
                        count(helper, type, size, score, 551 + kind++);
                    }
                }
            }
        } finally {
            players.forEach(helper.getLevel().getServer().getPlayerList()::remove);
        }
        helper.succeed();
    }

    private static ServerPlayer join(GameTestHelper helper, int index) {
        var server = helper.getLevel().getServer();
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "mix" + index), false);
        var player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(1, 2, 6)));
        return player;
    }

    private static void count(
            GameTestHelper helper, EntityType<? extends Mob> type, int size, int score, int seed) {
        var level = helper.getLevel();
        for (var reason : List.of(MobSpawnType.NATURAL, MobSpawnType.STRUCTURE)) {
            boolean sample =
                    size == 1 && reason == MobSpawnType.NATURAL && type == EntityType.PILLAGER;
            var floor = new BlockPos(4, 15, 4);
            if (sample) helper.setBlock(floor, Blocks.STONE);
            Mob mob = type.create(level);
            mob.moveTo(helper.absoluteVec(new Vec3(4, sample ? 16 : 2, 4)));
            mob.getRandom().setSeed(seed);
            mob.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
            mob.setBaby(false);
            helper.assertTrue(
                    AffixedMobs.isEligible(mob) && Occupied.mayHaveOne(mob), "Ineligible " + type);
            var factors = Fortune.tiers(level, mob).orElseThrow();
            var plan = Occupations.lineup(mob);
            boolean supported = type != EntityType.ZOMBIE;
            helper.assertTrue(plan.isPresent() == supported, "Eligibility " + type);
            var jobs = Chances.suitable(mob, Set.of());
            if (sample) helper.setBlock(floor, Blocks.AIR);
            int[] before = new int[8];
            int[] after = new int[8];
            for (boolean now : List.of(false, true)) {
                var counts = now ? after : before;
                var random = RandomSource.create(seed);
                var roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), random);
                var choices = RandomSource.create(seed + 1000);
                double placeShare = plan.map(Occupations.Lineup::placeShare).orElse(0.0);
                int guards = 0;
                var roles = List.of("guard", "marksman", "miner", "flier", "brewer", "fireworker");
                int[] shares = new int[roles.size()];
                for (int i = 0; i < DRAWS; i++) {
                    var draw =
                            roller.draw(
                                    Tier.NETHER_STAR,
                                    1,
                                    tier -> factors.applyAsDouble(tier.getSerializedName()),
                                    now && plan.isPresent(),
                                    placeShare,
                                    DoubleUnaryOperator.identity());
                    boolean occupied =
                            now
                                    ? draw.occupied()
                                    : supported
                                            && draw.tier() == Tier.NONE
                                            && Chances.happens(level, mob, reason, random);
                    counts[occupied ? 7 : draw.tier().ordinal()]++;
                    if (occupied) {
                        var id = jobs.getRandomValue(choices).orElseThrow();
                        if (id.equals(SlopOccupations.id("guard"))) guards++;
                        if (sample) shares[roles.indexOf(id.getPath())]++;
                    }
                }
                if (sample && now) {
                    SlopOccupations.LOGGER.info(
                            "shares725 score={} plain={} tier={} {} {}",
                            score,
                            counts[0],
                            DRAWS - counts[0] - counts[7],
                            roles,
                            Arrays.toString(shares));
                    for (int j = 0; j < shares.length; j++) {
                        double expected = (j < 2 ? 10 : 4) / 36.0;
                        helper.assertTrue(
                                Math.abs((double) shares[j] / counts[7] - expected) < 0.012,
                                "Wrong weight for " + roles.get(j));
                    }
                }
                SlopOccupations.LOGGER.info(
                        "shares551 {} {} {} {} {} {} {}",
                        size,
                        score,
                        seed,
                        reason,
                        now,
                        guards,
                        Arrays.toString(counts));
            }
            if (!supported) {
                helper.assertTrue(Arrays.equals(before, after), "Changed a zombie roll");
                Chances.onFirstSpawn(level, mob);
                helper.assertTrue(Occupations.of(mob).isEmpty(), "Unexpected occupation");
            } else {
                double expected = score <= 60 ? 18 : score == 100 ? 28 : 50;
                double trades =
                        reason == MobSpawnType.STRUCTURE
                                ? Math.max(expected, (100 - expected) * 0.4)
                                : expected;
                double occupied = after[7] * 100.0 / DRAWS;
                double tiered = 100 - occupied - after[0] * 100.0 / DRAWS;
                helper.assertTrue(
                        Math.abs(occupied - trades) < 0.6 && Math.abs(tiered - expected) < 0.6,
                        "Wrong shares at " + score);
                if (score >= 200) helper.assertTrue(after[0] == 0, "Plain mob at high score");
                if (reason == MobSpawnType.NATURAL) {
                    if (size == 1 && score != 0) {
                        equipment(helper, type, score, seed);
                        if (score == 300) highScore(helper, type, seed);
                    }
                } else {
                    var guard = SlopOccupations.id("guard");
                    helper.assertTrue(Occupations.give(mob, guard), "Guard refused");
                    helper.assertTrue(level.addFreshEntity(mob), "Post missing");
                    helper.assertTrue(
                            level.getEntity(mob.getUUID()) == mob
                                    && Occupations.of(mob).orElseThrow().equals(guard)
                                    && !Mobs.hasTier(mob),
                            "Place lost its guard");
                }
            }
            mob.discard();
        }
    }

    private static void highScore(GameTestHelper helper, EntityType<? extends Mob> type, int seed) {
        var level = helper.getLevel();
        var random = RandomSource.create(seed);
        int tiers = 0, guards = 0, marksmen = 0, miners = 0, fliers = 0;
        // Start a fresh group beyond the earlier structure spawns.
        var floor = new BlockPos(4, 39, 4);
        helper.setBlock(floor, Blocks.STONE);
        for (int i = 0; i < 100; i++) {
            Mob mob = type.create(level);
            mob.moveTo(helper.absoluteVec(new Vec3(4, 40, 4)));
            mob.setPersistenceRequired();
            mob.restrictTo(mob.blockPosition(), 16);
            mob.addTag("watch");
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(mob.blockPosition()),
                    MobSpawnType.STRUCTURE,
                    null);
            mob.setBaby(false);
            mob.getRandom().setSeed(random.nextLong());
            helper.assertTrue(level.addFreshEntity(mob), "Missing post");
            Mob actual = (Mob) level.getEntity(mob.getUUID());
            helper.assertTrue(
                    actual.isPersistenceRequired()
                            && actual.getTags().contains("watch")
                            && actual.getRestrictRadius() == 16
                            && AffixedMobs.alwaysEarns(actual),
                    "Lost structure data");
            if (Mobs.hasTier(actual)) {
                tiers++;
                helper.assertTrue(
                        actual.getType() == (type == EntityType.PIGLIN ? type : EntityType.EVOKER)
                                && Occupations.of(actual).isEmpty(),
                        "Wrong tier holder");
            } else {
                helper.assertTrue(actual == mob, "Replaced a worker");
                switch (Occupations.of(actual).orElseThrow().getPath()) {
                    case "guard" -> guards++;
                    case "marksman" -> marksmen++;
                    case "miner" -> miners++;
                    case "flier" -> fliers++;
                    default -> {}
                }
            }
            actual.discard();
        }
        helper.setBlock(floor, Blocks.AIR);
        if (type == EntityType.PILLAGER)
            helper.assertTrue(miners == 1 && fliers == 1, "Group limits " + miners + " " + fliers);
        helper.assertTrue(tiers >= 30 && tiers <= 70, "Wrong split " + tiers);
        helper.assertTrue(
                type == EntityType.VINDICATOR
                        ? guards == 100 - tiers
                        : guards > 0
                                && Math.abs(guards - marksmen) <= 1
                                && (type != EntityType.PIGLIN || guards + marksmen == 100 - tiers),
                "Unmixed jobs");
        SlopOccupations.LOGGER.info("high551 {} {} {} {}", seed, tiers, guards, marksmen);
    }

    private static void rewards(GameTestHelper helper) {
        var level = helper.getLevel();
        var config = SlopMobAffixes.CONFIG.get();
        for (Tier tier : Tier.values()) {
            if (tier == Tier.NONE) continue;
            var random = RandomSource.create(551);
            int items = 0;
            for (int i = 0; i < DRAWS; i++) {
                for (Reward reward : config.rewards().getOrDefault(tier, List.of())) {
                    items +=
                            reward instanceof Reward.Item item
                                    ? item.roll(random)
                                    : reward.drops(random) ? 1 : 0;
                }
            }
            SlopOccupations.LOGGER.info("reward551 {} {}", tier, (double) items / DRAWS);
            int kind = 551;
            for (EntityType<? extends Mob> type :
                    List.of(
                            EntityType.PILLAGER,
                            EntityType.VINDICATOR,
                            EntityType.PIGLIN,
                            EntityType.EVOKER)) {
                var seeds = RandomSource.create(kind);
                int xp = 0;
                double gear = 0;
                for (int i = 0; i < 128; ) {
                    Mob mob = type.create(level);
                    mob.moveTo(helper.absoluteVec(new Vec3(4, 2, 4)));
                    mob.getRandom().setSeed(seeds.nextLong());
                    level.getRandom().setSeed(seeds.nextLong());
                    if (type != EntityType.EVOKER)
                        mob.finalizeSpawn(
                                level,
                                level.getCurrentDifficultyAt(mob.blockPosition()),
                                MobSpawnType.NATURAL,
                                null);
                    if (!mob.isBaby()) {
                        AffixedMobs.give(mob, tier, List.of());
                        xp += mob.getExperienceReward(level, null);
                        gear += drops(mob, false);
                        i++;
                    }
                    mob.discard();
                }
                SlopOccupations.LOGGER.info(
                        "tier551 {} {} {} {}", kind++, tier, gear / 128, xp / 128.0);
            }
        }
    }

    /** Expected pieces on a player kill without Looting or farm limits. */
    private static double drops(Mob mob, boolean issuedOnly) {
        double sum = 0;
        for (var slot : EquipmentSlot.values()) {
            var stack = mob.getItemBySlot(slot);
            float chance = ((MobAccessor) mob).slop_occupations$dropChance(slot);
            if (!stack.isEmpty()
                    && !stack.is(net.minecraft.tags.ItemTags.BANNERS)
                    && !EnchantmentHelper.has(
                            stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)
                    && (!issuedOnly || chance == 0.05F)) {
                sum += Math.min(1, chance);
            }
        }
        return sum;
    }

    private static void equipment(
            GameTestHelper helper, EntityType<? extends Mob> type, int score, int seed) {
        var level = helper.getLevel();
        var legendary = ResourceLocation.fromNamespaceAndPath("slop_weapons", "legendary");
        for (String job : List.of("guard", "marksman")) {
            if (type == EntityType.VINDICATOR && job.equals("marksman")) continue;
            int samples = job.equals("guard") ? 5000 : 512;
            int legends = 0;
            RandomSource seeds = RandomSource.create(seed);
            double plainXp = 0, equippedXp = 0;
            double plain = 0;
            double equipped = 0;
            double issued = 0;
            for (int i = 0; i < samples; ) {
                Mob mob = type.create(level);
                mob.moveTo(helper.absoluteVec(new Vec3(4, 2, 4)));
                mob.getRandom().setSeed(seeds.nextLong());
                // Vanilla piglins also draw age and armor from the level.
                level.getRandom().setSeed(seeds.nextLong());
                mob.finalizeSpawn(
                        level,
                        level.getCurrentDifficultyAt(mob.blockPosition()),
                        MobSpawnType.NATURAL,
                        null);
                if (!mob.isBaby()) {
                    plainXp += mob.getExperienceReward(level, null);
                    plain += drops(mob, false);
                    helper.assertTrue(
                            Occupations.give(mob, SlopOccupations.id(job)),
                            "Could not give " + job);
                    var weapon = mob.getMainHandItem();
                    helper.assertFalse(Gear.isSpecial(weapon), "Special weapon");
                    if (Weapons.data(weapon).rarity().filter(legendary::equals).isPresent())
                        legends++;
                    equippedXp += mob.getExperienceReward(level, null);
                    equipped += drops(mob, false);
                    issued += drops(mob, true);
                    i++;
                }
                mob.discard();
            }
            SlopOccupations.LOGGER.info(
                    "rarity551 {} {} {} {} {}", score, seed, job, legends, samples);
            SlopOccupations.LOGGER.info(
                    "gear551 {} {} {} {} {} {} {} {}",
                    score,
                    seed,
                    job,
                    plain / samples,
                    equipped / samples,
                    issued / samples,
                    plainXp / samples,
                    equippedXp / samples);
        }
    }
}
