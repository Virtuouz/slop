package io.github.virtuouz.slop.testbed;

import static net.minecraft.world.entity.EquipmentSlot.*;

import io.github.virtuouz.slop.combat.impl.move.engine.*;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.Torn;
import io.github.virtuouz.slop.combat.impl.weapon.hatchet.Hatchet;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

public final class HatchetGameTest implements FabricGameTest {
    private static ServerPlayer actor(GameTestHelper t) {
        return SwingEffectGameTest.player(
                t,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:hatchet"))));
    }

    private static Husk target(GameTestHelper t) {
        var m = EntityType.HUSK.create(t.getLevel());
        m.moveTo(t.absoluteVec(new Vec3(3.5, 2, 3.5)));
        m.setNoAi(true);
        m.setPersistenceRequired();
        io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                m, io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE, java.util.List.of(), false);
        t.getLevel().addFreshEntity(m);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        m.setHealth(100);
        m.setItemSlot(HEAD, new ItemStack(Items.IRON_HELMET));
        return m;
    }

    private static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hatchetClock", timeoutTicks = 130)
    public void clock(GameTestHelper t) {
        var m = target(t);
        var original = m.getItemBySlot(HEAD);
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(Torn.tear(m, HEAD, Vec3.ZERO), "first claim");
                    t.assertTrue(
                            !Torn.tear(m, HEAD, Vec3.ZERO) && Hatchet.piece(m) == null,
                            "duplicate claim");
                    m.setItemSlot(OFFHAND, new ItemStack(Items.SHIELD));
                });
        t.runAfterDelay(13, () -> t.assertTrue(Torn.tear(m, OFFHAND, Vec3.ZERO), "second slot"));
        t.runAfterDelay(52, () -> t.assertTrue(Torn.inactive(m, HEAD), "early return"));
        t.runAfterDelay(
                54,
                () -> {
                    t.assertTrue(
                            !Torn.inactive(m, HEAD)
                                    && Torn.hidden(m, HEAD)
                                    && Torn.inactive(m, OFFHAND),
                            "independent timers");
                    t.assertTrue(!Torn.tear(m, HEAD, Vec3.ZERO), "hidden cannot restart");
                });
        t.runAfterDelay(
                104,
                () -> {
                    t.assertTrue(
                            !Torn.hidden(m, HEAD) && Torn.hidden(m, OFFHAND),
                            "visibility "
                                    + Torn.hidden(m, HEAD)
                                    + " "
                                    + Torn.hidden(m, OFFHAND)
                                    + " "
                                    + m.getRemovalReason());
                    t.assertTrue(
                            m.getItemBySlot(HEAD) == original && original.getDamageValue() == 0,
                            "original stack");
                    t.assertTrue(
                            t.getLevel()
                                    .getEntitiesOfClass(
                                            ItemEntity.class, m.getBoundingBox().inflate(2))
                                    .isEmpty(),
                            "loot");
                    t.assertTrue(Torn.tear(m, HEAD, Vec3.ZERO), "immediate reuse");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unload(GameTestHelper t) {
        var m = target(t);
        t.assertTrue(Torn.tear(m, HEAD, Vec3.ZERO), "tear");
        m.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(
                            !Torn.hidden(m, HEAD) && m.getItemBySlot(HEAD).is(Items.IRON_HELMET),
                            "chunk cleanup");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void death(GameTestHelper t) {
        var m = target(t);
        t.assertTrue(Torn.tear(m, HEAD, Vec3.ZERO), "tear");
        m.kill();
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(!Torn.hidden(m, HEAD), "death cleanup");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playerVictim(GameTestHelper t) {
        var p = actor(t);
        p.setItemSlot(OFFHAND, new ItemStack(Items.SHIELD));
        p.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        t.assertTrue(Torn.tear(p, OFFHAND, Vec3.ZERO) && !p.isUsingItem(), "shield still raised");
        var replacement = new ItemStack(Items.SHIELD);
        p.setItemSlot(OFFHAND, replacement);
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(
                            !Torn.hidden(p, OFFHAND) && p.getOffhandItem() == replacement,
                            "revision");
                    t.assertTrue(Torn.tear(p, OFFHAND, Vec3.ZERO), "new shield");
                    leave(p);
                });
        t.runAfterDelay(
                7,
                () -> {
                    t.assertTrue(!Torn.hidden(p, OFFHAND), "logout cleanup");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayers(GameTestHelper t) {
        var p = actor(t);
        var other = actor(t);
        var m = target(t);
        var item = m.getItemBySlot(HEAD);
        t.runAfterDelay(
                4,
                () -> {
                    for (var player : java.util.List.of(p, other)) {
                        var slot = Hatchet.piece(m);
                        if (slot != null) Torn.tear(m, slot, player.getLookAngle().scale(.1));
                    }
                    var displays =
                            t.getLevel()
                                    .getEntitiesOfClass(
                                            Display.ItemDisplay.class,
                                            m.getBoundingBox().inflate(1));
                    t.assertTrue(
                            displays.size() == 1 && displays.getFirst().getSlot(0).get() != item,
                            "one image");
                    leave(p);
                    leave(other);
                });
        t.runAfterDelay(
                8,
                () -> {
                    t.assertTrue(
                            Torn.inactive(m, HEAD) && m.getItemBySlot(HEAD) == item,
                            "attacker logout changed claim");
                    t.succeed();
                });
    }

    private void chain(GameTestHelper t, int interrupt) {
        var m = target(t);
        var p = actor(t);
        int[] seq = {0};
        double[] last = {Double.NEGATIVE_INFINITY};
        StringBuilder trace = new StringBuilder();
        for (int i = 0; i < 35; i++) {
            int at = i;
            t.runAfterDelay(
                    5 + i,
                    () -> {
                        var run = Engine.of(p).orElse(null);
                        if (run != null && at % 3 == 0)
                            trace.append(at + " " + run.node() + " " + m.getHealth() + " ");
                        if (at == 15 && (interrupt == 1 || interrupt == 2)) {
                            if (interrupt == 1) Engine.stop(p);
                            else p.setItemSlot(MAINHAND, ItemStack.EMPTY);
                            return;
                        }
                        if (interrupt == 4) {
                            if (at == 0 || at == 14 || at == 22)
                                PlayerMoves.input(
                                        p,
                                        new InputMessage(++seq[0], InputMessage.Kind.PRESS, 0, 0));
                            if (at == 1 || at == 15 || at == 23)
                                PlayerMoves.input(
                                        p,
                                        new InputMessage(
                                                ++seq[0], InputMessage.Kind.RELEASE, 0, 0));
                            return;
                        }
                        if (interrupt == 3 && seq[0] >= 4) return;
                        if (at != 0
                                && (run == null
                                        || last[0] == run.start()
                                        || p.getServer().getTickCount() < Rules.open(run) - 1))
                            return;
                        if (run != null) last[0] = run.start();
                        PlayerMoves.input(
                                p, new InputMessage(++seq[0], InputMessage.Kind.PRESS, 0, 0));
                        PlayerMoves.input(
                                p, new InputMessage(++seq[0], InputMessage.Kind.RELEASE, 0, 0));
                    });
        }
        double[] travel = {0};
        float[] beforeCast = {0};
        t.runAfterDelay(30, () -> beforeCast[0] = m.getHealth());
        boolean[] worn = {false};
        for (int i = 27; i <= 40; i++)
            t.runAfterDelay(
                    i,
                    () -> {
                        for (var layer :
                                t.getLevel()
                                        .getEntitiesOfClass(
                                                net.minecraft.world.entity.decoration.ArmorStand
                                                        .class,
                                                m.getBoundingBox().inflate(7))) {
                            if (layer.isMarker()
                                    && layer.isInvisible()
                                    && !layer.shouldBeSaved()
                                    && layer.getItemBySlot(HEAD).is(Items.IRON_HELMET)
                                    && layer.getItemBySlot(HEAD) != m.getItemBySlot(HEAD))
                                worn[0] = true;
                        }
                        for (var image :
                                t.getLevel()
                                        .getEntitiesOfClass(
                                                Display.ItemDisplay.class,
                                                m.getBoundingBox().inflate(6))) {
                            if (image.getSlot(0).get().isEmpty())
                                travel[0] = Math.max(travel[0], image.getZ() - m.getZ());
                        }
                    });
        t.runAfterDelay(
                42,
                () -> {
                    leave(p);
                    t.assertTrue(
                            m.getHealth() < 100
                                    && Torn.inactive(m, HEAD) == (interrupt == 0 || interrupt >= 3),
                            "hook " + trace);
                    t.assertTrue(
                            worn[0] == (interrupt == 0 || interrupt >= 3),
                            "missing or unearned worn layer");
                    if (interrupt == 0 || interrupt == 4)
                        t.assertTrue(
                                travel[0] > .8 || beforeCast[0] - m.getHealth() > 3,
                                "no cast " + travel[0] + " " + trace);
                    if (interrupt == 3)
                        t.assertTrue(
                                travel[0] < .8 && beforeCast[0] == m.getHealth(),
                                "cast without third press");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keyRelease(GameTestHelper t) {
        chain(t, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drop(GameTestHelper t) {
        chain(t, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sequence(GameTestHelper t) {
        chain(t, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupted(GameTestHelper t) {
        chain(t, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stowed(GameTestHelper t) {
        chain(t, 2);
    }
}
