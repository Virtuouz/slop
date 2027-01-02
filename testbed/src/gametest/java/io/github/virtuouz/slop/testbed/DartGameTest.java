package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public final class DartGameTest implements FabricGameTest {
    private static ServerPlayer equip(GameTestHelper h) {
        return SwingEffectGameTest.player(h, new ItemStack(DartTrial.item), new Vec3(3.5, 2, .5));
    }

    private static void end(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void switchCatchAndSwap(GameTestHelper h) {
        var p = equip(h);
        // Eight blocks fit diagonally inside the test walls.
        p.moveTo(h.absoluteVec(new Vec3(.8, 2, .8)), -45, 0);
        h.assertTrue(
                AbilityData.slot(p, 1).orElseThrow().equals(DartTrial.id("switch_dart")),
                "slot one");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        h.assertTrue(!DartTrial.allowed(p), "shield must prevent attacks and switching");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        var state = new DartTrial();
        state.start(p, 0, true);
        for (int i = 0; i < 3; i++) state.tick(p, i);
        var join = state.snapshot();
        h.assertTrue(
                join.extended()
                        && join.blow() == 1
                        && Math.abs(join.to().distanceTo(DartShot.hand(p)) - 8) < .001,
                "late view " + join + " hand " + DartShot.hand(p));
        state.start(p, 3, true);
        for (int i = 3; i < 8; i++) {
            p.setPos(p.position().add(.15, 0, 0));
            state.tick(p, i);
        }
        h.assertTrue(
                state.snapshot().extended()
                        && state.snapshot().to().distanceTo(DartShot.hand(p)) < .001,
                "catch or recovery");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DartTrial.item));
        state.start(p, 10, false);
        h.assertTrue(!state.snapshot().extended(), "swap reset");
        p.setHealth(0);
        h.assertTrue(!state.holds(p), "death reset");
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void closedDoorAndWall(GameTestHelper h) {
        var p = equip(h);
        var victim = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 5.5));
        var health = victim.getHealth();
        h.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        for (var block : new Block[] {Blocks.STONE, Blocks.OAK_DOOR}) {
            var pos = new BlockPos(3, 2, 3);
            h.setBlock(pos, block);
            h.setBlock(
                    pos.above(),
                    block == Blocks.STONE
                            ? block.defaultBlockState()
                            : block.defaultBlockState()
                                    .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            var shot = new DartShot(p, true, 1);
            double far = 0;
            for (int i = 0; i < 8 && !shot.finished(); i++)
                far = Math.max(far, shot.advance(p).to().distanceTo(DartShot.hand(p)));
            h.assertTrue(
                    far > 2
                            && far < 3.6
                            && shot.finished()
                            && shot.frame().to().distanceTo(DartShot.hand(p)) < .001,
                    "stop and return " + block + " at " + far);
            h.assertTrue(health == victim.getHealth(), "hit through wall");
            var reel = new DartShot(p, false, 1, DartMotion.IN);
            for (int tick = 0; tick < 18; tick++) {
                var frame = reel.advance(p);
                h.assertTrue(Double.isFinite(frame.to().length()), "early switch catch");
            }
            h.assertTrue(reel.finished() && health == victim.getHealth(), "switch through wall");
        }
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void zombieRangeSeries(GameTestHelper h) {
        var p = equip(h);
        var victim = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 3.5));
        for (int distance : new int[] {3, 5, 7})
            for (boolean lead : new boolean[] {false, true})
                for (boolean walking : new boolean[] {false, true}) {
                    int hits = 0;
                    for (int n = 0; n < 20; n++) {
                        double speed = walking ? (n % 2 == 0 ? 1 : -1) * (.11 + .015 * (n / 2)) : 0;
                        double flight = distance * 3.0 / 8;
                        p.setYRot(
                                lead
                                        ? (float)
                                                -Math.toDegrees(
                                                        Math.atan2(speed * flight, distance))
                                        : 0);
                        var shot = new DartShot(p, true, n % 4 + 1);
                        victim.setHealth(victim.getMaxHealth());
                        int landed = 0;
                        for (int tick = 1; tick <= 8; tick++) {
                            double x = speed * tick;
                            victim.setPos(p.position().add(x, 0, distance));
                            float health = victim.getHealth();
                            shot.advance(p);
                            if (victim.getHealth() < health) landed++;
                        }
                        h.assertTrue(landed <= 1, "duplicate damage");
                        hits += landed;
                    }
                    LoggerFactory.getLogger("dart")
                            .info(
                                    "dart range={} walking={} lead={} hits={}/20",
                                    distance,
                                    walking,
                                    lead,
                                    hits);
                    if (!walking || lead)
                        h.assertTrue(
                                hits >= (walking ? 16 : 20), "reach " + distance + " hits " + hits);
                }
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arrivals(GameTestHelper h) {
        var p = equip(h);
        var start = p.position();
        var victim = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 5.5));
        for (int button :
                new int[] {
                    0, DartHook.LEFT, DartHook.RIGHT, DartHook.JUMP, DartHook.ATTACK, DartHook.BACK
                }) {
            p.setPos(start);
            victim.setHealth(victim.getMaxHealth());
            var hook = DartHook.cast(p, victim, button);
            h.assertTrue(hook != null && !hook.yank, "tall target must pull player");
            double high = 0, side = 0;
            while (hook.advance(p)) {
                high = Math.max(high, p.getY() - start.y);
                if (Math.abs(p.getX() - start.x) > Math.abs(side)) side = p.getX() - start.x;
            }
            boolean behind = button != 0 && button != DartHook.BACK;
            h.assertTrue(
                    (p.getZ() > victim.getZ()) == behind
                            && p.distanceTo(victim) >= 1.2
                            && p.distanceTo(victim) <= 1.5,
                    "arrival " + button + " at " + p.position());
            if (button == DartHook.JUMP) h.assertTrue(high > victim.getBbHeight(), "clears head");
            if (button == DartHook.LEFT) h.assertTrue(side > .8, "left");
            if (button == DartHook.RIGHT) h.assertTrue(side < -.8, "right");
            if (button == DartHook.ATTACK)
                h.assertTrue(victim.getHealth() < victim.getMaxHealth(), "stab");
        }
        p.setPos(start);
        victim.setBaby(true);
        var pull = DartHook.cast(p, victim, DartHook.BACK);
        h.assertTrue(pull != null && pull.yank, "small enemy");
        while (pull.advance(p)) {}
        h.assertTrue(Math.abs(p.distanceTo(victim) - 2.5) < .01, "yank distance");
        victim.discard();
        var boss = h.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(3.5, 2, 5.5));
        boss.getAttribute(Attributes.SCALE).setBaseValue(.4);
        boss.refreshDimensions();
        h.assertTrue(boss.getBbHeight() < p.getBbHeight(), "small boss fixture");
        var refused = DartHook.cast(p, boss, DartHook.BACK);
        h.assertTrue(refused != null && !refused.yank, "even small bosses stay put");
        boss.discard();
        var wide = h.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(3.5, 2, 5.5));
        var fallback = DartHook.cast(p, wide, DartHook.BACK);
        h.assertTrue(fallback != null && !fallback.yank, "large enemy pulls player");
        while (fallback.advance(p)) {}
        h.assertTrue(p.distanceTo(wide) > 2.5 && p.distanceTo(wide) < 3, "room for the head");
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hookAndFreeLine(GameTestHelper h) {
        var p = equip(h);
        var start = p.position();
        var victim = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 5.5));
        var state = new DartTrial();
        long now = p.server.getTickCount();
        h.assertTrue(state.hook(p, now, 0), "first hook");
        for (int i = 0; i < 10; i++) state.tick(p, now + i);
        h.assertTrue(
                p.distanceTo(victim) >= 1.2 && p.distanceTo(victim) <= 1.5, "ordinary arrival");
        p.setPos(start);
        h.assertTrue(!state.hook(p, now + 10, 0), "cooldown");
        state.start(p, now + 11, true);
        for (int i = 11; i < 14; i++) state.tick(p, now + i);
        h.assertTrue(state.hook(p, now + 14, 0), "confirmed hit overrides cooldown");
        state.tick(p, now + 14);
        h.assertTrue(state.snapshot().blow() == DartFrame.HOOK, "observer joins during pull");
        for (int i = 15; i <= 19; i++) state.tick(p, now + i);
        h.assertTrue(state.snapshot().extended() && state.snapshot().blow() == 0, "still long");
        h.assertTrue(!state.hook(p, now + 19, 0), "cannot reuse");
        state.start(p, now + 19, true);
        h.assertTrue(
                !state.snapshot().extended() && state.snapshot().blow() == 1, "switch at landing");
        h.assertTrue(!state.hook(p, now + 20, 0), "cannot hook during short attack");
        for (int i = 20; i <= 40; i++) state.tick(p, now + i);
        p.setPos(start);
        h.assertTrue(state.hook(p, now + 80, 0), "cooldown expires");
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void terrainReleaseAndBreaks(GameTestHelper h) {
        var p = equip(h);
        var start = p.position();
        var anchor = new BlockPos(3, 3, 6);
        h.setBlock(anchor, Blocks.STONE);
        var hook = DartHook.cast(p, null, 0);
        p.fallDistance = 4;
        h.assertTrue(hook != null && hook.advance(p) && hook.advance(p), "terrain launch");
        h.assertTrue(p.getY() > start.y && p.fallDistance == 4, "flat arc preserves debt");
        hook.input(DartHook.JUMP);
        h.assertTrue(
                !hook.advance(p)
                        && p.getDeltaMovement().z > 0
                        && p.getDeltaMovement().length() <= .851,
                "early release");
        p.setPos(start);
        hook = DartHook.cast(p, null, 0);
        h.setBlock(anchor, Blocks.AIR);
        h.assertTrue(!hook.advance(p), "anchor removed");
        h.setBlock(anchor, Blocks.STONE);
        hook = DartHook.cast(p, null, 0);
        h.setBlock(new BlockPos(3, 2, 1), Blocks.STONE);
        h.assertTrue(!hook.advance(p) && p.position().equals(start), "foot obstruction");
        h.setBlock(new BlockPos(3, 2, 1), Blocks.AIR);
        for (var block : new Block[] {Blocks.STONE, Blocks.CHEST, Blocks.OAK_DOOR}) {
            h.setBlock(new BlockPos(3, 3, 2), block);
            h.assertTrue(DartHook.cast(p, null, 0) == null, "nearby use");
        }
        h.setBlock(new BlockPos(3, 3, 2), Blocks.AIR);
        var mob = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 5.5));
        hook = DartHook.cast(p, mob, 0);
        mob.discard();
        h.assertTrue(!hook.advance(p), "lost enemy");
        hook = DartHook.cast(p, null, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(!hook.advance(p), "item lost");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DartTrial.item));
        hook = DartHook.cast(p, null, 0);
        p.setHealth(0);
        h.assertTrue(!hook.advance(p), "death");
        h.assertTrue(!DartHook.loaded(p.level(), p.getBoundingBox().move(50000, 0, 0)), "unloaded");
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void expiryAndProtection(GameTestHelper h) {
        var p = equip(h);
        var other = SwingEffectGameTest.player(h, ItemStack.EMPTY, new Vec3(3.5, 2, 5.5));
        boolean previous = p.server.isPvpAllowed();
        try {
            p.server.setPvpAllowed(false);
            h.assertTrue(DartHook.cast(p, other, DartHook.BACK) == null, "no player grab");
        } finally {
            p.server.setPvpAllowed(previous);
            p.server.getPlayerList().remove(other);
        }
        h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 5.5));
        var state = new DartTrial();
        long now = p.server.getTickCount();
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        h.assertTrue(!state.hook(p, now, 0), "shield");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        var start = p.position();
        h.assertTrue(state.hook(p, now, 0), "hook");
        for (int i = 0; i < 10; i++) state.tick(p, now + i);
        p.setPos(start);
        state.start(p, now + 10, true);
        for (int i = 10; i < 28; i++) state.tick(p, now + i);
        h.assertTrue(!state.hook(p, now + 28, 0), "expired closing line");
        end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drawnContacts(GameTestHelper h) {
        var p = equip(h);
        p.setPos(h.absoluteVec(new Vec3(3.5, 2, 3.5)));
        for (int i = 1; i <= 5; i++) {
            var shot = new DartShot(p, false, i);
            int contact = DartMotion.CONTACT[i - 1];
            var point = Guard.cut(contact, DartMotion.SHORT.at(contact)).points()[18];
            var victim =
                    h.spawnWithNoFreeWill(
                            EntityType.ZOMBIE, new Vec3(3.5, 2, 3.5).add(point.x, 0, point.z));
            for (int j = DartMotion.SHORT.start(i) + 1; j <= contact; j++) {
                shot.advance(p);
                h.assertTrue(
                        (victim.getHealth() < victim.getMaxHealth()) == (j == contact),
                        "cut " + i + " time " + j);
            }
            victim.discard();
        }
        end(h, p);
    }
}
