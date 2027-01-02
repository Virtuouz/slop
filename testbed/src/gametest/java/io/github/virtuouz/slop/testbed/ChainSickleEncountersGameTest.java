package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import java.util.ArrayList;
import java.util.Locale;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Change the arena only. ScriptedFighter owns every input, seed, warning and counterattack. */
public final class ChainSickleEncountersGameTest implements FabricGameTest {
    private static final String TAG = "chainsickle_benchmark_boss";
    private static final StaggerTarget BAR =
            new StaggerTarget() {
                @Override
                public double capacity(Mob mob) {
                    return 100;
                }

                @Override
                public void onFull(Mob mob) {}
            };

    private static void run(GameTestHelper h, boolean boss, String item, String policy, int seed) {
        ScriptedFighter.fight(
                h,
                new ScriptedFighter.Table("slop_weapons:" + item, 2.15, 3, 1, 3),
                ScriptedFighter.Mode.valueOf(policy),
                seed);
        var center = h.absoluteVec(new Vec3(3.5, 2, 3.5));
        var box = new AABB(center, center).inflate(2.8);
        var actor = h.getLevel().getEntitiesOfClass(ServerPlayer.class, box).getFirst();
        var target = h.getLevel().getEntitiesOfClass(Husk.class, box).getFirst();
        var enemies = new ArrayList<Husk>();
        enemies.add(target);
        if (boss) {
            target.addTag(TAG);
            Stagger.register(
                    ResourceLocation.parse("slop_combat:chainsickle_test"),
                    m -> m.getTags().contains(TAG) ? BAR : null);
            target.getAttribute(Attributes.SCALE).setBaseValue(1.4);
            h.assertTrue(WeaponSession.fixed(target), "boss movable");
        } else {
            for (int i : new int[] {-1, 1}) {
                var m = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5 + i * 1.45, 2, 3.25));
                m.getAttribute(Attributes.ARMOR).setBaseValue(15);
                m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                enemies.add(m);
            }
        }
        float[] last = new float[enemies.size()];
        int[] hits = new int[enemies.size()];
        float[] lost = new float[1];
        h.runAfterDelay(
                4,
                () -> {
                    for (int i = 0; i < last.length; i++) last[i] = enemies.get(i).getHealth();
                });
        for (int t = 5; t <= 165; t++)
            h.runAfterDelay(
                    t,
                    () -> {
                        for (int i = 0; i < last.length; i++) {
                            float health = enemies.get(i).getHealth();
                            if (last[i] > health) {
                                hits[i]++;
                                lost[0] += last[i] - health;
                            }
                            last[i] = health;
                        }
                    });
        h.runAfterDelay(
                165,
                () -> {
                    int kill = 0;
                    for (int i = 0; i < last.length; i++) if (last[i] <= 0) kill = hits[i];
                    System.out.printf(
                            Locale.ROOT,
                            "SICKLE_ARENA,%s,%s,%s,%d,%.3f,%.3f,%d,%d%n",
                            boss ? "boss" : "group",
                            item,
                            policy,
                            seed,
                            lost[0],
                            100 - actor.getHealth(),
                            java.util.Arrays.stream(hits).sum(),
                            kill);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleskilled0(GameTestHelper h) {
        run(h, true, "chain_sickle", "SKILLED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleskilled1(GameTestHelper h) {
        run(h, true, "chain_sickle", "SKILLED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleskilled2(GameTestHelper h) {
        run(h, true, "chain_sickle", "SKILLED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleskilled3(GameTestHelper h) {
        run(h, true, "chain_sickle", "SKILLED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleskilled4(GameTestHelper h) {
        run(h, true, "chain_sickle", "SKILLED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickletimed0(GameTestHelper h) {
        run(h, true, "chain_sickle", "TIMED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickletimed1(GameTestHelper h) {
        run(h, true, "chain_sickle", "TIMED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickletimed2(GameTestHelper h) {
        run(h, true, "chain_sickle", "TIMED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickletimed3(GameTestHelper h) {
        run(h, true, "chain_sickle", "TIMED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickletimed4(GameTestHelper h) {
        run(h, true, "chain_sickle", "TIMED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sicklemasher0(GameTestHelper h) {
        run(h, true, "chain_sickle", "MASHER", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sicklemasher1(GameTestHelper h) {
        run(h, true, "chain_sickle", "MASHER", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sicklemasher2(GameTestHelper h) {
        run(h, true, "chain_sickle", "MASHER", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sicklemasher3(GameTestHelper h) {
        run(h, true, "chain_sickle", "MASHER", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sicklemasher4(GameTestHelper h) {
        run(h, true, "chain_sickle", "MASHER", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleblocks0(GameTestHelper h) {
        run(h, true, "chain_sickle", "BLOCKS", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleblocks1(GameTestHelper h) {
        run(h, true, "chain_sickle", "BLOCKS", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleblocks2(GameTestHelper h) {
        run(h, true, "chain_sickle", "BLOCKS", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleblocks3(GameTestHelper h) {
        run(h, true, "chain_sickle", "BLOCKS", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_chain_sickle", timeoutTicks = 210)
    public void bosschain_sickleblocks4(GameTestHelper h) {
        run(h, true, "chain_sickle", "BLOCKS", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper h) {
        run(h, true, "sword", "SKILLED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper h) {
        run(h, true, "sword", "SKILLED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper h) {
        run(h, true, "sword", "SKILLED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper h) {
        run(h, true, "sword", "SKILLED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper h) {
        run(h, true, "sword", "SKILLED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper h) {
        run(h, true, "sword", "TIMED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper h) {
        run(h, true, "sword", "TIMED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper h) {
        run(h, true, "sword", "TIMED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper h) {
        run(h, true, "sword", "TIMED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper h) {
        run(h, true, "sword", "TIMED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper h) {
        run(h, true, "sword", "MASHER", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper h) {
        run(h, true, "sword", "MASHER", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper h) {
        run(h, true, "sword", "MASHER", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper h) {
        run(h, true, "sword", "MASHER", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper h) {
        run(h, true, "sword", "MASHER", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper h) {
        run(h, true, "sword", "BLOCKS", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper h) {
        run(h, true, "sword", "BLOCKS", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper h) {
        run(h, true, "sword", "BLOCKS", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper h) {
        run(h, true, "sword", "BLOCKS", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_boss_sword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper h) {
        run(h, true, "sword", "BLOCKS", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleskilled0(GameTestHelper h) {
        run(h, false, "chain_sickle", "SKILLED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleskilled1(GameTestHelper h) {
        run(h, false, "chain_sickle", "SKILLED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleskilled2(GameTestHelper h) {
        run(h, false, "chain_sickle", "SKILLED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleskilled3(GameTestHelper h) {
        run(h, false, "chain_sickle", "SKILLED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleskilled4(GameTestHelper h) {
        run(h, false, "chain_sickle", "SKILLED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickletimed0(GameTestHelper h) {
        run(h, false, "chain_sickle", "TIMED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickletimed1(GameTestHelper h) {
        run(h, false, "chain_sickle", "TIMED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickletimed2(GameTestHelper h) {
        run(h, false, "chain_sickle", "TIMED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickletimed3(GameTestHelper h) {
        run(h, false, "chain_sickle", "TIMED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickletimed4(GameTestHelper h) {
        run(h, false, "chain_sickle", "TIMED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sicklemasher0(GameTestHelper h) {
        run(h, false, "chain_sickle", "MASHER", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sicklemasher1(GameTestHelper h) {
        run(h, false, "chain_sickle", "MASHER", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sicklemasher2(GameTestHelper h) {
        run(h, false, "chain_sickle", "MASHER", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sicklemasher3(GameTestHelper h) {
        run(h, false, "chain_sickle", "MASHER", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sicklemasher4(GameTestHelper h) {
        run(h, false, "chain_sickle", "MASHER", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleblocks0(GameTestHelper h) {
        run(h, false, "chain_sickle", "BLOCKS", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleblocks1(GameTestHelper h) {
        run(h, false, "chain_sickle", "BLOCKS", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleblocks2(GameTestHelper h) {
        run(h, false, "chain_sickle", "BLOCKS", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleblocks3(GameTestHelper h) {
        run(h, false, "chain_sickle", "BLOCKS", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_chain_sickle", timeoutTicks = 210)
    public void groupchain_sickleblocks4(GameTestHelper h) {
        run(h, false, "chain_sickle", "BLOCKS", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper h) {
        run(h, false, "sword", "SKILLED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper h) {
        run(h, false, "sword", "SKILLED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper h) {
        run(h, false, "sword", "SKILLED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper h) {
        run(h, false, "sword", "SKILLED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper h) {
        run(h, false, "sword", "SKILLED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper h) {
        run(h, false, "sword", "TIMED", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper h) {
        run(h, false, "sword", "TIMED", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper h) {
        run(h, false, "sword", "TIMED", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper h) {
        run(h, false, "sword", "TIMED", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper h) {
        run(h, false, "sword", "TIMED", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper h) {
        run(h, false, "sword", "MASHER", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper h) {
        run(h, false, "sword", "MASHER", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper h) {
        run(h, false, "sword", "MASHER", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper h) {
        run(h, false, "sword", "MASHER", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper h) {
        run(h, false, "sword", "MASHER", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper h) {
        run(h, false, "sword", "BLOCKS", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper h) {
        run(h, false, "sword", "BLOCKS", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper h) {
        run(h, false, "sword", "BLOCKS", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper h) {
        run(h, false, "sword", "BLOCKS", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cs_group_sword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper h) {
        run(h, false, "sword", "BLOCKS", 4);
    }
}
