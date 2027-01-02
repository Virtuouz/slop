package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.combat.impl.weapon.mace.Mace;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class MaceGameTest implements FabricGameTest {
    private static ServerPlayer player(GameTestHelper t) {
        return SwingEffectGameTest.player(
                t,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:mace"))));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace")
    public void onlyFullStagger(GameTestHelper t) {
        var a = player(t);
        var b = player(t);
        try {
            var rule = (Mace) WeaponRule.held(a);
            t.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
            var z = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 3.5));
            z.setOnGround(true);
            for (int i = 1; i <= 2; i++) {
                Stagger.add(z, a, 10);
                t.assertTrue(!WeaponSession.staggered(z) && !rule.drive(a, z), "Early disable");
                t.assertTrue(Knockdown.points(z) == i * 10, "Wrong pool");
            }
            // A ranked spawn can require more than three ordinary hits.
            Stagger.add(z, b, Knockdown.capacity(z) - Knockdown.points(z));
            t.assertTrue(
                    Knockdown.kneeling(z) && !WeaponSession.nailed(z),
                    "Filling blow must kneel without pinning");
            t.assertTrue(rule.drive(a, z) && !rule.drive(b, z), "Only one conversion");
            a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            t.assertTrue(!WeaponSession.nailed(z), "Stowed mace retained victim");
            var other = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(5.5, 2, 3.5));
            StaggerBars.interrupt(other, b);
            t.assertFalse(rule.drive(b, other), "Interrupt counted as full");
            t.assertTrue(WeaponSession.fixed(b), "PvP pin");
            var boss = t.spawnWithNoFreeWill(EntityType.WARDEN, new Vec3(5.5, 2, 6.5));
            t.assertTrue(WeaponSession.fixed(boss) && !rule.drive(b, boss), "Boss pin");
        } finally {
            t.getLevel().getServer().getPlayerList().remove(a);
            t.getLevel().getServer().getPlayerList().remove(b);
        }
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_choices", timeoutTicks = 80)
    public void openingExpires(GameTestHelper t) {
        var p = player(t);
        var rule = (Mace) WeaponRule.held(p);
        t.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        t.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
        var z = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        z.setOnGround(true);
        t.assertTrue(
                io.github.virtuouz.slop.combat.impl.move.engine.Weapon.of(p).isPresent(),
                "Mace moves unavailable");
        var neutral = rule.choose(p, null, Steering.NONE);
        t.assertTrue(neutral.tap() == null && neutral.hold().cooldown() == 100, "Fresh opener");
        Stagger.add(z, p, Knockdown.capacity(z));
        Mace.fitKneel(z);
        t.assertTrue(z.getBoundingBox().getYsize() > 1.45, "Kneeling head outside contact volume");
        var nail = rule.choose(p, null, Steering.NONE).tap();
        t.assertTrue(
                nail != null
                        && nail.move().getPath().equals("mace/primed")
                        && nail.cooldown() == 30,
                "Primed opener");
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var shield = rule.choose(p, null, Steering.NONE);
        t.assertTrue(
                shield.tap().move().getPath().equals("mace/shield_primed")
                        && shield.hold().move().getPath().equals("mace/shield_special"),
                "Shield opener");
        t.assertTrue(
                rule.choose(p, null, Steering.of(1)).tap().move().getPath().equals("mace/shield"),
                "Directional input took automatic nail");
        t.runAfterDelay(38, () -> t.assertTrue(Knockdown.kneeling(z), "Kneel too short"));
        t.runAfterDelay(
                42,
                () -> {
                    t.assertTrue(
                            !Knockdown.kneeling(z) && !rule.drive(p, z), "Nail after recovery");
                    t.getLevel().getServer().getPlayerList().remove(p);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_footing")
    public void soilAndDeath(GameTestHelper t) {
        var p = player(t);
        try {
            var rule = (Mace) WeaponRule.held(p);
            int x = 1;
            for (var block :
                    java.util.List.of(
                            Blocks.STONE,
                            Blocks.SAND,
                            Blocks.STONE_SLAB,
                            Blocks.STONE_STAIRS,
                            Blocks.STONE)) {
                var pos = new BlockPos(x, 1, 4);
                t.setBlock(pos, block);
                if (x == 5) t.setBlock(pos.east().above(), Blocks.WATER);
                double y = block == Blocks.STONE_SLAB ? 1.5 : 2;
                var z = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x + .5, y, 4.5));
                z.setOnGround(true);
                Stagger.add(z, p, Knockdown.capacity(z));
                t.assertTrue(rule.drive(p, z), "No pin at " + pos);
                z.kill();
                t.assertFalse(WeaponSession.nailed(z), "Held after death");
                t.assertTrue(
                        t.getLevel().getBlockState(t.absolutePos(pos)).is(block),
                        "Terrain changed");
                x++;
            }
        } finally {
            t.getLevel().getServer().getPlayerList().remove(p);
        }
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_collision")
    public void thrownBodyOnlyHitsOnce(GameTestHelper t) {
        var p = player(t);
        var rule = (Mace) WeaponRule.held(p);
        for (int z = 1; z <= 6; z++) t.setBlock(new BlockPos(3, 1, z), Blocks.STONE);
        p.setPos(t.absoluteVec(new Vec3(3.5, 2, 1.5)));
        var body = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        var next = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.1));
        body.setOnGround(true);
        Stagger.add(body, p, Knockdown.capacity(body));
        t.assertTrue(rule.drive(p, body), "No opening");
        double start = next.getZ();
        body.kill();
        t.assertTrue(Knockdown.points(next) == 0, "Stagger before collision");
        t.runAfterDelay(
                10,
                () -> {
                    t.assertTrue(
                            next.getZ() > start, "The collision should push the second target");
                    t.assertTrue(
                            Knockdown.points(next) == 10,
                            "Expected one impact across the whole flight");
                    t.assertFalse(
                            WeaponSession.nailed(next) || Knockdown.kneeling(next),
                            "Early disable");
                    t.getLevel().getServer().getPlayerList().remove(p);
                    t.succeed();
                });
    }
}
