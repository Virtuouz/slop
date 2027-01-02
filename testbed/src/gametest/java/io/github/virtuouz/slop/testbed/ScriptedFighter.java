package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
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
final class ScriptedFighter {
    enum Mode {
        SKILLED,
        TIMED,
        MASHER,
        BLOCKS
    }

    record Table(String item, double reach, int direction, int ability, int every) {}

    private final ServerPlayer actor;

    enum Arena {
        SINGLE,
        PAIR,
        GROUP,
        BOSS
    }

    private Mob target;
    private final java.util.List<Mob> targets = new java.util.ArrayList<>();
    private final boolean staff;
    private final Mode mode;
    private final Table table;
    private final Random random;
    private int next, attempts, accepted, sequence;
    private double lastStart = Double.NEGATIVE_INFINITY;

    private ScriptedFighter(GameTestHelper test, Table table, Mode mode, int seed, Arena arena) {
        this(test, table, mode, seed, arena, null, false, null);
    }

    private ScriptedFighter(
            GameTestHelper test,
            Table table,
            Mode mode,
            int seed,
            Arena arena,
            ItemStack equipment,
            boolean paired,
            Mob opponent) {
        this.table = table;
        this.mode = mode;
        random = new Random(seed);
        next = 25 + random.nextInt(10);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(table.item));
        test.assertTrue(item != Items.AIR, "Missing test weapon " + table.item);
        staff = item == io.github.virtuouz.slop.magic.impl.MagicItems.FORCE_STAFF;
        actor =
                SwingEffectGameTest.player(
                        test, equipment == null ? new ItemStack(item) : equipment);
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        actor.setHealth(100);
        actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        if (mode == Mode.BLOCKS)
            actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        else if (arena == Arena.PAIR) actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item));
        else if (paired) actor.setItemSlot(EquipmentSlot.OFFHAND, equipment.copy());
        if (opponent != null) {
            target = opponent;
            return;
        }
        // Random affixes can regenerate above the baseline or displace a stationary fighter.
        for (int i = 0; i < (arena == Arena.GROUP ? 3 : 1); i++) {
            Mob mob =
                    arena == Arena.BOSS
                            ? EntityType.WARDEN.create(test.getLevel())
                            : EntityType.HUSK.create(test.getLevel());
            mob.moveTo(
                    test.absoluteVec(new Vec3(3.5 + (i == 0 ? 0 : i == 1 ? -.72 : .72), 2, 3.5)));
            mob.setNoAi(true);
            AffixedMobs.assign(mob, Tier.NONE, java.util.List.of(), false);
            test.getLevel().addFreshEntity(mob);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(15);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.setHealth(500);
            targets.add(mob);
        }
        target = targets.getFirst();
    }

    private boolean input(Kind kind, int direction, int slot) {
        if (staff)
            return switch (kind) {
                case PRESS -> Casting.attack(actor);
                case ABILITY -> Casting.skill(actor, 8 + slot);
                default -> false;
            };
        var message = new InputMessage(++sequence, kind, direction, slot);
        // Buffered pole attacks retain the receipt of the command being dispatched.
        if (table.item.equals("slop_weapons:great_hammer")
                || table.item.equals("slop_weapons:scythe")) return Inbox.read(actor, message);
        return PlayerMoves.input(actor, message);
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
            for (Mob foe : targets.isEmpty() ? java.util.List.of(target) : targets) {
                if (foe.position().subtract(actor.position()).horizontalDistance() <= 2.65)
                    actor.hurt(foe.damageSources().mobAttack(foe), 5);
            }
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

    ServerPlayer actor() {
        return actor;
    }

    Mob target() {
        return target;
    }

    static ScriptedFighter fight(GameTestHelper test, Table table, Mode mode, int seed) {
        return fight(test, table, mode, seed, Arena.SINGLE);
    }

    static ScriptedFighter fight(
            GameTestHelper test, Table table, Mode mode, int seed, Arena arena) {
        var bot = new ScriptedFighter(test, table, mode, seed, arena);
        if (arena == Arena.GROUP
                && mode == Mode.SKILLED
                && table.item.equals("slop_weapons:scythe")) {
            test.runAfterDelay(4, () -> bot.input(Kind.ABILITY, 0, 1));
            test.runAfterDelay(
                    8,
                    () ->
                            test.assertTrue(
                                    io.github.virtuouz.slop.combat.ScytheGrip.wide(
                                            bot.actor.getMainHandItem()),
                                    "Group fighter did not switch to wide stance"));
        }
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(5 + tick, () -> bot.step(at));
        }
        test.runAfterDelay(
                166,
                () -> {
                    float dealt = 0;
                    for (Mob mob : bot.targets) dealt += 500 - mob.getHealth();
                    test.assertTrue(
                            dealt >= 0 && (mode != Mode.BLOCKS || dealt == 0),
                            "Uncontrolled target health");
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "FIGHT,%s,%s,%d,%d,%d,%.3f,%.3f%n",
                            table.item + (arena == Arena.SINGLE ? "" : "/" + arena),
                            mode,
                            seed,
                            bot.attempts,
                            bot.accepted,
                            dealt,
                            100 - bot.actor.getHealth());
                    Leaving.leave(bot.actor);
                    test.assertTrue(
                            mode == Mode.BLOCKS ? bot.attempts == 0 : bot.accepted > 0,
                            "Input policy failed");
                    test.succeed();
                });
        return bot;
    }

    /** Run the same input and warning policy in a supplied arena, recording health transitions. */
    static void arena(
            GameTestHelper test,
            Table table,
            Mode mode,
            int seed,
            ItemStack equipment,
            boolean paired,
            java.util.List<Mob> enemies,
            String label) {
        var bot =
                new ScriptedFighter(
                        test,
                        table,
                        mode,
                        seed,
                        Arena.SINGLE,
                        equipment,
                        paired,
                        enemies.getFirst());
        class Score {
            final double[] health = enemies.stream().mapToDouble(Mob::getHealth).toArray();
            double damage;
            int hits;

            void sample() {
                for (int i = 0; i < health.length; i++) {
                    double now = enemies.get(i).getHealth();
                    if (health[i] > now) {
                        damage += health[i] - now;
                        hits++;
                    }
                    health[i] = now;
                }
            }
        }
        var score = new Score();
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(
                    5 + tick,
                    () -> {
                        score.sample();
                        enemies.stream()
                                .filter(Mob::isAlive)
                                .min(
                                        java.util.Comparator.comparingDouble(
                                                m -> m.distanceToSqr(bot.actor)))
                                .ifPresent(m -> {
                                    bot.target = m;
                                    bot.step(at);
                                });
                    });
        }
        test.runAfterDelay(
                166,
                () -> {
                    score.sample();
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "ARENA,%s,%s,%d,%d,%d,%.3f,%.3f,%d%n",
                            label,
                            mode,
                            seed,
                            bot.attempts,
                            bot.accepted,
                            score.damage,
                            100 - bot.actor.getHealth(),
                            score.hits);
                    Leaving.leave(bot.actor);
                    enemies.forEach(Mob::discard);
                    test.assertTrue(
                            mode == Mode.BLOCKS
                                    ? bot.attempts == 0 && score.damage == 0
                                    : bot.accepted > 0,
                            "Input policy failed");
                    test.succeed();
                });
    }
}
