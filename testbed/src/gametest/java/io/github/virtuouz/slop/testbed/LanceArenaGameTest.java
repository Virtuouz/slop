package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.ScriptedFighter.*;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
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

public final class LanceArenaGameTest implements FabricGameTest {
    private static final class Arena {
        private final ServerPlayer actor;
        private final Mob target;
        private final java.util.List<Mob> bodies = new java.util.ArrayList<>();
        private final Mode mode;
        private final Table table;
        private final Random random;
        private int next, attempts, accepted, sequence;
        private double lastStart = Double.NEGATIVE_INFINITY;

        @SuppressWarnings("unchecked")
        private Arena(boolean boss, GameTestHelper test, Table table, Mode mode, int seed) {
            this.table = table;
            this.mode = mode;
            random = new Random(seed);
            next = 25 + random.nextInt(10);
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(table.item()));
            test.assertTrue(item != Items.AIR, "Missing test weapon " + table.item());
            actor = SwingEffectGameTest.player(test, new ItemStack(item));
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            actor.setHealth(100);
            if (mode == Mode.BLOCKS)
                actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));

            for (int i = 0; i < (boss ? 1 : 3); i++) {
                Mob body;
                if (boss) {
                    var type =
                            BuiltInRegistries.ENTITY_TYPE.get(
                                    ResourceLocation.parse("slop_bosses:aveline"));
                    body =
                            test.spawnWithNoFreeWill(
                                    (EntityType<? extends Mob>) type, new Vec3(3.5, 2, 3.5));
                } else {
                    // Match the standard fighter's targets. Random regeneration changes net damage.
                    body = EntityType.HUSK.create(test.getLevel());
                    body.moveTo(test.absoluteVec(new Vec3(3.5, 2, 3.5 + i * .95)));
                    body.setNoAi(true);
                    AffixedMobs.assign(body, Tier.NONE, java.util.List.of(), false);
                    test.getLevel().addFreshEntity(body);
                    body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                    body.getAttribute(Attributes.ARMOR).setBaseValue(15);
                    body.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    body.setHealth(500);
                }
                bodies.add(body);
            }
            target = bodies.getFirst();
        }

        double health() {
            return bodies.stream().mapToDouble(Mob::getHealth).sum();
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
                double gap = delta.length() - (warning ? 3.4 : table.reach());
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
            if (mode == Mode.SKILLED && (accepted + 1) % table.every() == 0) {
                if (table.ability() > 0 && input(Kind.ABILITY, 0, table.ability())) {
                    accepted++;
                    attempts++;
                    return;
                }
                direction = table.direction();
            }
            attempts++;
            if (input(Kind.PRESS, direction, 0)) {
                input(Kind.RELEASE, direction, 0);
                accepted++;
                lastStart = run == null ? Double.NEGATIVE_INFINITY : run.start();
            }
        }
    }

    private static void play(GameTestHelper test, boolean boss, Table table, Mode mode, int seed) {
        var bot = new Arena(boss, test, table, mode, seed);
        int start = boss ? 85 : 5;
        double[] initial = {0};
        test.runAfterDelay(start - 1, () -> initial[0] = bot.health());
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(start + tick, () -> bot.step(at));
        }
        test.runAfterDelay(
                start + 161,
                () -> {
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "LANCE_FIGHT,%s,%s,%s,%d,%d,%d,%.3f,%.3f%n",
                            boss ? "boss" : "group",
                            table.item(),
                            mode,
                            seed,
                            bot.attempts,
                            bot.accepted,
                            initial[0] - bot.health(),
                            100 - bot.actor.getHealth());
                    bot.actor.getServer().getPlayerList().remove(bot.actor);
                    bot.bodies.forEach(Mob::discard);
                    test.assertTrue(
                            mode == Mode.BLOCKS ? bot.attempts == 0 : bot.accepted > 0, "Policy");
                    test.succeed();
                });
    }

    private static final Table LANCE = new Table("slop_weapons:lance", 2.75, 6, 0, 4);

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceskilled0(GameTestHelper t) {
        play(t, true, LANCE, Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceskilled1(GameTestHelper t) {
        play(t, true, LANCE, Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceskilled2(GameTestHelper t) {
        play(t, true, LANCE, Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceskilled3(GameTestHelper t) {
        play(t, true, LANCE, Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceskilled4(GameTestHelper t) {
        play(t, true, LANCE, Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancetimed0(GameTestHelper t) {
        play(t, true, LANCE, Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancetimed1(GameTestHelper t) {
        play(t, true, LANCE, Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancetimed2(GameTestHelper t) {
        play(t, true, LANCE, Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancetimed3(GameTestHelper t) {
        play(t, true, LANCE, Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancetimed4(GameTestHelper t) {
        play(t, true, LANCE, Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancemasher0(GameTestHelper t) {
        play(t, true, LANCE, Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancemasher1(GameTestHelper t) {
        play(t, true, LANCE, Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancemasher2(GameTestHelper t) {
        play(t, true, LANCE, Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancemasher3(GameTestHelper t) {
        play(t, true, LANCE, Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslancemasher4(GameTestHelper t) {
        play(t, true, LANCE, Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceblocks0(GameTestHelper t) {
        play(t, true, LANCE, Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceblocks1(GameTestHelper t) {
        play(t, true, LANCE, Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceblocks2(GameTestHelper t) {
        play(t, true, LANCE, Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceblocks3(GameTestHelper t) {
        play(t, true, LANCE, Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_lance", timeoutTicks = 280)
    public void bosslanceblocks4(GameTestHelper t) {
        play(t, true, LANCE, Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceskilled0(GameTestHelper t) {
        play(t, false, LANCE, Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceskilled1(GameTestHelper t) {
        play(t, false, LANCE, Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceskilled2(GameTestHelper t) {
        play(t, false, LANCE, Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceskilled3(GameTestHelper t) {
        play(t, false, LANCE, Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceskilled4(GameTestHelper t) {
        play(t, false, LANCE, Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancetimed0(GameTestHelper t) {
        play(t, false, LANCE, Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancetimed1(GameTestHelper t) {
        play(t, false, LANCE, Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancetimed2(GameTestHelper t) {
        play(t, false, LANCE, Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancetimed3(GameTestHelper t) {
        play(t, false, LANCE, Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancetimed4(GameTestHelper t) {
        play(t, false, LANCE, Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancemasher0(GameTestHelper t) {
        play(t, false, LANCE, Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancemasher1(GameTestHelper t) {
        play(t, false, LANCE, Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancemasher2(GameTestHelper t) {
        play(t, false, LANCE, Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancemasher3(GameTestHelper t) {
        play(t, false, LANCE, Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplancemasher4(GameTestHelper t) {
        play(t, false, LANCE, Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceblocks0(GameTestHelper t) {
        play(t, false, LANCE, Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceblocks1(GameTestHelper t) {
        play(t, false, LANCE, Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceblocks2(GameTestHelper t) {
        play(t, false, LANCE, Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceblocks3(GameTestHelper t) {
        play(t, false, LANCE, Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_lance", timeoutTicks = 280)
    public void grouplanceblocks4(GameTestHelper t) {
        play(t, false, LANCE, Mode.BLOCKS, 4);
    }

    private static final Table SWORD = new Table("slop_weapons:sword", 2.1, 1, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordskilled0(GameTestHelper t) {
        play(t, true, SWORD, Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordskilled1(GameTestHelper t) {
        play(t, true, SWORD, Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordskilled2(GameTestHelper t) {
        play(t, true, SWORD, Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordskilled3(GameTestHelper t) {
        play(t, true, SWORD, Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordskilled4(GameTestHelper t) {
        play(t, true, SWORD, Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordtimed0(GameTestHelper t) {
        play(t, true, SWORD, Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordtimed1(GameTestHelper t) {
        play(t, true, SWORD, Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordtimed2(GameTestHelper t) {
        play(t, true, SWORD, Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordtimed3(GameTestHelper t) {
        play(t, true, SWORD, Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordtimed4(GameTestHelper t) {
        play(t, true, SWORD, Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordmasher0(GameTestHelper t) {
        play(t, true, SWORD, Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordmasher1(GameTestHelper t) {
        play(t, true, SWORD, Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordmasher2(GameTestHelper t) {
        play(t, true, SWORD, Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordmasher3(GameTestHelper t) {
        play(t, true, SWORD, Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordmasher4(GameTestHelper t) {
        play(t, true, SWORD, Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordblocks0(GameTestHelper t) {
        play(t, true, SWORD, Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordblocks1(GameTestHelper t) {
        play(t, true, SWORD, Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordblocks2(GameTestHelper t) {
        play(t, true, SWORD, Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordblocks3(GameTestHelper t) {
        play(t, true, SWORD, Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_boss_sword", timeoutTicks = 280)
    public void bossswordblocks4(GameTestHelper t) {
        play(t, true, SWORD, Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordskilled0(GameTestHelper t) {
        play(t, false, SWORD, Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordskilled1(GameTestHelper t) {
        play(t, false, SWORD, Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordskilled2(GameTestHelper t) {
        play(t, false, SWORD, Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordskilled3(GameTestHelper t) {
        play(t, false, SWORD, Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordskilled4(GameTestHelper t) {
        play(t, false, SWORD, Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordtimed0(GameTestHelper t) {
        play(t, false, SWORD, Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordtimed1(GameTestHelper t) {
        play(t, false, SWORD, Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordtimed2(GameTestHelper t) {
        play(t, false, SWORD, Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordtimed3(GameTestHelper t) {
        play(t, false, SWORD, Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordtimed4(GameTestHelper t) {
        play(t, false, SWORD, Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordmasher0(GameTestHelper t) {
        play(t, false, SWORD, Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordmasher1(GameTestHelper t) {
        play(t, false, SWORD, Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordmasher2(GameTestHelper t) {
        play(t, false, SWORD, Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordmasher3(GameTestHelper t) {
        play(t, false, SWORD, Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordmasher4(GameTestHelper t) {
        play(t, false, SWORD, Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordblocks0(GameTestHelper t) {
        play(t, false, SWORD, Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordblocks1(GameTestHelper t) {
        play(t, false, SWORD, Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordblocks2(GameTestHelper t) {
        play(t, false, SWORD, Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordblocks3(GameTestHelper t) {
        play(t, false, SWORD, Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_group_sword", timeoutTicks = 280)
    public void groupswordblocks4(GameTestHelper t) {
        play(t, false, SWORD, Mode.BLOCKS, 4);
    }
}
