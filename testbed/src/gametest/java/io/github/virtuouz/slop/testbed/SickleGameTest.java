package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Grants;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SickleGameTest implements FabricGameTest {
    private static final ResourceLocation ID = ResourceLocation.parse("slop_combat:sickle");

    private static ServerPlayer equip(GameTestHelper t) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:sickle"));
        var p = SwingEffectGameTest.player(t, new ItemStack(item));
        t.assertTrue(AbilityData.slot(p, 1).filter(ID::equals).isPresent(), "Slot one");
        t.assertTrue(AbilityData.slot(p, 2).isEmpty(), "Only one ability");
        return p;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sickle_live", timeoutTicks = 200)
    public void fightUnderContinuousAttack(GameTestHelper t) {
        var p = equip(t);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        p.setHealth(500);
        earn(t, p);
        var boss = t.spawn(EntityType.WARDEN, new Vec3(3.5, 2, 6.5));
        boss.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200);
        boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.022);
        boss.increaseAngerAt(p, 150, true);
        boss.setAttackTarget(p);
        t.assertTrue(dash(p), "Launch at the boss");
        int[] hits = {0};
        float initial = boss.getHealth();
        float[] health = {p.getHealth()};
        for (int tick = 1; tick <= 160; tick++) {
            int now = tick;
            t.runAfterDelay(
                    tick,
                    () -> {
                        t.assertTrue(
                                p.isAlive() && boss.isAlive() && !boss.isNoAi(), "Live opponents");
                        t.assertTrue(!Grants.active(p, ID), "No grant from a surviving boss");
                        if (now > 20)
                            t.assertTrue(
                                    Engine.of(p)
                                            .map(run -> !run.node().equals("dash"))
                                            .orElse(true),
                                    "Dash ended");
                        if (boss.getTarget() == null) boss.setAttackTarget(p);
                        if (p.getHealth() < health[0]) hits[0]++;
                        health[0] = p.getHealth();
                        if (now % 14 == 13 && now < 110) Cuts.tap(p);
                        if (now == 160) {
                            boolean idle = Engine.of(p).isEmpty();
                            float dealt = initial - boss.getHealth();
                            System.out.println(
                                    "SICKLE_LIVE hits="
                                            + hits[0]
                                            + " dealt="
                                            + dealt
                                            + " idle="
                                            + idle);
                            boss.discard();
                            p.server.getPlayerList().remove(p);
                            t.assertTrue(hits[0] >= 2, "Boss hits " + hits[0]);
                            t.assertTrue(dealt > 0, "Sickle damage " + dealt);
                            t.assertTrue(idle, "Recovery ended");
                            t.succeed();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ironSickleInCombatTab(GameTestHelper t) {
        var level = t.getLevel();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var tab =
                BuiltInRegistries.CREATIVE_MODE_TAB.get(
                        net.minecraft.world.item.CreativeModeTabs.COMBAT);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:sickle"));
        t.assertTrue(
                tab.getDisplayItems().stream().filter(stack -> stack.is(item)).count() == 1,
                "One sickle in Combat");
        t.succeed();
    }

    private static void earn(GameTestHelper t, ServerPlayer p) {
        var mob = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2, 2, 2));
        mob.hurt(p.damageSources().playerAttack(p), 100);
        t.assertTrue(Grants.active(p, ID), "Killing blow grants dash");
    }

    private static boolean dash(ServerPlayer p) {
        return PlayerMoves.input(p, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1));
    }

    private static void finish(GameTestHelper t, ServerPlayer... players) {
        for (var p : players) p.server.getPlayerList().remove(p);
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fullHookOnFocusOnly(GameTestHelper t) {
        var p = equip(t);
        var center = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        var flank = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.3, 2, 3.5));
        t.assertTrue(Cuts.tap(p), "Start a hook");
        t.runAfterDelay(
                3,
                () -> {
                    var run = Engine.of(p).orElseThrow();
                    var rule = WeaponRule.held(p);
                    t.assertTrue(rule.force(p, run, center) == 1, "Full damage on aim");
                    t.assertTrue(rule.force(p, run, flank) < .2, "Reduced damage beside aim");
                    center.discard();
                    t.assertTrue(rule.force(p, run, flank) == 1, "No penalty on a lone enemy");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void survivingHitDoesNotArmDash(GameTestHelper t) {
        var p = equip(t);
        var mob = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3));
        mob.hurt(p.damageSources().playerAttack(p), 1);
        t.assertTrue(
                mob.isAlive() && !Grants.active(p, ID) && !dash(p), "A wound cannot arm the dash");
        finish(t, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void emptyAndObstructed(GameTestHelper t) {
        var p = equip(t);
        Vec3 start = p.position();
        t.assertTrue(!dash(p) && p.position().equals(start), "Off by default");
        earn(t, p);
        t.assertTrue(!dash(p) && Grants.active(p, ID), "Empty ray preserves charge");
        var mob = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        float health = mob.getHealth();
        t.setBlock(new BlockPos(3, 3, 4), Blocks.STONE);
        t.assertTrue(!dash(p) && Grants.active(p, ID), "Cannot aim through stone");
        t.setBlock(new BlockPos(3, 3, 4), Blocks.AIR);
        t.assertTrue(dash(p), "Valid aim");
        t.runAfterDelay(
                11,
                () -> {
                    t.assertTrue(
                            p.position().distanceTo(start) > 3 && mob.getZ() - p.getZ() > 1.1,
                            "Travel stops at body");
                    t.assertTrue(!Grants.active(p, ID) && !dash(p), "One use only");
                    t.assertTrue(
                            mob.getHealth() < health,
                            "Arrival cut from " + health + " to " + mob.getHealth());
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void renewAndExpire(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        t.runAfterDelay(20, () -> earn(t, p));
        t.runAfterDelay(110, () -> t.assertTrue(Grants.active(p, ID), "Renewal"));
        t.runAfterDelay(
                122,
                () -> {
                    t.assertTrue(!Grants.active(p, ID), "No banking");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownership(GameTestHelper t) {
        var p = equip(t);
        var b = equip(t);
        earn(t, p);
        t.assertTrue(!Grants.active(b, ID), "Only killer");
        p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        t.assertTrue(!Grants.active(p, ID), "Grip lost");
        earn(t, b);
        b.kill();
        t.assertTrue(!Grants.active(b, ID), "Death clears");
        finish(t, p, b);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruption(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        t.assertTrue(dash(p), "Launch");
        Engine.stop(p);
        var start = p.position();
        t.runAfterDelay(
                11,
                () -> {
                    t.assertTrue(
                            !Grants.active(p, ID) && p.position().distanceTo(start) < .2,
                            "Interrupt without refund");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rangeAndGround(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        var rule = WeaponRule.held(p);
        t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 9.5));
        t.assertTrue(!rule.canBegin(p, ID), "Beyond seven");
        t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        p.setOnGround(false);
        t.assertTrue(!rule.canBegin(p, ID), "No air dash");
        p.setOnGround(true);
        t.assertTrue(rule.canBegin(p, ID), "Grounded");
        Cuts.press(p);
        t.assertTrue(Grants.active(p, ID), "Attack never spends");
        finish(t, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arrival(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        t.assertTrue(dash(p), "Launch");
        t.runAfterDelay(
                13,
                () -> {
                    t.assertTrue(Engine.of(p).map(r -> r.hurt()).orElse(false), "Paid arrival");
                    t.assertTrue(Cuts.tap(p), "Timed tap");
                });
        t.runAfterDelay(
                18,
                () -> {
                    t.assertTrue(
                            Engine.of(p).map(r -> r.node().equals("follow_1")).orElse(false),
                            "Continue into tear");
                    t.assertTrue(
                            Engine.of(p).orElseThrow().part().blows().getFirst().damage() > 2.3,
                            "Momentum pays on the first tear");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lostTarget(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        var mob = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        Vec3 start = p.position();
        t.assertTrue(dash(p), "Launch");
        mob.discard();
        t.runAfterDelay(
                11,
                () -> {
                    t.assertTrue(
                            !Grants.active(p, ID) && p.position().distanceTo(start) < .2,
                            "No blind travel or refund");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gap(GameTestHelper t) {
        var p = equip(t);
        earn(t, p);
        for (int z = 3; z <= 4; z++) t.setBlock(new BlockPos(3, 1, z), Blocks.AIR);
        var mob = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        float health = mob.getHealth();
        t.assertTrue(dash(p), "Enough ground to start");
        t.runAfterDelay(
                11,
                () -> {
                    t.assertTrue(
                            mob.getZ() - p.getZ() > 3 && mob.getHealth() == health,
                            "Gap remaining "
                                    + (mob.getZ() - p.getZ())
                                    + " HP "
                                    + health
                                    + " to "
                                    + mob.getHealth());
                    finish(t, p);
                });
    }
}
