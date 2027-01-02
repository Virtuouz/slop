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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** One server actor per arena. The five seeds replay the same warning schedule for each policy. */
final class OdachiArena {
    enum Mode {
        SKILLED,
        TIMED,
        MASHER,
        BLOCKS
    }

    record Table(String item, double reach, int direction, int ability, int every) {}

    private final ServerPlayer actor;
    private final net.minecraft.world.entity.Mob target;
    private final java.util.List<net.minecraft.world.entity.Mob> field =
            new java.util.ArrayList<>();
    private final Mode mode;
    private final Table table;
    private final Random random;
    private int next, attempts, accepted, sequence;
    private double lastStart = Double.NEGATIVE_INFINITY;

    private OdachiArena(GameTestHelper test, Table table, Mode mode, int seed, boolean boss) {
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
        // Random affixes can regenerate above the baseline or displace a stationary fighter.
        if (boss) {
            target =
                    (net.minecraft.world.entity.Mob)
                            BuiltInRegistries.ENTITY_TYPE
                                    .get(ResourceLocation.parse("slop_bosses:aveline"))
                                    .create(test.getLevel());
            target.setPos(test.absoluteVec(new Vec3(3.5, 2, 3.5)));
            target.setNoAi(true);
            test.getLevel().addFreshEntity(target);
            field.add(target);
        } else {
            for (double x : new double[] {3.5, 2.65, 4.35}) {
                var body = EntityType.HUSK.create(test.getLevel());
                body.moveTo(test.absoluteVec(new Vec3(x, 2, x == 3.5 ? 3.5 : 3.75)));
                body.setNoAi(true);
                AffixedMobs.assign(body, Tier.NONE, java.util.List.of(), false);
                test.getLevel().addFreshEntity(body);
                field.add(body);
            }
            target = field.getFirst();
        }
        for (var mob : field) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            if (!boss) mob.getAttribute(Attributes.ARMOR).setBaseValue(15);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.setHealth(500);
        }
    }

    private double loss;
    private double[] health;

    // Boss initialization and mob healing can change the arena's initial health.
    private void sample() {
        if (health == null) {
            health =
                    field.stream().mapToDouble(net.minecraft.world.entity.Mob::getHealth).toArray();
            return;
        }
        for (int i = 0; i < health.length; ++i) {
            double hp = field.get(i).getHealth();
            loss += Math.max(0, health[i] - hp);
            health[i] = hp;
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
        boolean axe = table.item.equals("slop_weapons:battle_axe");
        var wounds = io.github.virtuouz.slop.combat.impl.weapon.Wounds.view(actor);
        // Stay in range for a trade only while there is still time to answer it.
        boolean trade = axe && wounds.due() - actor.level().getGameTime() > 12 && wounds.debt() < 3;
        boolean warning = next - tick <= 7 && !trade;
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
        if (!axe && mode == Mode.SKILLED && (accepted + 1) % table.every == 0) {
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

    static void fight(GameTestHelper test, Table table, Mode mode, int seed, boolean boss) {
        var bot = new OdachiArena(test, table, mode, seed, boss);
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(
                    5 + tick,
                    () -> {
                        bot.sample();
                        bot.step(at);
                    });
        }
        test.runAfterDelay(
                166,
                () -> {
                    bot.sample();
                    double dealt = bot.loss;
                    test.assertTrue(
                            dealt >= 0 && (mode != Mode.BLOCKS || dealt == 0),
                            "Uncontrolled target health");
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "FIGHT,%s,%s,%s,%d,%d,%d,%.3f,%.3f%n",
                            boss ? "boss" : "group",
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
