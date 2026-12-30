package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.mob.Factions;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.factions.Rules;
import io.github.virtuouz.slop.factions.SlopFactions;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

public final class FactionsTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_together")
    public void aTitleIsNotAGivenName(GameTestHelper h) {
        Rules before = SlopFactions.CONFIG.get();
        try {
            SlopFactions.CONFIG.save(new Rules(true, 20, 16, 48, 25, false, 10, 25));
            var level = h.getLevel();
            var guard = EntityType.PILLAGER.create(level);
            h.assertTrue(
                    Occupations.give(guard, ResourceLocation.parse("slop_occupations:guard")),
                    "No guard");
            h.assertTrue(
                    Factions.of(guard)
                            .orElseThrow()
                            .equals(ResourceLocation.parse("slop_testbed_test:watch")),
                    "Occupation lost to type");
            var mob = EntityType.ZOMBIE.create(level);
            AffixedMobs.assign(mob, Tier.IRON, List.of(), false);
            h.assertTrue(
                    Factions.of(mob)
                            .orElseThrow()
                            .equals(ResourceLocation.parse("slop_factions:night")),
                    "Lost the night");
            AffixedMobs.rename(mob, Component.literal("Mine"));
            h.assertTrue(Factions.of(mob).isEmpty(), "Took a named mob");
            for (Tier tier : List.of(Tier.NETHERITE, Tier.NETHER_STAR)) {
                var boss = EntityType.ZOMBIE.create(level);
                AffixedMobs.assign(boss, tier, List.of(), false);
                h.assertTrue(Factions.of(boss).isEmpty(), "Took a miniboss");
            }
        } finally {
            SlopFactions.CONFIG.save(before);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_raid")
    public void aRaidKeepsItsWaveAndGetsTrades(GameTestHelper h) {
        Rules before = SlopFactions.CONFIG.get();
        var level = h.getLevel();
        var raid =
                new net.minecraft.world.entity.raid.Raid(
                        553, level, h.absolutePos(net.minecraft.core.BlockPos.ZERO));
        try {
            SlopFactions.CONFIG.save(new Rules(true, 20, 16, 48, 25, false, 10, 25));
            var guard = EntityType.VINDICATOR.create(level);
            var shooter = EntityType.PILLAGER.create(level);
            AffixedMobs.assign(guard, Tier.NONE, List.of(), false);
            AffixedMobs.assign(shooter, Tier.NONE, List.of(), false);
            guard.getRandom().setSeed(553);
            shooter.getRandom().setSeed(554);
            raid.joinRaid(1, guard, h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)), false);
            raid.joinRaid(
                    1, shooter, h.absolutePos(new net.minecraft.core.BlockPos(3, 1, 1)), false);
            h.assertTrue(
                    raid.getAllRaiders().size() == 2
                            && guard.getCurrentRaid() == raid
                            && shooter.getCurrentRaid() == raid,
                    "Changed the raid wave");
            h.assertTrue(
                    Occupations.of(guard).isPresent() && Occupations.of(shooter).isPresent(),
                    "Missing raid trade");
        } finally {
            raid.getAllRaiders().forEach(net.minecraft.world.entity.Entity::discard);
            SlopFactions.CONFIG.save(before);
        }
        h.succeed();
    }
}
