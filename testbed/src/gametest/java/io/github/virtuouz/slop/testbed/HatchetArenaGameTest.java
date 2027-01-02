package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.ScriptedFighter.Mode.*;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;

/**
 * Keep the common input policy, seed, attacker warning schedule and primary target. Observe health
 * before the shared runner removes its actor at tick 166.
 */
public final class HatchetArenaGameTest implements FabricGameTest {
    private static final StaggerTarget BOSS =
            new StaggerTarget() {
                public double capacity(Mob mob) {
                    return 150;
                }

                public void onFull(Mob mob) {}
            };

    private void arena(
            GameTestHelper t, boolean boss, boolean axe, ScriptedFighter.Mode mode, int seed) {
        var table =
                new ScriptedFighter.Table(
                        axe ? "slop_weapons:hatchet" : "minecraft:iron_sword",
                        axe ? 1.28 : 1.7,
                        1,
                        0,
                        axe ? 4 : 3);
        ScriptedFighter.fight(t, table, mode, seed);
        var center = t.absoluteVec(new Vec3(3.5, 2, 3.5));
        var mobs =
                new ArrayList<>(
                        t.getLevel()
                                .getEntitiesOfClass(Husk.class, AABB.ofSize(center, .5, .5, .5)));
        t.assertTrue(mobs.size() == 1, "shared target");
        var actor = t.getLevel().getNearestPlayer(center.x, center.y, center.z, 3, false);
        t.assertTrue(actor != null, "shared player");
        if (boss) {
            Stagger.register(
                    ResourceLocation.parse("testbed:hatchet_fixture"),
                    mob -> mob.getTags().contains("hatchet_fixture") ? BOSS : null);
            mobs.getFirst().addTag("hatchet_fixture");
            mobs.getFirst().getAttribute(Attributes.SCALE).setBaseValue(1.3);
        } else {
            for (double x : new double[] {2.8, 4.2}) {
                var extra = EntityType.HUSK.create(t.getLevel());
                extra.moveTo(t.absoluteVec(new Vec3(x, 2, 3.7)));
                extra.setNoAi(true);
                io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                        extra,
                        io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE,
                        java.util.List.of(),
                        false);
                t.getLevel().addFreshEntity(extra);
                extra.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                extra.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                extra.setHealth(500);
                mobs.add(extra);
            }
        }
        for (var m : mobs) {
            m.getAttribute(Attributes.ARMOR).setBaseValue(13);
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        }
        float[] previous = new float[3], damage = new float[3];
        t.runAfterDelay(
                4,
                () -> {
                    for (int j = 0; j < mobs.size(); j++) previous[j] = mobs.get(j).getHealth();
                });
        int[] hits = {0, 0, 0}, lethal = {0, 0, 0};
        for (int i = 5; i <= 165; i++)
            t.runAfterDelay(
                    i,
                    () -> {
                        for (int j = 0; j < mobs.size(); j++) {
                            float hp = mobs.get(j).getHealth();
                            if (hp < previous[j]) {
                                hits[j]++;
                                damage[j] += previous[j] - hp;
                            }
                            if (lethal[j] == 0 && damage[j] >= (boss ? 100 : 20))
                                lethal[j] = hits[j];
                            previous[j] = hp;
                        }
                    });
        t.runAfterDelay(
                165,
                () ->
                        System.out.printf(
                                Locale.ROOT,
                                "HATCHET,%s,%s,%s,%d,%.3f,%d,%d,%.3f%n",
                                boss ? "boss" : "group",
                                table.item(),
                                mode,
                                seed,
                                damage[0] + damage[1] + damage[2],
                                Arrays.stream(hits).sum(),
                                lethal[0],
                                100 - actor.getHealth()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeskilled0(GameTestHelper t) {
        arena(t, true, true, SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeskilled1(GameTestHelper t) {
        arena(t, true, true, SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeskilled2(GameTestHelper t) {
        arena(t, true, true, SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeskilled3(GameTestHelper t) {
        arena(t, true, true, SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeskilled4(GameTestHelper t) {
        arena(t, true, true, SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxetimed0(GameTestHelper t) {
        arena(t, true, true, TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxetimed1(GameTestHelper t) {
        arena(t, true, true, TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxetimed2(GameTestHelper t) {
        arena(t, true, true, TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxetimed3(GameTestHelper t) {
        arena(t, true, true, TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxetimed4(GameTestHelper t) {
        arena(t, true, true, TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxemasher0(GameTestHelper t) {
        arena(t, true, true, MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxemasher1(GameTestHelper t) {
        arena(t, true, true, MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxemasher2(GameTestHelper t) {
        arena(t, true, true, MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxemasher3(GameTestHelper t) {
        arena(t, true, true, MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxemasher4(GameTestHelper t) {
        arena(t, true, true, MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeblocks0(GameTestHelper t) {
        arena(t, true, true, BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeblocks1(GameTestHelper t) {
        arena(t, true, true, BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeblocks2(GameTestHelper t) {
        arena(t, true, true, BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeblocks3(GameTestHelper t) {
        arena(t, true, true, BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbossaxe", timeoutTicks = 210)
    public void bossaxeblocks4(GameTestHelper t) {
        arena(t, true, true, BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper t) {
        arena(t, true, false, SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper t) {
        arena(t, true, false, SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper t) {
        arena(t, true, false, SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper t) {
        arena(t, true, false, SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper t) {
        arena(t, true, false, SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper t) {
        arena(t, true, false, TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper t) {
        arena(t, true, false, TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper t) {
        arena(t, true, false, TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper t) {
        arena(t, true, false, TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper t) {
        arena(t, true, false, TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper t) {
        arena(t, true, false, MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper t) {
        arena(t, true, false, MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper t) {
        arena(t, true, false, MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper t) {
        arena(t, true, false, MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper t) {
        arena(t, true, false, MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper t) {
        arena(t, true, false, BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper t) {
        arena(t, true, false, BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper t) {
        arena(t, true, false, BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper t) {
        arena(t, true, false, BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetbosssword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper t) {
        arena(t, true, false, BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeskilled0(GameTestHelper t) {
        arena(t, false, true, SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeskilled1(GameTestHelper t) {
        arena(t, false, true, SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeskilled2(GameTestHelper t) {
        arena(t, false, true, SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeskilled3(GameTestHelper t) {
        arena(t, false, true, SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeskilled4(GameTestHelper t) {
        arena(t, false, true, SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxetimed0(GameTestHelper t) {
        arena(t, false, true, TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxetimed1(GameTestHelper t) {
        arena(t, false, true, TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxetimed2(GameTestHelper t) {
        arena(t, false, true, TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxetimed3(GameTestHelper t) {
        arena(t, false, true, TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxetimed4(GameTestHelper t) {
        arena(t, false, true, TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxemasher0(GameTestHelper t) {
        arena(t, false, true, MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxemasher1(GameTestHelper t) {
        arena(t, false, true, MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxemasher2(GameTestHelper t) {
        arena(t, false, true, MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxemasher3(GameTestHelper t) {
        arena(t, false, true, MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxemasher4(GameTestHelper t) {
        arena(t, false, true, MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeblocks0(GameTestHelper t) {
        arena(t, false, true, BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeblocks1(GameTestHelper t) {
        arena(t, false, true, BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeblocks2(GameTestHelper t) {
        arena(t, false, true, BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeblocks3(GameTestHelper t) {
        arena(t, false, true, BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupaxe", timeoutTicks = 210)
    public void groupaxeblocks4(GameTestHelper t) {
        arena(t, false, true, BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper t) {
        arena(t, false, false, SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper t) {
        arena(t, false, false, SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper t) {
        arena(t, false, false, SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper t) {
        arena(t, false, false, SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper t) {
        arena(t, false, false, SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper t) {
        arena(t, false, false, TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper t) {
        arena(t, false, false, TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper t) {
        arena(t, false, false, TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper t) {
        arena(t, false, false, TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper t) {
        arena(t, false, false, TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper t) {
        arena(t, false, false, MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper t) {
        arena(t, false, false, MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper t) {
        arena(t, false, false, MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper t) {
        arena(t, false, false, MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper t) {
        arena(t, false, false, MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper t) {
        arena(t, false, false, BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper t) {
        arena(t, false, false, BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper t) {
        arena(t, false, false, BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper t) {
        arena(t, false, false, BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Hatchetgroupsword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper t) {
        arena(t, false, false, BLOCKS, 4);
    }
}
