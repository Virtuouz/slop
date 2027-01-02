package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.weapon.LivePass;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.chainblade.ChainBlade;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ChainBladeGameTest implements FabricGameTest {
    private static ItemStack blade() {
        return new ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:chain_blade")));
    }

    // Assign before spawning so random affixes cannot alter armour or bar capacity.
    private static Zombie target(GameTestHelper t, Zombie mob, Vec3 relative) {
        mob.setPos(t.absoluteVec(relative));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
        AffixedMobs.assign(mob, Tier.NONE, java.util.List.of(), false);
        t.getLevel().addFreshEntity(mob);
        return mob;
    }

    static void play(GameTestHelper t, String scenario) {
        var a = SwingEffectGameTest.player(t, blade(), new Vec3(3.5, 2, .75));
        var near = target(t, new Zombie(t.getLevel()), new Vec3(3.5, 2, 3.2));
        var far = target(t, new Zombie(t.getLevel()), new Vec3(3.5, 2, 6));
        for (var mob : java.util.List.of(near, far)) {
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            mob.setHealth(40);
        }
        var b =
                scenario.equals("pair")
                        ? SwingEffectGameTest.player(t, blade(), new Vec3(3.5, 2, .75))
                        : null;
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(
                            WeaponRule.held(a).kind().equals("slop_combat:chain_blade"),
                            "rule binding");
                    t.assertTrue(Cuts.tap(a), "main refused");
                    if (b != null) t.assertTrue(Cuts.tap(b), "second owner refused");
                });
        t.runAfterDelay(
                6,
                () -> {
                    t.assertTrue(Engine.of(a).isPresent(), "no run");
                    switch (scenario) {
                        case "stop" -> Engine.stop(a);
                        case "death" -> a.kill();
                        case "stow" ->
                                a.getInventory()
                                        .setItem(a.getInventory().selected, ItemStack.EMPTY);
                    }
                });
        t.runAfterDelay(
                23,
                () -> {
                    float n = 40 - near.getHealth(), f = 40 - far.getHealth();
                    int owners = b != null ? 2 : scenario.equals("split") ? 1 : 0;
                    var list = t.getLevel().getServer().getPlayerList();
                    list.remove(a);
                    if (b != null) list.remove(b);
                    t.assertTrue(
                            Math.abs(n - 3.0 * owners) < .01 && Math.abs(f - 6.0 * owners) < .01,
                            scenario + " near " + n + " far " + f);
                    t.succeed();
                });
    }

    static void all(GameTestHelper t) {
        var player = SwingEffectGameTest.player(t, blade());
        t.runAfterDelay(
                3,
                () -> {
                    var rule = (ChainBlade) WeaponRule.held(player);
                    int count = 0;
                    for (String graph : java.util.List.of("main", "special")) {
                        var plan =
                                MoveData.plan(
                                                t.getLevel().registryAccess(),
                                                ResourceLocation.parse(
                                                        "slop_combat:chain_blade/" + graph))
                                        .orElseThrow();
                        for (var node : plan.graph().nodes().values())
                            for (var blow : node.blows()) {
                                count++;
                                for (var part :
                                        java.util.List.of(ChainBlade.EDGE, ChainBlade.LINKS)) {
                                    var target =
                                            target(
                                                    t,
                                                    new Zombie(t.getLevel()),
                                                    new Vec3(3.5, 2, 4));
                                    target.getAttribute(Attributes.ARMOR).setBaseValue(0);
                                    var pos = target.getBoundingBox().getCenter();
                                    var hit = new LivePass.Hit(target, part, pos, 0);
                                    double hp = target.getHealth();
                                    boolean chain = part == ChainBlade.LINKS;
                                    t.assertTrue(
                                            rule.apply(player, blow, hit), "failed " + blow.id());
                                    t.assertTrue(
                                            Math.abs(
                                                            hp
                                                                    - target.getHealth()
                                                                    - blow.damage()
                                                                            * (chain ? 3.0 : 6.0))
                                                    < .001,
                                            "damage "
                                                    + blow.id()
                                                    + " "
                                                    + (hp - target.getHealth()));
                                    t.assertTrue(
                                            Math.abs(
                                                            StaggerBars.points(target)
                                                                    - blow.stagger()
                                                                            * (chain ? 1 : .5))
                                                    < .001,
                                            "points "
                                                    + blow.id()
                                                    + " "
                                                    + StaggerBars.points(target));
                                    target.discard();
                                }
                            }
                    }
                    t.assertTrue(count == 23, "missing cuts " + count);
                    player.server.getPlayerList().remove(player);
                    t.succeed();
                });
    }

    static void pressure(GameTestHelper t, int size) {
        var player = SwingEffectGameTest.player(t, blade());
        var rule = (ChainBlade) WeaponRule.held(player);
        var plan =
                MoveData.plan(
                                t.getLevel().registryAccess(),
                                ResourceLocation.parse("slop_combat:chain_blade/main"))
                        .orElseThrow();
        var row = new java.util.ArrayList<net.minecraft.world.entity.monster.Zombie>();
        int[] down = new int[size];
        for (int i = 0; i < size; i++) {
            var z = target(t, new Zombie(t.getLevel()), new Vec3(i + 1.5, 2, 3));
            // Keep gravity and ground contact active. A full bar waits for landing.
            z.setNoAi(false);
            z.removeAllGoals(goal -> true);
            z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            row.add(z);
        }
        for (int j = 0; j < 376; j++) {
            int tick = j;
            t.runAfterDelay(
                    j + 4,
                    () -> {
                        int cut = java.util.List.of(10, 25, 40, 68, 83).indexOf(tick % 94);
                        for (int i = 0; i < size; i++) {
                            var z = row.get(i);
                            if (Knockdown.active(z)) down[i]++;
                            else if (cut >= 0) {
                                z.setHealth(z.getMaxHealth());
                                var blow =
                                        plan.node(cut == 0 ? "main" : "follow_" + cut)
                                                .blows()
                                                .getFirst();
                                t.assertTrue(
                                        rule.apply(
                                                player,
                                                blow,
                                                new LivePass.Hit(
                                                        z, ChainBlade.LINKS, z.position(), 0)),
                                        "lost pressure target at "
                                                + tick
                                                + " "
                                                + z.getRemovalReason());
                            }
                        }
                    });
        }
        t.runAfterDelay(
                381,
                () -> {
                    player.server.getPlayerList().remove(player);
                    System.out.println(
                            "Chain blade pressure over 376 ticks "
                                    + java.util.Arrays.toString(down));
                    for (int n : down)
                        t.assertTrue(
                                n > 0 && n * 3 <= 376,
                                "down ticks " + java.util.Arrays.toString(down));
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_split")
    public void chainSplit(GameTestHelper helper) {
        ChainBladeGameTest.play(helper, "split");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_stop")
    public void chainStop(GameTestHelper helper) {
        ChainBladeGameTest.play(helper, "stop");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_death")
    public void chainDeath(GameTestHelper helper) {
        ChainBladeGameTest.play(helper, "death");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_stow")
    public void chainStow(GameTestHelper helper) {
        ChainBladeGameTest.play(helper, "stow");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_pair")
    public void chainPair(GameTestHelper helper) {
        ChainBladeGameTest.play(helper, "pair");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_all")
    public void chainAll(GameTestHelper helper) {
        ChainBladeGameTest.all(helper);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_pressure", timeoutTicks = 420)
    public void chainThree(GameTestHelper helper) {
        ChainBladeGameTest.pressure(helper, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "chain_pressure", timeoutTicks = 420)
    public void chainFive(GameTestHelper helper) {
        ChainBladeGameTest.pressure(helper, 5);
    }
}
