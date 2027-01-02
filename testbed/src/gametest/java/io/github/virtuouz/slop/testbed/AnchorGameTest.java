package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ability.*;
import io.github.virtuouz.slop.combat.impl.move.engine.*;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class AnchorGameTest implements FabricGameTest {
    private static final ResourceLocation ID = ResourceLocation.parse("slop_combat:anchor_chain");

    private static ServerPlayer owner(GameTestHelper t) {
        return SwingEffectGameTest.player(
                t,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:anchor_chain"))));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 430)
    public void sequentialChargesPerPlayer(GameTestHelper t) {
        var a = owner(t);
        var b = owner(t);
        var skill = AbilityData.ability(a.registryAccess(), ID).orElseThrow();
        t.assertTrue(AbilityData.slot(a, 1).orElseThrow().equals(ID), "slot");
        Cooldowns.spend(a, ID, skill);
        t.assertTrue(Cooldowns.available(b, ID, skill) == 2, "other player");
        t.runAfterDelay(
                15,
                () -> {
                    Cooldowns.spend(a, ID, skill);
                    a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    t.assertTrue(Cooldowns.available(a, ID, skill) == 0, "unequip reset");
                });
        t.runAfterDelay(
                205, () -> t.assertTrue(Cooldowns.available(a, ID, skill) == 1, "first recharge"));
        t.runAfterDelay(
                395,
                () ->
                        t.assertTrue(
                                Cooldowns.available(a, ID, skill) == 1,
                                "second charge must wait its turn"));
        t.runAfterDelay(
                405,
                () -> {
                    t.assertTrue(Cooldowns.available(a, ID, skill) == 2, "second recharge");
                    for (var p : java.util.List.of(a, b)) p.getServer().getPlayerList().remove(p);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comet(GameTestHelper t) {
        var a = owner(t);
        t.runAfterDelay(
                4,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "flight"));
        t.runAfterDelay(
                10,
                () -> {
                    t.assertTrue(Engine.of(a).isPresent(), "turn");
                    a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                });
        t.runAfterDelay(
                16,
                () -> {
                    t.assertTrue(Engine.of(a).isEmpty(), "stowed");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sweep(GameTestHelper t) {
        var a = owner(t);
        var victim =
                t.spawnWithNoFreeWill(
                        net.minecraft.world.entity.EntityType.HUSK,
                        new net.minecraft.world.phys.Vec3(3.5, 2, 4.5));
        var trace = new StringBuilder();
        t.runAfterDelay(
                5,
                () -> {
                    t.assertTrue(
                            PlayerMoves.input(a, new InputMessage(1, InputMessage.Kind.PRESS, 0)),
                            "press");
                    t.assertTrue(
                            PlayerMoves.input(a, new InputMessage(2, InputMessage.Kind.RELEASE, 0)),
                            "tap");
                });
        for (int k = 17; k < 28; k++)
            t.runAfterDelay(
                    k,
                    () ->
                            Engine.of(a)
                                    .ifPresent(r -> {
                                        var stand = Engine.standing(a).orElseThrow();
                                        var time = a.server.getTickCount();
                                        trace.append(" ")
                                                .append(r.node())
                                                .append(r.tick(time))
                                                .append(r.held())
                                                .append(
                                                        r.world(
                                                                        "tip",
                                                                        net.minecraft.world.phys
                                                                                .Vec3.ZERO,
                                                                        stand,
                                                                        time)
                                                                .subtract(victim.position()));
                                    }));
        t.runAfterDelay(
                31,
                () -> {
                    a.getServer().getPlayerList().remove(a);
                    t.assertTrue(victim.getHealth() < victim.getMaxHealth(), "miss " + trace);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void death(GameTestHelper t) {
        var a = owner(t);
        t.runAfterDelay(
                4,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "press"));
        t.runAfterDelay(9, a::kill);
        t.runAfterDelay(
                14,
                () -> {
                    t.assertTrue(Engine.of(a).isEmpty(), "dead flight");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    private static void plough(GameTestHelper t, int release, String expected) {
        var a = owner(t);
        t.runAfterDelay(
                5,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.PRESS, 0)),
                                "brace"));
        t.runAfterDelay(
                6,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(2, InputMessage.Kind.HOLD, 0, 1)),
                                "hold"));
        t.runAfterDelay(
                release - 2,
                () -> {
                    t.assertTrue(Engine.of(a).orElseThrow().charge() != null, "run");
                    if (expected.equals("mow")) a.setYRot(70);
                });
        t.runAfterDelay(
                release,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(3, InputMessage.Kind.RELEASE, 0, 1)),
                                "brake"));
        t.runAfterDelay(
                release + 6,
                () -> {
                    var name = Engine.of(a).orElseThrow().node();
                    a.getServer().getPlayerList().remove(a);
                    t.assertTrue(name.equals(expected), "expected " + expected + " got " + name);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void early(GameTestHelper t) {
        plough(t, 20, "early");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mow(GameTestHelper t) {
        plough(t, 44, "mow");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brake(GameTestHelper t) {
        plough(t, 50, "release");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupt(GameTestHelper t) {
        var a = owner(t);
        t.runAfterDelay(
                5,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "turn"));
        t.runAfterDelay(11, () -> Engine.stop(a));
        t.runAfterDelay(
                24,
                () -> {
                    t.assertTrue(Engine.of(a).isEmpty(), "interrupted");
                    t.assertTrue(
                            Cooldowns.available(
                                            a,
                                            ID,
                                            AbilityData.ability(a.registryAccess(), ID)
                                                    .orElseThrow())
                                    == 1,
                            "no refund");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
    public void deliberateFlights(GameTestHelper t) {
        var a = owner(t);
        var skill = AbilityData.ability(a.registryAccess(), ID).orElseThrow();
        t.runAfterDelay(
                5,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "first"));
        t.runAfterDelay(
                43,
                () -> {
                    t.assertTrue(
                            Engine.of(a).isEmpty(),
                            "no automatic return " + Engine.of(a).map(r -> r.node()));
                    t.assertTrue(Cooldowns.available(a, ID, skill) == 1, "one left");
                    a.setYRot(180);
                    t.assertTrue(
                            PlayerMoves.input(
                                    a, new InputMessage(2, InputMessage.Kind.ABILITY, 0, 1)),
                            "turn back");
                });
        t.runAfterDelay(
                82,
                () -> {
                    t.assertTrue(Cooldowns.available(a, ID, skill) == 0, "empty");
                    t.assertTrue(
                            !PlayerMoves.input(
                                    a, new InputMessage(3, InputMessage.Kind.ABILITY, 0, 1)),
                            "third denied");
                    t.assertTrue(Engine.of(a).isEmpty(), "denied press cannot launch");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wall(GameTestHelper t) {
        var a = owner(t);
        for (int y = 2; y < 8; y++)
            for (int x = 1; x < 6; x++)
                t.setBlock(
                        new net.minecraft.core.BlockPos(x, y, 4),
                        net.minecraft.world.level.block.Blocks.STONE);
        var victim =
                t.spawnWithNoFreeWill(
                        net.minecraft.world.entity.EntityType.HUSK,
                        new net.minecraft.world.phys.Vec3(3.5, 2, 6.5));
        double z = a.getZ();
        t.runAfterDelay(
                5,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "throw"));
        t.runAfterDelay(
                43,
                () -> {
                    t.assertTrue(a.getZ() < z + 2.5, "went through wall");
                    t.assertTrue(victim.getHealth() == victim.getMaxHealth(), "hit through wall");
                    t.assertTrue(
                            t.getBlockState(new net.minecraft.core.BlockPos(3, 2, 4))
                                    .is(net.minecraft.world.level.block.Blocks.STONE),
                            "destroyed wall");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void steerFlight(GameTestHelper t) {
        var a = owner(t);
        double x = a.getX();
        t.runAfterDelay(
                4,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 1, 1)),
                                "launch"));
        t.runAfterDelay(
                17,
                () -> t.assertTrue(Engine.of(a).orElseThrow().node().equals("comet_left"), "bias"));
        t.runAfterDelay(
                28,
                () -> {
                    var spans = io.github.virtuouz.slop.combat.impl.weapon.Cables.view(a);
                    t.assertTrue(spans.isEmpty(), "second server line");
                    var run = Engine.of(a).orElseThrow();
                    var stand = Engine.standing(a).orElseThrow();
                    var at = a.server.getTickCount();
                    var bar = run.world("bar", net.minecraft.world.phys.Vec3.ZERO, stand, at);
                    var iron =
                            run.world(
                                    run.part().thrown().orElseThrow().track(),
                                    net.minecraft.world.phys.Vec3.ZERO,
                                    stand,
                                    at);
                    t.assertTrue(iron.z > bar.z, "iron did not lead");
                    t.assertTrue(
                            a.getX() > x + .45,
                            "steering " + (a.getX() - x) + " " + Engine.of(a).map(r -> r.node()));
                });
        t.runAfterDelay(
                43,
                () -> {
                    t.assertTrue(
                            io.github.virtuouz.slop.combat.impl.weapon.Cables.view(a).isEmpty(),
                            "line left behind");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void latch(GameTestHelper t) {
        var a = owner(t);
        for (int y = 2; y <= 6; y++)
            for (int x = 1; x < 6; x++)
                t.setBlock(
                        new net.minecraft.core.BlockPos(x, y, 6),
                        net.minecraft.world.level.block.Blocks.STONE);
        t.runAfterDelay(
                5,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        a, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "cast"));
        t.runAfterDelay(
                23,
                () -> {
                    t.assertTrue(
                            io.github.virtuouz.slop.combat.impl.weapon.Tether.of(a) != null,
                            "block bite");
                    io.github.virtuouz.slop.combat.impl.weapon.Tether.clear(a);
                });
        t.runAfterDelay(
                26,
                () -> {
                    t.assertTrue(Engine.of(a).isEmpty(), "release");
                    t.assertTrue(
                            io.github.virtuouz.slop.combat.impl.weapon.Cables.view(a).isEmpty(),
                            "cable");
                    a.getServer().getPlayerList().remove(a);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void installed(GameTestHelper t) {
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        var codec = io.github.virtuouz.slop.combat.impl.move.Graph.CODEC;
        for (String move : java.util.List.of("main", "special", "comet")) {
            var plan =
                    io.github.virtuouz.slop.combat.impl.move.MoveData.plan(
                                    t.getLevel().registryAccess(), ID.withSuffix("/" + move))
                            .orElseThrow();
            var graph = plan.graph();
            t.assertTrue(
                    graph.equals(
                            codec.parse(ops, codec.encodeStart(ops, graph).getOrThrow())
                                    .getOrThrow()),
                    move + " round trip");
            for (var n : graph.nodes().values())
                for (var blow : n.blows()) {
                    boolean loose =
                            n.thrown().filter(a -> a.track().equals(blow.track())).isPresent();
                    t.assertTrue(loose || blow.track().equals("main"), "unattached " + blow.id());
                }
        }
        t.succeed();
    }
}
