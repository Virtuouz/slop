package io.github.virtuouz.slop.occupations.impl;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SpecialistsGameTest implements FabricGameTest {
    // Above the game test's barrier roof.
    private static final Vec3 OPEN = new Vec3(4, 16, 4);
    private static final BlockPos FLOOR = BlockPos.containing(OPEN).below();

    private static boolean offers(Mob mob, String name) {
        return Chances.suitable(mob, Set.of()).unwrap().stream()
                .anyMatch(entry -> entry.data().equals(SlopOccupations.id(name)));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_sites")
    public void siteAndSettingsLimitTheDraw(GameTestHelper helper) {
        Mob mob = TestMobs.create(helper, EntityType.PILLAGER, MobSpawnType.NATURAL, OPEN);
        helper.assertFalse(offers(mob, "miner"), "Nothing to dig");
        helper.setBlock(FLOOR, Blocks.STONE);
        var names = List.of("miner", "flier", "brewer", "fireworker");
        for (String name : names) helper.assertTrue(offers(mob, name), "Missing " + name);
        var mining = new JsonObject();
        mining.addProperty("enabled", false);
        var settings = new JsonObject();
        settings.add("mining", mining);
        OccupationsGameTest.settings(
                OccupationConfig.CODEC.parse(JsonOps.INSTANCE, settings).getOrThrow(),
                () -> helper.assertFalse(offers(mob, "miner"), "Digging disabled"));
        var roof = FLOOR.above(4);
        helper.setBlock(roof, Blocks.GLASS);
        helper.assertFalse(offers(mob, "flier"), "Flier under glass");
        helper.setBlock(roof, Blocks.AIR);
        for (Direction side : Direction.Plane.HORIZONTAL)
            helper.setBlock(FLOOR.above(2).relative(side, 3), Blocks.STONE_BRICKS);
        helper.assertFalse(offers(mob, "fireworker"), "No shot");
        for (Direction side : Direction.Plane.HORIZONTAL)
            helper.setBlock(FLOOR.above(2).relative(side, 3), Blocks.AIR);
        for (String disabled : names) {
            var switches = new JsonObject();
            switches.addProperty(disabled, false);
            var file = new JsonObject();
            file.add("spawns", switches);
            var config = OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
            OccupationsGameTest.settings(
                    config,
                    () -> {
                        for (String name : names)
                            helper.assertTrue(
                                    offers(mob, name) != name.equals(disabled),
                                    disabled + " affected " + name);
                    });
        }
        helper.setBlock(FLOOR, Blocks.AIR);
        mob.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_groups")
    public void oneMinerAndFlierPerGroup(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        var config =
                new OccupationConfig(
                        OccupationConfig.DEFAULT.version(),
                        true,
                        100,
                        false,
                        100,
                        100,
                        100,
                        4,
                        new GearRules(5, 100, 0, GearRules.DEFAULT.odds()),
                        Spawns.DEFAULT,
                        Mining.DEFAULT);
        var seeds = RandomSource.create(725);
        OccupationsGameTest.settings(
                config,
                () -> {
                    for (var reason :
                            List.of(
                                    MobSpawnType.NATURAL,
                                    MobSpawnType.STRUCTURE,
                                    MobSpawnType.PATROL,
                                    MobSpawnType.EVENT)) {
                        Set<String> seen = new HashSet<>();
                        for (int i = 0; i < 128; i++) {
                            var mob = TestMobs.create(helper, EntityType.PILLAGER, reason, OPEN);
                            mob.getRandom().setSeed(seeds.nextLong());
                            helper.assertTrue(helper.getLevel().addFreshEntity(mob), "No pillager");
                            String job = Occupied.of(mob).orElseThrow().getPath();
                            if (!job.equals("guard") && !job.equals("marksman")) {
                                helper.assertTrue(
                                        !mob.getItemBySlot(EquipmentSlot.LEGS).isEmpty(),
                                        "Bare " + job);
                                helper.assertTrue(
                                        !mob.getMainHandItem().isEmpty(), "No tool for " + job);
                                if (job.equals("flier"))
                                    helper.assertTrue(
                                            mob.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA),
                                            "No wings");
                                helper.assertTrue(
                                        seen.add(job)
                                                || job.equals("brewer")
                                                || job.equals("fireworker"),
                                        "Second " + job + " in " + reason);
                            }
                            mob.discard();
                        }
                        helper.assertTrue(
                                seen.size() == 4, "Missing specialists in " + reason + " " + seen);
                    }
                });
        helper.setBlock(FLOOR, Blocks.AIR);
        helper.succeed();
    }
}
