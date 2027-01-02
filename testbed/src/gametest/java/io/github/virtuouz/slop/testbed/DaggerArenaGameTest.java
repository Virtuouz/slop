package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Compare the same eight-second encounter and count damaging health transitions. */
public final class DaggerArenaGameTest implements FabricGameTest {
    private static Optional<ResourceLocation> piece(String name) {
        return Optional.of(ResourceLocation.parse("slop_weapons:" + name));
    }

    private void arena(
            GameTestHelper test, String kit, boolean boss, ScriptedFighter.Mode mode, int seed) {
        boolean sword = kit.equals("sword");
        boolean pair = kit.equals("pair");
        String id = sword ? "minecraft:iron_sword" : "slop_weapons:dagger";
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
        if (!sword) {
            var data =
                    new WeaponData(
                                    .5,
                                    piece("common"),
                                    piece("iron"),
                                    piece("shiv_blade"),
                                    piece("short_grip"),
                                    List.of(),
                                    List.of(),
                                    Optional.empty(),
                                    1)
                            .withBase(Base.CRAFTED);
            stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
            Weapons.refresh(stack, test.getLevel().registryAccess());
        }
        var enemies = new ArrayList<Mob>();
        if (boss) {
            var enemy = Bosses.type("aveline").create(test.getLevel());
            var pos = test.absoluteVec(new Vec3(3.5, 2, 3.5));
            enemy.moveTo(pos.x, pos.y, pos.z, 180, 0);
            test.getLevel().addFreshEntity(enemy);
            enemy.finishArrival();
            enemy.setNoAi(true);
            enemies.add(enemy);
        } else {
            for (int x = 2; x <= 4; x++) {
                var enemy = EntityType.HUSK.create(test.getLevel());
                enemy.moveTo(test.absoluteVec(new Vec3(x + .5, 2, 3.5)));
                enemy.setNoAi(true);
                io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                        enemy, io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE, List.of(), false);
                test.getLevel().addFreshEntity(enemy);
                enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                enemy.setHealth(500);
                enemy.getAttribute(Attributes.ARMOR).setBaseValue(15);
                enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                enemies.add(enemy);
            }
        }
        var row =
                new ScriptedFighter.Table(
                        id, sword ? 2.1 : pair ? 1.35 : .86, sword ? 0 : 1, 0, pair ? 1 : 3);
        ScriptedFighter.arena(
                test, row, mode, seed, stack, pair, enemies, kit + (boss ? ",boss" : ",group"));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupskilled0(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupskilled1(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupskilled2(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupskilled3(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupskilled4(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossskilled0(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossskilled1(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossskilled2(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossskilled3(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossskilled4(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGrouptimed0(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGrouptimed1(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGrouptimed2(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGrouptimed3(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGrouptimed4(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBosstimed0(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBosstimed1(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBosstimed2(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBosstimed3(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBosstimed4(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupmasher0(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupmasher1(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupmasher2(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupmasher3(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupmasher4(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossmasher0(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossmasher1(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossmasher2(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossmasher3(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossmasher4(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupblocks0(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupblocks1(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupblocks2(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupblocks3(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordGroup", timeoutTicks = 210)
    public void swordGroupblocks4(GameTestHelper t) {
        arena(t, "sword", false, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossblocks0(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossblocks1(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossblocks2(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossblocks3(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerswordBoss", timeoutTicks = 210)
    public void swordBossblocks4(GameTestHelper t) {
        arena(t, "sword", true, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupskilled0(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupskilled1(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupskilled2(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupskilled3(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupskilled4(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossskilled0(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossskilled1(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossskilled2(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossskilled3(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossskilled4(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGrouptimed0(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGrouptimed1(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGrouptimed2(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGrouptimed3(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGrouptimed4(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBosstimed0(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBosstimed1(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBosstimed2(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBosstimed3(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBosstimed4(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupmasher0(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupmasher1(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupmasher2(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupmasher3(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupmasher4(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossmasher0(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossmasher1(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossmasher2(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossmasher3(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossmasher4(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupblocks0(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupblocks1(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupblocks2(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupblocks3(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleGroup", timeoutTicks = 210)
    public void singleGroupblocks4(GameTestHelper t) {
        arena(t, "single", false, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossblocks0(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossblocks1(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossblocks2(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossblocks3(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggersingleBoss", timeoutTicks = 210)
    public void singleBossblocks4(GameTestHelper t) {
        arena(t, "single", true, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupskilled0(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupskilled1(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupskilled2(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupskilled3(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupskilled4(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossskilled0(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossskilled1(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossskilled2(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossskilled3(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossskilled4(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGrouptimed0(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGrouptimed1(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGrouptimed2(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGrouptimed3(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGrouptimed4(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBosstimed0(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBosstimed1(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBosstimed2(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBosstimed3(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBosstimed4(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupmasher0(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupmasher1(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupmasher2(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupmasher3(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupmasher4(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossmasher0(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossmasher1(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossmasher2(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossmasher3(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossmasher4(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupblocks0(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupblocks1(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupblocks2(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupblocks3(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairGroup", timeoutTicks = 210)
    public void pairGroupblocks4(GameTestHelper t) {
        arena(t, "pair", false, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossblocks0(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossblocks1(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossblocks2(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossblocks3(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "DaggerpairBoss", timeoutTicks = 210)
    public void pairBossblocks4(GameTestHelper t) {
        arena(t, "pair", true, ScriptedFighter.Mode.BLOCKS, 4);
    }
}
