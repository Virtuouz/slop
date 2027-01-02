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
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** One server actor per arena. The five seeds replay the same warning schedule for each policy. */
public final class ChainAxeArenaGameTest implements FabricGameTest {
    static final class Arena {
        enum Mode {
            SKILLED,
            TIMED,
            MASHER,
            BLOCKS
        }

        record Table(String item, double reach, int direction, int ability, int every) {}

        private final ServerPlayer actor;
        private Husk target;
        private final Mode mode;
        private final Table table;
        private final Random random;
        private int next, attempts, accepted, sequence;
        private double lastStart = Double.NEGATIVE_INFINITY;

        private Arena(GameTestHelper test, Table table, Mode mode, int seed) {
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
            target = EntityType.HUSK.create(test.getLevel());
            target.moveTo(test.absoluteVec(new Vec3(3.5, 2, 3.5)));
            target.setNoAi(true);
            AffixedMobs.assign(target, Tier.NONE, java.util.List.of(), false);
            test.getLevel().addFreshEntity(target);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            target.getAttribute(Attributes.ARMOR).setBaseValue(15);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            target.setHealth(500);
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
    }

    private static void fight(
            GameTestHelper test, Arena.Table row, Arena.Mode mode, int seed, boolean boss) {
        Arena bot = new Arena(test, row, mode, seed);
        var enemies = new java.util.ArrayList<Husk>();
        enemies.add(bot.target);
        if (boss) {
            bot.target.getAttribute(Attributes.SCALE).setBaseValue(2);
        } else {
            for (double x : new double[] {2, 5}) {
                var extra = EntityType.HUSK.create(test.getLevel());
                extra.moveTo(test.absoluteVec(new Vec3(x, 2, 4.5)));
                extra.setNoAi(true);
                AffixedMobs.assign(extra, Tier.NONE, java.util.List.of(), false);
                test.getLevel().addFreshEntity(extra);
                enemies.add(extra);
            }
            for (Husk e : enemies) {
                e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
                e.getAttribute(Attributes.ARMOR).setBaseValue(15);
                e.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                e.setHealth(20);
            }
        }
        int[] hits = new int[enemies.size()];
        float[] health = new float[hits.length];
        double[] dealt = new double[hits.length];
        java.util.Arrays.fill(health, boss ? 500 : 20);
        for (int i = 0; i < 160; i++) {
            int at = i;
            test.runAfterDelay(
                    5 + i,
                    () -> {
                        if (!bot.target.isAlive())
                            bot.target =
                                    enemies.stream()
                                            .filter(Husk::isAlive)
                                            .min(
                                                    java.util.Comparator.comparingDouble(
                                                            e -> e.distanceToSqr(bot.actor)))
                                            .orElse(bot.target);
                        bot.step(at);
                        for (int k = 0; k < hits.length; k++) {
                            float v = enemies.get(k).getHealth();
                            if (v < health[k]) {
                                hits[k]++;
                                dealt[k] += health[k] - v;
                            }
                            health[k] = v;
                        }
                    });
        }
        test.runAfterDelay(
                166,
                () -> {
                    double damage = 0;
                    int kills = 0, lethal = 0;
                    for (int i = 0; i < hits.length; i++) {
                        damage += dealt[i] + Math.max(0, health[i] - enemies.get(i).getHealth());
                        if (!enemies.get(i).isAlive()) {
                            kills++;
                            lethal += hits[i];
                        }
                    }
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "AXEROW,%s,%s,%s,%d,%.3f,%.3f,%d,%d%n",
                            boss ? "boss" : "group",
                            row.item(),
                            mode,
                            seed,
                            damage,
                            100 - bot.actor.getHealth(),
                            kills,
                            lethal);
                    bot.actor.server.getPlayerList().remove(bot.actor);
                    test.assertTrue(
                            mode == Arena.Mode.BLOCKS || bot.accepted > 0, "No legal attacks");
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordskilled0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordskilled1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordskilled2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordskilled3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordskilled4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordtimed0(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordtimed1(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordtimed2(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordtimed3(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordtimed4(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordmasher0(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.MASHER, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordmasher1(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.MASHER, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordmasher2(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.MASHER, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordmasher3(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.MASHER, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordmasher4(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.MASHER, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordblocks0(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.BLOCKS, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordblocks1(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.BLOCKS, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordblocks2(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.BLOCKS, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordblocks3(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.BLOCKS, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bossiron_swordblocks4(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.BLOCKS, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeskilled0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeskilled1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeskilled2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeskilled3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeskilled4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axetimed0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axetimed1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axetimed2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axetimed3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axetimed4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axemasher0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axemasher1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axemasher2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axemasher3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axemasher4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeblocks0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeblocks1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeblocks2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeblocks3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axeboss", timeoutTicks = 210)
    public void bosschain_axeblocks4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordskilled0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordskilled1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordskilled2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordskilled3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordskilled4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.SKILLED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordtimed0(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordtimed1(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordtimed2(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordtimed3(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordtimed4(GameTestHelper t) {
        fight(t, new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3), Arena.Mode.TIMED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordmasher0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.MASHER,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordmasher1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.MASHER,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordmasher2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.MASHER,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordmasher3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.MASHER,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordmasher4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.MASHER,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordblocks0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.BLOCKS,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordblocks1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.BLOCKS,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordblocks2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.BLOCKS,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordblocks3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.BLOCKS,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupiron_swordblocks4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                Arena.Mode.BLOCKS,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeskilled0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeskilled1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeskilled2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeskilled3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeskilled4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.SKILLED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axetimed0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axetimed1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axetimed2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axetimed3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axetimed4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.TIMED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axemasher0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axemasher1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axemasher2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axemasher3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axemasher4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.MASHER,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeblocks0(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeblocks1(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeblocks2(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeblocks3(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axegroup", timeoutTicks = 210)
    public void groupchain_axeblocks4(GameTestHelper t) {
        fight(
                t,
                new Arena.Table("slop_weapons:chain_axe", 3.6, 0, 0, 3),
                Arena.Mode.BLOCKS,
                4,
                false);
    }
}
