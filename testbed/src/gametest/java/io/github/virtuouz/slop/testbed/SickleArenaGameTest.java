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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// The shared policy still controls every press, movement and incoming warning.
// Change only the opponents. Observe their actual health on each server tick.
public final class SickleArenaGameTest implements FabricGameTest {
    private static final String BOSS = "sickle_test_boss";

    static {
        Stagger.register(
                ResourceLocation.parse("slop_testbed:sickle_boss"),
                mob ->
                        mob.getTags().contains(BOSS)
                                ? new StaggerTarget() {
                                    public double capacity(Mob target) {
                                        return 100;
                                    }

                                    public void onFull(Mob target) {}
                                }
                                : null);
    }

    private static void arena(
            GameTestHelper t,
            ScriptedFighter.Table row,
            ScriptedFighter.Mode mode,
            int seed,
            boolean boss,
            boolean mortal) {
        ScriptedFighter.fight(t, row, mode, seed);
        var center = t.absoluteVec(new Vec3(3.5, 2, 3.5));
        var target =
                t.getLevel()
                        .getEntitiesOfClass(Husk.class, new AABB(center, center).inflate(.25))
                        .getFirst();
        var player =
                t.getLevel()
                        .getEntitiesOfClass(
                                ServerPlayer.class, new AABB(center, center).inflate(2.3))
                        .getFirst();
        var mobs = new ArrayList<Husk>();
        mobs.add(target);
        if (boss) {
            target.addTag(BOSS);
        } else {
            for (double x : new double[] {2.72, 4.28}) {
                var flank = EntityType.HUSK.create(t.getLevel());
                flank.moveTo(t.absoluteVec(new Vec3(x, 2, 3.35)));
                flank.setNoAi(true);
                AffixedMobs.assign(flank, Tier.NONE, java.util.List.of(), false);
                t.getLevel().addFreshEntity(flank);
                flank.getAttribute(Attributes.ARMOR).setBaseValue(15);
                flank.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                mobs.add(flank);
            }
        }
        float initial = target.getHealth();
        if (mortal) target.setHealth(20);
        float fixtureDamage = initial - target.getHealth();
        float[] hp = new float[mobs.size()];
        int[] hits = new int[mobs.size()];
        double[] damage = {0};
        for (int i = 0; i < hp.length; i++) hp[i] = mobs.get(i).getHealth();
        for (int n = 5; n <= 165; n++) {
            int tick = n;
            t.runAfterDelay(
                    tick,
                    () -> {
                        for (int i = 0; i < hp.length; i++) {
                            float now = mobs.get(i).getHealth();
                            if (now < hp[i]) {
                                hits[i]++;
                                damage[0] += hp[i] - now;
                            }
                            hp[i] = now;
                        }
                        if (tick == 165) {
                            // Audit the actual health samples before tearing down the fixture.
                            t.assertTrue(
                                    mode != ScriptedFighter.Mode.BLOCKS || damage[0] == 0,
                                    "Blocking alone inflicted damage in the sickle arena");
                            int killed = 0, total = 0;
                            for (int i = 0; i < hp.length; i++)
                                if (hp[i] <= 0) {
                                    killed++;
                                    total += hits[i];
                                }
                            System.out.printf(
                                    Locale.ROOT,
                                    "SICKLE_ARENA,%s,%s,%s,%d,%.3f,%.3f,%d,%d%n",
                                    boss ? "boss" : mortal ? "mortal" : "group",
                                    row.item(),
                                    mode,
                                    seed,
                                    damage[0],
                                    100 - player.getHealth(),
                                    killed,
                                    total);
                            // The common observer at 166 subtracts from the original 500.
                            // Undo only the pre-fight wound on survivors, preserving every
                            // point dealt during the trial. Dead bodies must stay dead.
                            if (fixtureDamage > 0 && target.isAlive()) {
                                float loss = 20 - hp[0];
                                target.setHealth(hp[0] + fixtureDamage);
                                t.assertTrue(
                                        Math.abs(initial - target.getHealth() - loss) < .001,
                                        "Mortal fixture teardown changed the measured loss");
                            }
                        }
                    });
        }
    }

    // Generated cases
    private static final ScriptedFighter.Table SICKLE =
            new ScriptedFighter.Table("slop_weapons:sickle", 1.55, 3, 1, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupskilled0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegrouptimed0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupmasher0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupblocks0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupskilled1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegrouptimed1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupmasher1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupblocks1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupskilled2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegrouptimed2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupmasher2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupblocks2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupskilled3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegrouptimed3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupmasher3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupblocks3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupskilled4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegrouptimed4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupmasher4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklegroup", timeoutTicks = 210)
    public void sicklegroupblocks4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossskilled0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebosstimed0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossmasher0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossblocks0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossskilled1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebosstimed1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossmasher1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossblocks1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossskilled2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebosstimed2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossmasher2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossblocks2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossskilled3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebosstimed3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossmasher3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossblocks3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossskilled4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebosstimed4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossmasher4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleboss", timeoutTicks = 210)
    public void sicklebossblocks4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalskilled0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortaltimed0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalmasher0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalblocks0(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalskilled1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortaltimed1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalmasher1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalblocks1(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalskilled2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortaltimed2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalmasher2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalblocks2(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalskilled3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortaltimed3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalmasher3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalblocks3(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalskilled4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.SKILLED, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortaltimed4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.TIMED, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalmasher4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.MASHER, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSicklemortal", timeoutTicks = 210)
    public void sicklemortalblocks4(GameTestHelper t) {
        arena(t, SICKLE, ScriptedFighter.Mode.BLOCKS, 4, false, true);
    }

    private static final ScriptedFighter.Table SICKLESWORD =
            new ScriptedFighter.Table("minecraft:iron_sword", 2.1, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupskilled0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgrouptimed0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupmasher0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupblocks0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 0, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupskilled1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgrouptimed1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupmasher1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupblocks1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 1, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupskilled2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgrouptimed2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupmasher2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupblocks2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 2, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupskilled3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgrouptimed3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupmasher3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupblocks3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 3, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupskilled4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgrouptimed4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupmasher4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordgroup", timeoutTicks = 210)
    public void sickleswordgroupblocks4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 4, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossskilled0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbosstimed0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossmasher0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossblocks0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 0, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossskilled1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbosstimed1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossmasher1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossblocks1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 1, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossskilled2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbosstimed2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossmasher2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossblocks2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 2, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossskilled3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbosstimed3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossmasher3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossblocks3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 3, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossskilled4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbosstimed4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossmasher4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordboss", timeoutTicks = 210)
    public void sickleswordbossblocks4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 4, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalskilled0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortaltimed0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalmasher0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalblocks0(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 0, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalskilled1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortaltimed1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalmasher1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalblocks1(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 1, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalskilled2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortaltimed2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalmasher2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalblocks2(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 2, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalskilled3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortaltimed3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalmasher3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalblocks3(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 3, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalskilled4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.SKILLED, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortaltimed4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.TIMED, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalmasher4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.MASHER, 4, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "SickleSickleSwordmortal", timeoutTicks = 210)
    public void sickleswordmortalblocks4(GameTestHelper t) {
        arena(t, SICKLESWORD, ScriptedFighter.Mode.BLOCKS, 4, false, true);
    }
}
