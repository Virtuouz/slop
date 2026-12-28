package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.biome.BiomeLife;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;

/** The same residents.json as in Biomes, with the other mods installed. */
public final class LifeTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "biome_life")
    public void residentsGetTheirOwnTierChances(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new ChunkPos(helper.absolutePos(BlockPos.ZERO)).getMiddleBlockPosition(152);
        String usual = level.getBiome(pos).unwrapKey().orElseThrow().location().toString();
        ResourceLocation bula = ResourceLocation.parse("slop_bosses:bula");
        long time = level.getDayTime();
        try {
            helper.assertFalse(BiomeLife.prefers(level, pos, bula), "Everywhere prefers Bula");
            helper.assertTrue(
                    BiomeLife.eliteFactor(level, pos, EntityType.getKey(EntityType.HOGLIN)) == 1,
                    "Ordinary land");
            fill(level, pos, "slop_biomes_test:mire");
            helper.assertTrue(BiomeLife.prefers(level, pos, bula), "The mire names Bula");
            helper.assertFalse(
                    BiomeLife.prefers(level, pos, ResourceLocation.parse("another:bula")),
                    "Wrong namespace");
            level.setDayTime(6000);
            level.updateSkyBrightness();
            count(helper, pos, 0.25);
            level.setDayTime(18000);
            level.updateSkyBrightness();
            count(helper, pos, 0.8);
        } finally {
            fill(level, pos, usual);
            level.setDayTime(time);
            level.updateSkyBrightness();
        }
        helper.succeed();
    }

    private static void count(GameTestHelper helper, BlockPos pos, double hoglinShare) {
        ServerLevel level = helper.getLevel();
        var list =
                level.getChunkSource()
                        .getGenerator()
                        .getMobsAt(
                                level.getBiome(pos),
                                level.structureManager(),
                                MobCategory.MONSTER,
                                pos);
        RandomSource random = RandomSource.create(388);
        int n = 1_200;
        int hogs = 0;
        int eliteHogs = 0;
        int eliteBlazes = 0;
        for (int i = 0; i < n; i++) {
            var type = list.getRandom(random).orElseThrow().type;
            Mob mob = (Mob) type.create(level);
            mob.moveTo(pos, 0, 0);
            // The game gives each new entity a fresh seed unrelated to the world's.
            mob.getRandom().setSeed(random.nextLong());
            helper.assertTrue(level.addFreshEntity(mob), "Failed spawn");
            boolean elite =
                    AffixedMobs.get(mob).tier() != Tier.NONE || AffixedMobs.waiting().contains(mob);
            mob.discard();
            if (type == EntityType.HOGLIN) {
                hogs++;
                if (elite) {
                    eliteHogs++;
                }
            } else {
                helper.assertTrue(type == EntityType.BLAZE, "Unexpected " + type);
                if (elite) {
                    eliteBlazes++;
                }
            }
        }
        check(helper, "Hoglins", hogs, n, hoglinShare);
        // Base tier chance 28%, halved here, then quadrupled for hoglins alone.
        check(helper, "Elite blazes", eliteBlazes, n - hogs, 0.28 * 0.5);
        check(helper, "Elite hoglins", eliteHogs, hogs, 0.28 * 0.5 * 4);
    }

    private static void check(GameTestHelper helper, String what, int count, int n, double p) {
        // Conditional on the number of this type, the elite count has binomial variance np(1-p).
        double tolerance = 5 * Math.sqrt(n * p * (1 - p));
        helper.assertTrue(
                n > 0 && Math.abs(count - n * p) <= tolerance,
                what + " " + count + " of " + n + ", expected " + p);
    }

    private static void fill(ServerLevel level, BlockPos pos, String biome) {
        level.getServer()
                .getCommands()
                .performPrefixedCommand(
                        level.getServer()
                                .createCommandSourceStack()
                                .withPosition(pos.getCenter())
                                .withSuppressedOutput(),
                        "fillbiome ~-8 ~-6 ~-8 ~7 ~6 ~7 " + biome);
    }
}
