package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class ChainAxeGameTest implements FabricGameTest {
    private static ServerPlayer actor(GameTestHelper test) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:chain_axe"));
        var p = SwingEffectGameTest.player(test, new ItemStack(item));
        test.assertTrue(
                WeaponRule.held(p).kind().equals("slop_combat:chain_axe"), "Missing rule or item");
        return p;
    }

    private static boolean tap(ServerPlayer p, int serial) {
        boolean accepted =
                PlayerMoves.input(p, new InputMessage(serial, InputMessage.Kind.PRESS, 0));
        PlayerMoves.input(p, new InputMessage(serial + 1, InputMessage.Kind.RELEASE, 0));
        return accepted;
    }

    private static Husk dummy(GameTestHelper test) {
        var target = EntityType.HUSK.create(test.getLevel());
        target.moveTo(test.absoluteVec(new Vec3(3.5, 2, 5.5)));
        target.setNoAi(true);
        AffixedMobs.assign(target, Tier.NONE, java.util.List.of(), false);
        test.getLevel().addFreshEntity(target);
        return target;
    }

    // A failed cast must not leave an equipped player in later spawn tests.
    private static void checkAfter(
            GameTestHelper test, ServerPlayer player, int ticks, Runnable check) {
        test.runAfterDelay(
                ticks,
                () -> {
                    try {
                        check.run();
                    } catch (RuntimeException | AssertionError failure) {
                        player.server.getPlayerList().remove(player);
                        throw failure;
                    }
                });
    }

    private static void play(GameTestHelper test, String scenario, int delay) {
        var p = actor(test);
        var target = dummy(test);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        boolean giant = !scenario.equals("ordinary");
        if (giant) target.getAttribute(Attributes.SCALE).setBaseValue(2);
        var origin = p.position();
        checkAfter(test, p, 4, () -> tap(p, 1));
        checkAfter(test, p, 20 + delay, () -> tap(p, 3));
        float[] beforeCast = new float[1];
        boolean kicking = java.util.Set.of("rebite", "push", "miss").contains(scenario);
        checkAfter(
                test,
                p,
                kicking ? 39 : 34,
                () -> {
                    test.assertTrue(target.getHealth() < 100, "No aimed hit");
                    test.assertTrue(
                            p.getZ() > origin.z + 1, "No pull " + p.position() + " from " + origin);
                    test.assertTrue(!Cables.view(p).isEmpty(), "No visible tether");
                    test.assertTrue(!WeaponSession.nailed(target), "Pinned target");
                    switch (scenario) {
                        case "death" -> target.kill();
                        case "teleport" -> target.setPos(target.position().add(4, 0, 0));
                        case "interrupt" -> {
                            p.invulnerableTime = 0;
                            test.assertTrue(
                                    p.hurt(p.damageSources().fellOutOfWorld(), 3),
                                    "Damage rejected");
                        }
                        case "unequip" -> p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                        case "move" -> target.setPos(target.position().add(.75, 0, 0));
                        case "rebite", "push", "miss" -> {
                            var run = Engine.of(p).orElseThrow();
                            test.assertTrue(
                                    run.node().equals("climb")
                                            && p.server.getTickCount() >= Rules.open(run),
                                    "Outside climb input "
                                            + run.node()
                                            + " by "
                                            + (p.server.getTickCount() - Rules.open(run)));
                            p.setShiftKeyDown(true);
                            test.assertTrue(
                                    PlayerMoves.input(
                                            p, new InputMessage(5, InputMessage.Kind.PRESS, 0)),
                                    "Kick input rejected");
                            test.assertTrue(
                                    Cables.view(p).isEmpty(), "Kick did not detach immediately");
                        }
                        default -> {}
                    }
                });
        if (kicking)
            checkAfter(
                    test,
                    p,
                    40,
                    () -> PlayerMoves.input(p, new InputMessage(6, InputMessage.Kind.RELEASE, 0)));
        checkAfter(
                test,
                p,
                kicking ? 45 : 39,
                () -> {
                    switch (scenario) {
                        case "teleport",
                                "death",
                                "interrupt",
                                "unequip",
                                "rebite",
                                "push",
                                "miss" ->
                                test.assertTrue(
                                        Cables.view(p).isEmpty(), "Leaked attachment " + scenario);
                        case "move" ->
                                test.assertTrue(
                                        Cables.view(p).getFirst().point().x > origin.x + .65,
                                        "Stale box");
                        default -> {}
                    }
                    if (scenario.equals("miss") || scenario.equals("rebite")) {
                        p.setShiftKeyDown(false);
                        // Embedded players have no client sending movement packets. Supply
                        // a point on the kick arc, outside the old box, for both rays.
                        var air = p.position().add(scenario.equals("miss") ? -.3 : 0, 1.15, -1.2);
                        p.setPos(air);
                        p.setOnGround(false);
                        p.connection.resetPosition();
                        beforeCast[0] = target.getHealth();
                        // Send the full miss ray down the empty diagonal inside the fixture.
                        p.setYRot(scenario.equals("miss") ? -46 : 0);
                        p.setXRot(scenario.equals("miss") ? 30 : 23);
                        if (scenario.equals("miss")) {
                            Vec3 eye = p.getEyePosition();
                            var path = Head.trace(p, eye, eye.add(p.getLookAngle().scale(5.75)), 0);
                            test.assertTrue(
                                    !path.hit(), "Miss fixture obstructed " + eye + " to " + path);
                        }
                        test.assertTrue(tap(p, 7), "Air cast rejected");
                    }
                });
        if (scenario.equals("miss"))
            checkAfter(
                    test,
                    p,
                    52,
                    () -> {
                        var run = Engine.of(p).orElseThrow();
                        test.assertTrue(
                                run.node().equals("cast"), "No airborne throw " + run.node());
                    });
        if (kicking)
            checkAfter(
                    test,
                    p,
                    55,
                    () -> {
                        String node = Engine.of(p).map(r -> r.node()).orElse("idle");
                        if (scenario.equals("rebite")) {
                            test.assertTrue(
                                    target.getHealth() < beforeCast[0],
                                    "No second damage at "
                                            + node
                                            + " eye "
                                            + p.getEyePosition()
                                            + " ray "
                                            + p.getLookAngle()
                                            + " box "
                                            + target.getBoundingBox());
                            test.assertTrue(
                                    !Cables.view(p).isEmpty(), "Lost second contact in " + node);
                        } else if (scenario.equals("miss")) {
                            test.assertTrue(
                                    target.getHealth() == beforeCast[0], "Miss dealt damage");
                            test.assertTrue(
                                    node.equals("fall")
                                            || node.equals("cast")
                                            || node.equals("returning"),
                                    "Unexpected latch "
                                            + node
                                            + " from "
                                            + p.getEyePosition()
                                            + " to "
                                            + Tether.of(p));
                        }
                    });
        checkAfter(
                test,
                p,
                scenario.equals("timeout") ? 87 : 65,
                () -> {
                    if (scenario.equals("rebite"))
                        test.assertTrue(
                                !Cables.view(p).isEmpty(),
                                "Second pull lost at "
                                        + Engine.of(p).map(r -> r.node()).orElse("idle"));
                    else if (!scenario.equals("move"))
                        test.assertTrue(Cables.view(p).isEmpty(), "Automatic latch " + scenario);
                    p.server.getPlayerList().remove(p);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ordinary(GameTestHelper t) {
        play(t, "ordinary", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deadline(GameTestHelper t) {
        play(t, "timeout", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void moving(GameTestHelper t) {
        play(t, "move", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void delay80(GameTestHelper t) {
        play(t, "move", 2);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void delay150(GameTestHelper t) {
        play(t, "move", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupt(GameTestHelper t) {
        play(t, "interrupt", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unequip(GameTestHelper t) {
        play(t, "unequip", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void death(GameTestHelper t) {
        play(t, "death", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void teleport(GameTestHelper t) {
        play(t, "teleport", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void push(GameTestHelper t) {
        play(t, "push", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void miss(GameTestHelper t) {
        play(t, "miss", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rebite(GameTestHelper t) {
        play(t, "rebite", 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void orbit(GameTestHelper t) {
        var p = actor(t);
        var mob = dummy(t);
        mob.getAttribute(Attributes.SCALE).setBaseValue(2);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        t.runAfterDelay(4, () -> tap(p, 1));
        t.runAfterDelay(
                20,
                () -> {
                    t.assertTrue(
                            PlayerMoves.input(p, new InputMessage(3, InputMessage.Kind.PRESS, 1)),
                            "No side commit");
                    PlayerMoves.input(p, new InputMessage(4, InputMessage.Kind.RELEASE, 1));
                });
        Tether[] first = new Tether[1];
        t.runAfterDelay(
                26,
                () -> {
                    first[0] = Tether.of(p);
                    t.assertTrue(first[0] != null, "No orbit");
                    mob.setPos(mob.position().add(.45, 0, 0));
                });
        t.runAfterDelay(
                29,
                () -> {
                    var line = Tether.of(p);
                    t.assertTrue(
                            line != null && line.pin().x > first[0].pin().x + .4,
                            "Lost moving pin");
                    t.assertTrue(
                            line.start() == first[0].start() && line.line().equals(first[0].line()),
                            "Reset payout");
                    p.setDeltaMovement(.31, 0, 0);
                    Tether.clear(p);
                });
        t.runAfterDelay(
                31,
                () -> {
                    t.assertTrue(
                            Tether.of(p) == null && Cables.view(p).isEmpty(),
                            "Reattached without aim");
                    t.assertTrue(p.getDeltaMovement().x > .1, "Lost speed on release");
                    p.server.getPlayerList().remove(p);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wall(GameTestHelper t) {
        var p = actor(t);
        var mob = dummy(t);
        var pos = net.minecraft.core.BlockPos.containing(p.getEyePosition().add(0, 0, 2));
        p.level()
                .setBlockAndUpdate(
                        pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var origin = p.position();
        t.runAfterDelay(4, () -> tap(p, 1));
        t.runAfterDelay(20, () -> tap(p, 3));
        t.runAfterDelay(
                25,
                () -> {
                    var tether = Tether.of(p);
                    t.assertTrue(
                            tether != null
                                    && Math.abs(
                                                    tether.line().cap()
                                                            - tether.line().initial()
                                                            - .8625)
                                            < 1e-6,
                            "Wrong wall budget");
                    t.assertTrue(!Cables.view(p).isEmpty(), "No wall line");
                    Tether.clear(p);
                });
        t.runAfterDelay(
                34,
                () -> {
                    t.assertTrue(
                            mob.getHealth() == mob.getMaxHealth()
                                    && p.getZ() < origin.z + 1
                                    && Cables.view(p).isEmpty(),
                            "Pulled through wall");
                    p.server.getPlayerList().remove(p);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayers(GameTestHelper test) {
        var a = actor(test);
        var b = actor(test);
        b.setPos(a.position().add(0, 0, 2));
        var head = new Head(a, a.getEyePosition());
        var other = new Head(b, b.getEyePosition());
        test.assertTrue(
                head.advance(b.getEyePosition(), 0, true).body() == b && !head.attached(),
                "Held player");
        head.show(0, 2);
        other.show(0, 1);
        WeaponSession.of(a).close();
        test.assertTrue(Cables.view(a).isEmpty() && Cables.view(b).size() == 1, "Shared state");
        a.server.getPlayerList().remove(a);
        b.server.getPlayerList().remove(b);
        test.succeed();
    }
}
