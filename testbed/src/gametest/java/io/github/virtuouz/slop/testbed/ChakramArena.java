package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Random;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** One server actor per arena. The five seeds replay the same warning schedule for each policy. */
final class ChakramArena {
    enum Mode {
        SKILLED,
        TIMED,
        MASHER,
        BLOCKS
    }

    record Table(String item, double reach, int direction, int ability, int every) {}

    private final ServerPlayer actor;
    private final Mob target;
    private final java.util.List<Mob> foes = new java.util.ArrayList<>();
    private final Mode mode;
    private final Table table;
    private final Random random;
    private int next, attempts, accepted, sequence;
    private double lastStart = Double.NEGATIVE_INFINITY;

    private ChakramArena(GameTestHelper test, Table table, Mode mode, int seed, boolean group) {
        this.table = table;
        this.mode = mode;
        random = new Random(seed);
        next = 25 + random.nextInt(10);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(table.item));
        test.assertTrue(item != Items.AIR, "Missing test weapon " + table.item);
        actor = SwingEffectGameTest.player(test, new ItemStack(item));
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        actor.setHealth(100);
        actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        if (mode == Mode.BLOCKS)
            actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        if (group) {
            foes.add(spawn(test, EntityType.HUSK, new Vec3(3.5, 2, 3.5)));
            foes.add(spawn(test, EntityType.HUSK, new Vec3(2.6, 2, 4.1)));
            foes.add(spawn(test, EntityType.HUSK, new Vec3(4.4, 2, 4.1)));
        } else {
            foes.add(spawn(test, EntityType.WARDEN, new Vec3(3.5, 2, 3.5)));
        }
        target = foes.getFirst();
        for (var foe : foes) {
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            foe.getAttribute(Attributes.ARMOR).setBaseValue(15);
            foe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            foe.setHealth(500);
        }
    }

    private static Mob spawn(GameTestHelper test, EntityType<? extends Mob> type, Vec3 at) {
        var foe = type.create(test.getLevel());
        foe.moveTo(test.absoluteVec(at));
        foe.setNoAi(true);
        AffixedMobs.assign(foe, Tier.NONE, java.util.List.of(), false);
        test.getLevel().addFreshEntity(foe);
        return foe;
    }

    private boolean input(Kind kind, int direction, int slot) {
        return PlayerMoves.input(actor, new InputMessage(++sequence, kind, direction, slot));
    }

    private void step(int tick) {
        if (!actor.isAlive() || !target.isAlive()) return;
        Vec3 delta = target.position().subtract(actor.position()).multiply(1, 0, 1);
        actor.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        actor.setYHeadRot(actor.getYRot());
        boolean warning = next - tick <= 7;
        if (mode == Mode.BLOCKS) {
            if (!actor.isUsingItem())
                actor.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        } else if (mode == Mode.SKILLED) {
            double gap = delta.length() - (warning ? 3.4 : table.reach);
            actor.move(MoverType.SELF, delta.normalize().scale(Math.clamp(gap, -.19, .19)));
        }
        if (tick == next) {
            if (delta.length() <= 2.65) actor.hurt(target.damageSources().mobAttack(target), 5);
            next += 30 + random.nextInt(12);
        }
        if (mode == Mode.BLOCKS || mode == Mode.SKILLED && warning) return;
        var run = Engine.of(actor).orElse(null);
        if (mode == Mode.MASHER) {
            if (tick % 3 != 0) return;
        } else if (run != null
                && (lastStart == run.start()
                        || actor.getServer().getTickCount()
                                < Rules.open(run) - Math.min(1, Presses.buffer(actor, run))))
            return;
        int direction = 0;
        if (mode == Mode.SKILLED && (accepted + 1) % table.every == 0) {
            if (table.ability > 0 && input(Kind.ABILITY, 0, table.ability)) {
                accepted++;
                attempts++;
                return;
            }
            direction = table.direction;
        }
        attempts++;
        if (input(Kind.PRESS, direction, 0)) {
            input(Kind.RELEASE, direction, 0);
            accepted++;
            lastStart = run == null ? Double.NEGATIVE_INFINITY : run.start();
        }
    }

    static void fight(GameTestHelper test, Table table, Mode mode, int seed, boolean group) {
        var bot = new ChakramArena(test, table, mode, seed, group);
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(5 + tick, () -> bot.step(at));
        }
        test.runAfterDelay(
                166,
                () -> {
                    double dealt =
                            bot.foes.stream()
                                    .mapToDouble(m -> Math.max(0, 500 - m.getHealth()))
                                    .sum();
                    test.assertTrue(
                            dealt >= 0 && (mode != Mode.BLOCKS || dealt == 0),
                            "Uncontrolled target health");
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "FIGHT,%s,%s,%s,%d,%d,%d,%.3f,%.3f%n",
                            group ? "group" : "boss",
                            table.item,
                            mode,
                            seed,
                            bot.attempts,
                            bot.accepted,
                            dealt,
                            100 - bot.actor.getHealth());
                    bot.actor.getServer().getPlayerList().remove(bot.actor);
                    test.assertTrue(
                            mode == Mode.BLOCKS ? bot.attempts == 0 : bot.accepted > 0,
                            "Input policy failed");
                    test.succeed();
                });
    }
}
