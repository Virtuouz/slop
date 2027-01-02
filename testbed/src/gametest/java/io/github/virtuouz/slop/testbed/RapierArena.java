package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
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
final class RapierArena {
    enum Mode {
        SKILLED,
        TIMED,
        MASHER,
        BLOCKS
    }

    record Table(String item, double reach, int direction, int ability, int every) {}

    private final ServerPlayer actor;
    private final Mob[] opponents;
    private Mob target;
    private int hits, kills, firstKill;
    private float health;
    private final Mode mode;
    private final Table table;
    private final Random random;
    private int next, attempts, accepted, sequence;
    private double lastStart = Double.NEGATIVE_INFINITY;

    private RapierArena(GameTestHelper test, Table table, Mode mode, int seed, String scene) {
        this.table = table;
        this.mode = mode;
        random = new Random(seed);
        next = 25 + random.nextInt(10);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(table.item));
        test.assertTrue(item != Items.AIR, "Missing test weapon " + table.item);
        actor = SwingEffectGameTest.player(test, new ItemStack(item), new Vec3(3.5, 2, 2.75));
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        actor.setHealth(100);
        if (mode == Mode.BLOCKS)
            actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        opponents = new Mob[scene.equals("group") ? 3 : 1];
        for (int i = 0; i < opponents.length; ++i) {
            Vec3 pos = new Vec3(3.5 + (i == 0 ? 0 : i == 1 ? -.68 : .68), 2, 4.75 + i * .55);
            Mob body =
                    scene.equals("boss")
                            ? test.spawnWithNoFreeWill(EntityType.WARDEN, pos)
                            : test.spawnWithNoFreeWill(EntityType.HUSK, pos);
            // Leave normal movement and limb updates active while the arena controls each step.
            for (int retry = 0;
                    !scene.equals("boss") && !AffixedMobs.get(body).equals(MobAffixes.NONE);
                    retry++) {
                test.assertTrue(retry < 20, "Unable to supply a plain husk");
                body.discard();
                body = test.spawnWithNoFreeWill(EntityType.HUSK, pos);
            }
            body.setHealth(scene.equals("boss") ? 30 : 20);
            if (body instanceof net.minecraft.world.entity.monster.Husk h) h.setBaby(false);
            body.setYBodyRot(180);
            body.getAttribute(Attributes.ARMOR).setBaseValue(15);
            body.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            opponents[i] = body;
        }
        target = opponents[0];
        health = remaining();
    }

    private float remaining() {
        float sum = 0;
        for (var body : opponents) sum += body.getHealth();
        return sum;
    }

    private void measure() {
        float left = remaining();
        if (left < health) hits++;
        health = left;
        if (!target.isAlive() && kills < opponents.length) {
            if (kills == 0) firstKill = hits;
            if (++kills < opponents.length) target = opponents[kills];
        }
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

    static void fight(GameTestHelper test, Table table, Mode mode, int seed, String scene) {
        var bot = new RapierArena(test, table, mode, seed, scene);
        float initial = bot.health;
        class Clock implements Runnable {
            int tick;

            public void run() {
                bot.measure();
                if (bot.kills < bot.opponents.length
                        && bot.actor.isAlive()
                        && tick < (mode == Mode.BLOCKS ? 160 : 1600)) {
                    // Continue the approach after knockback. A boss holds its ground.
                    if (!scene.equals("boss")) {
                        Vec3 offset =
                                bot.actor
                                        .position()
                                        .subtract(bot.target.position())
                                        .multiply(1, 0, 1);
                        double travel = Math.clamp(offset.length() - 2.72, 0, .065);
                        if (travel > 0 && tick < bot.next - 7)
                            bot.target.move(MoverType.SELF, offset.normalize().scale(travel));
                    }
                    bot.step(tick++);
                    return;
                }
                System.out.printf(
                        java.util.Locale.ROOT,
                        "RAPIER_FIGHT,%s,%s,%s,%d,%d,%d,%.3f,%.3f,%d,%d,%d,%d%n",
                        scene,
                        table.item,
                        mode,
                        seed,
                        bot.attempts,
                        bot.accepted,
                        initial - bot.health,
                        100 - bot.actor.getHealth(),
                        bot.hits,
                        bot.firstKill,
                        tick,
                        bot.kills);
                bot.actor.getServer().getPlayerList().remove(bot.actor);
                test.assertTrue(
                        mode == Mode.BLOCKS ? bot.attempts == 0 : bot.accepted > 0,
                        "Input policy failed");
                test.succeed();
            }
        }
        var clock = new Clock();
        for (int i = 0; i <= 1600; i++) test.runAfterDelay(5 + i, clock::run);
    }
}
