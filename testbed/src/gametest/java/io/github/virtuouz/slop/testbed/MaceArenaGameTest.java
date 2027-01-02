package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Locale;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Keep the shared five seeds, warnings, input and target. Only the field changes. */
public final class MaceArenaGameTest implements FabricGameTest {
    private static final StaggerTarget BOSS =
            new StaggerTarget() {
                public double capacity(Mob mob) {
                    return 150;
                }

                public void onFull(Mob mob) {}
            };

    private void arena(
            GameTestHelper test, boolean boss, String item, ScriptedFighter.Mode mode, int seed) {
        ScriptedFighter.fight(
                test, new ScriptedFighter.Table("slop_weapons:" + item, 1.55, 6, 1, 4), mode, seed);
        var center = test.absoluteVec(new Vec3(3.5, 2, 3.5));
        var field =
                new ArrayList<>(
                        test.getLevel()
                                .getEntitiesOfClass(Husk.class, AABB.ofSize(center, .5, .5, .5)));
        test.assertTrue(field.size() == 1, "Missing primary target");
        var actor = test.getLevel().getNearestPlayer(center.x, center.y, center.z, 3, false);
        test.assertTrue(actor != null, "Missing fighter");
        if (boss) {
            Stagger.register(
                    ResourceLocation.parse("testbed:mace_boss"),
                    mob -> mob.getTags().contains("mace_boss") ? BOSS : null);
            field.getFirst().addTag("mace_boss");
            field.getFirst().getAttribute(Attributes.SCALE).setBaseValue(1.3);
        } else {
            for (double x : new double[] {2.7, 4.3}) {
                var side = EntityType.HUSK.create(test.getLevel());
                side.setPos(test.absoluteVec(new Vec3(x, 2, 3.7)));
                side.setNoAi(true);
                AffixedMobs.assign(side, Tier.NONE, java.util.List.of(), false);
                test.getLevel().addFreshEntity(side);
                side.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                side.getAttribute(Attributes.ARMOR).setBaseValue(15);
                side.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                side.setHealth(500);
                field.add(side);
            }
        }
        int[] count = {0, 0};
        float[] last = {500, 500, 500};
        float[] damage = {0, 0, 0};
        for (int i = 5; i <= 165; i++)
            test.runAfterDelay(
                    i,
                    () -> {
                        for (int j = 0; j < field.size(); j++) {
                            float hp = field.get(j).getHealth();
                            if (hp < last[j]) {
                                damage[j] += last[j] - hp;
                                if (j == 0) count[0]++;
                            }
                            last[j] = hp;
                        }
                        if (count[1] == 0 && damage[0] >= (boss ? 100 : 20)) count[1] = count[0];
                    });
        test.runAfterDelay(
                165,
                () ->
                        System.out.printf(
                                Locale.ROOT,
                                "MACEARENA,%s,%s,%s,%d,%.3f,%.3f,%d%n",
                                boss ? "boss" : "group",
                                item,
                                mode,
                                seed,
                                damage[0] + damage[1] + damage[2],
                                100 - actor.getHealth(),
                                count[1]));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_sword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper test) {
        arena(test, true, "sword", ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceskilled0(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceskilled1(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceskilled2(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceskilled3(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceskilled4(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacetimed0(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacetimed1(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacetimed2(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacetimed3(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacetimed4(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacemasher0(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacemasher1(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacemasher2(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacemasher3(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmacemasher4(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceblocks0(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceblocks1(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceblocks2(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceblocks3(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_boss_mace", timeoutTicks = 210)
    public void bossmaceblocks4(GameTestHelper test) {
        arena(test, true, "mace", ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_sword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper test) {
        arena(test, false, "sword", ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceskilled0(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceskilled1(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceskilled2(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceskilled3(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceskilled4(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacetimed0(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacetimed1(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacetimed2(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacetimed3(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacetimed4(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacemasher0(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacemasher1(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacemasher2(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacemasher3(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmacemasher4(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceblocks0(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceblocks1(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceblocks2(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceblocks3(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "mace_group_mace", timeoutTicks = 210)
    public void groupmaceblocks4(GameTestHelper test) {
        arena(test, false, "mace", ScriptedFighter.Mode.BLOCKS, 4);
    }
}
