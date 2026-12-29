package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.field.Grip;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Force fields. The players are moved by the test as their own game would move them, or not at all,
 * as a game that ignores the field.
 */
public final class ForceFieldGameTest implements FabricGameTest {
    /** Walking and sprinting, in blocks a tick. */
    private static final double WALK = 0.2158;

    private static FieldType doom() {
        return FieldTypes.get(SlopBosses.id("doom")).orElseThrow();
    }

    /** A pull of one strength, sideways, with these ways out. */
    private static FieldType field(
            double control, double speed, double radius, FieldType.Escape... escapes) {
        return new FieldType(
                2000,
                List.of(
                        new FieldType.Zone(
                                radius,
                                FieldType.Shape.SPHERE,
                                List.of(new FieldType.Point(0, speed)),
                                0,
                                control,
                                true,
                                Optional.empty(),
                                Optional.empty())),
                List.of(
                        new ExtraCodecs.TagOrElementLocation(
                                ResourceLocation.withDefaultNamespace("player"), false)),
                List.of(escapes),
                Optional.empty());
    }

    private static ForceField place(Scene scene, FieldType type, double x, double y, double z) {
        return ForceFields.start(
                scene.level, scene.spot(x, z).add(0, y, 0), type, null, type.duration());
    }

    private static FieldMotion.Pull pull(Scene scene, ForceField field, Vec3 feet, Grip grip) {
        return FieldMotion.pull(
                scene.level,
                EntityType.PLAYER.getDimensions().makeBoundingBox(feet),
                new FieldMotion.Placed(field.type(), field.center()),
                grip);
    }

    /** A player's own game, its line to the server slow and uneven. */
    private static final class Game {
        final Scene scene;
        final ServerPlayer player;
        final ForceField field;
        final Grip grip = new Grip();
        final ArrayDeque<Vec3> line = new ArrayDeque<>();
        Vec3 at;
        Vec3 walk = Vec3.ZERO;
        int ticks;

        Game(Scene scene, ServerPlayer player, ForceField field) {
            this.scene = scene;
            this.player = player;
            this.field = field;
            at = player.position();
        }

        /** Six ticks late, and only every fifth tick something arrives. */
        void tick() {
            FieldMotion.Pull pull = pull(scene, field, at, grip);
            at = at.add(walk.scale(pull.control())).add(pull.drift());
            if (!pull.holds()) {
                at = new Vec3(at.x, scene.floor.getY() + 1, at.z);
            }
            line.add(at);
            if (++ticks % 5 == 0) {
                while (line.size() > 6) {
                    player.setPos(line.poll());
                }
            }
        }
    }

    private static void fill(Scene scene, BlockPos from, BlockPos to, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            scene.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static double out(Scene scene, Vec3 at) {
        return at.subtract(scene.spot(0, 0)).horizontalDistance();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 100)
    public void strengthZonesAndCover(GameTestHelper helper) {
        Scene scene = new Scene(helper, 60);
        ForceField field = place(scene, doom(), 0, 30, 0);
        Grip grip = new Grip();
        scene.near(pull(scene, field, scene.spot(10, 0), grip).drift().x, -0.141, 0.002, "at 10");
        scene.near(pull(scene, field, scene.spot(20, 0), grip).drift().x, -0.11, 0.001, "at 20");
        scene.near(pull(scene, field, scene.spot(48, 0), grip).drift().x, -0.055, 0.001, "at 48");
        FieldMotion.Pull far = pull(scene, field, scene.spot(20, 0), grip);
        scene.check(far.drift().y == 0 && far.control() == 1 && !grip.held(), "Only a pull");
        scene.check(!pull(scene, field, scene.spot(70, 0), grip).acts(), "Out of reach");

        FieldMotion.Pull grasp = pull(scene, field, scene.spot(6, 0), grip);
        scene.check(grasp.holds() && grip.held(), "The grasp takes the ground");
        scene.check(grasp.drift().y > 0.2 && grasp.drift().z != 0, "Up, in a spiral");
        scene.check(grasp.turn() != 0 && grasp.kills() == null, "The view follows; no death");
        scene.check(pull(scene, field, scene.spot(20, 0), grip).holds(), "And doesn't let go");
        scene.check(!pull(scene, field, scene.spot(70, 0), grip).acts(), "But for the reach");
        scene.check(!grip.held(), "Which ends the hold");
        scene.check(pull(scene, field, field.center(), grip).kills() != null, "The center kills");

        Vec3 behind = scene.spot(20, 0);
        BlockPos wall = BlockPos.containing(scene.spot(17, 0));
        for (int y = 0; y < 12; y++) {
            scene.level.setBlockAndUpdate(wall.above(y), Blocks.STONE.defaultBlockState());
        }
        double open = pull(scene, field, behind, new Grip()).drift().length();
        for (int y = 0; y < 12; y++) {
            scene.level.setBlockAndUpdate(wall.above(y), Blocks.OBSIDIAN.defaultBlockState());
        }
        double covered = pull(scene, field, behind, new Grip()).drift().length();
        for (int y = 0; y < 12; y++) {
            scene.level.setBlockAndUpdate(wall.above(y), Blocks.AIR.defaultBlockState());
        }
        scene.near(covered, open * 0.4, 0.001, "Obsidian covers, stone doesn't");

        Grip one = new Grip();
        FieldMotion.Pull single = pull(scene, field, behind, one);
        scene.near(single.and(single).drift().length(), 0.22, 0.001, "Two add up");
        FieldMotion.Pull sum = single;
        for (int i = 0; i < 10; i++) {
            sum = sum.and(single);
        }
        scene.near(sum.drift().length(), FieldMotion.LIMIT, 0.001, "Up to the limit");
        scene.check(single.and(grasp).holds(), "One that holds, holds");
        field.end();
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 400)
    public void aSlowLineIsNotCorrectedAndIgnoringIsNotEnough(GameTestHelper helper) {
        Scene scene = new Scene(helper, 61);
        ServerPlayer honest = scene.player(10, 0);
        ServerPlayer cheat = scene.player(-10, 0);
        ForceField field = place(scene, doom(), 0, 30, 0);
        Game game = new Game(scene, honest, field);
        game.walk = new Vec3(WALK, 0, 0);
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick < 100) {
                game.tick();
                // Walks away as if nothing pulled.
                cheat.setPos(cheat.position().add(-WALK, 0, 0));
            }
        });
        scene.after(
                100,
                () -> {
                    scene.check(ForceFields.corrections(honest) == 0, "Honest, but corrected");
                    scene.check(out(scene, honest.position()) > 14, "Walking against it works");
                    scene.check(ForceFields.corrections(cheat) > 0, "Ignoring it goes unnoticed");
                    double walked = 10 + WALK * 99;
                    scene.check(
                            out(scene, cheat.position()) < walked - 2.5,
                            "Ignoring it pays: " + out(scene, cheat.position()));
                    field.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 400)
    public void theGraspCarriesBothKindsToTheirDeath(GameTestHelper helper) {
        Scene scene = new Scene(helper, 62);
        ServerPlayer honest = scene.player(5, 0);
        ServerPlayer cheat = scene.player(-5, 0);
        cheat.getInventory().add(new ItemStack(Items.DIAMOND));
        ForceField field = place(scene, doom(), 0, 20, 0);
        Game game = new Game(scene, honest, field);
        helper.onEachTick(() -> {
            if (helper.getTick() < 40) {
                game.tick();
            }
        });
        scene.after(
                39,
                () -> {
                    scene.check(field.holds(honest) && field.holds(cheat), "Both are held");
                    scene.check(ForceFields.keepsAfloat(honest), "Not counted as flying");
                    scene.check(ForceFields.corrections(honest) == 0, "Honest, but corrected");
                    scene.check(honest.getY() > scene.floor.getY() + 6, "It rises");
                });
        scene.after(
                250,
                () -> {
                    scene.check(!cheat.isAlive(), "Standing still in its game doesn't save it");
                    scene.check(!honest.isAlive(), "Nor does a line gone dead");
                    scene.check(!field.holdsAnyone(), "The dead aren't held");
                    field.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 200)
    public void aPearlFreesAndAChorusFruitDoesNot(GameTestHelper helper) {
        Scene scene = new Scene(helper, 63);
        ServerPlayer player = scene.player(5, 0);
        // A chorus fruit looks downward for ground; without this it finds it far below the arena.
        BlockPos under = scene.floor.offset(5, -1, 0);
        fill(scene, under.offset(-9, -12, -9), under.offset(9, 0, 9), Blocks.BEDROCK);
        ForceField field = place(scene, doom(), 0, 30, 0);
        scene.after(
                5,
                () -> {
                    scene.check(field.holds(player), "Held");
                    new ItemStack(Items.CHORUS_FRUIT).finishUsingItem(scene.level, player);
                });
        scene.after(
                8,
                () -> {
                    scene.check(
                            field.holds(player),
                            "A chorus fruit freed them "
                                    + player.position()
                                    + player.isAlive()
                                    + player.getHealth()
                                    + field.isActive());
                    ThrownEnderpearl pearl = new ThrownEnderpearl(scene.level, player);
                    pearl.setPos(scene.spot(20, 0).add(0, 0.5, 0));
                    pearl.setDeltaMovement(0, -1, 0);
                    scene.level.addFreshEntity(pearl);
                });
        scene.after(
                12,
                () -> {
                    scene.check(out(scene, player.position()) > 18, "The pearl took them out");
                    scene.check(!field.holds(player), "And frees them");
                    scene.check(!player.hasEffect(MobEffects.SLOW_FALLING), "No gift with it");
                    // Back in while still free: only pulled. Later taken again.
                    scene.move(player, scene.spot(5, 0));
                });
        scene.after(20, () -> scene.check(!field.holds(player), "Still free"));
        scene.after(
                70,
                () -> {
                    scene.check(field.holds(player), "Taken again once that is over");
                    player.setOnGround(false);
                    field.end();
                    scene.check(!ForceFields.holds(player), "The end frees them");
                    scene.check(
                            player.hasEffect(MobEffects.SLOW_FALLING), "And lets them float down");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 200)
    public void eachOtherWayToGetFree(GameTestHelper helper) {
        Scene scene = new Scene(helper, 64);
        ServerPlayer player = scene.player(3, 0);
        Boss boss = scene.still("placeholder", 0, 12);
        ForceField dash =
                place(scene, field(0, 0.01, 6, escape(FieldType.Way.DASH, 100, 0)), 0, 0, 0);
        scene.after(
                5,
                () -> {
                    scene.check(dash.holds(player), "Held");
                    CombatSignals.ROLL
                            .invoker()
                            .onRoll(player, player.position(), new Vec3(1, 0, 0));
                    scene.check(!dash.holds(player), "A roll frees");
                    dash.end();
                });
        ForceField[] next = new ForceField[1];
        scene.after(
                8,
                () ->
                        next[0] =
                                place(
                                        scene,
                                        field(0, 0.01, 6, escape(FieldType.Way.TIME, 100, 20)),
                                        0,
                                        0,
                                        0));
        scene.after(20, () -> scene.check(next[0].holds(player), "Not yet"));
        scene.after(
                40,
                () -> {
                    scene.check(!next[0].holds(player), "Time frees");
                    next[0].end();
                    next[0] =
                            ForceFields.start(
                                    scene.level,
                                    scene.spot(0, 0),
                                    field(0, 0.01, 6, escape(FieldType.Way.DAMAGE, 100, 30)),
                                    boss,
                                    2000);
                });
        scene.after(
                Scene.ARRIVED + 5,
                () -> {
                    scene.hit(boss, player, 20);
                });
        scene.after(
                Scene.ARRIVED + 8,
                () -> {
                    scene.check(next[0].holds(player), "Not enough damage");
                    scene.hit(boss, player, 20);
                });
        scene.after(
                Scene.ARRIVED + 11,
                () -> {
                    scene.check(!next[0].holds(player), "Damage to its owner frees");
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + 14,
                () -> {
                    scene.check(!next[0].isActive(), "It goes with its owner");
                    scene.end();
                });
    }

    private static FieldType.Escape escape(FieldType.Way way, int free, double needs) {
        return new FieldType.Escape(way, free, needs);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 200)
    public void whatLeavesInTheMiddleAndWhatIsSpared(GameTestHelper helper) {
        Scene scene = new Scene(helper, 65);
        ServerPlayer leaver = scene.player(5, 0);
        ServerPlayer creative = scene.player(-5, 0);
        creative.setGameMode(GameType.CREATIVE);
        ServerPlayer watcher = scene.player(0, 5);
        watcher.setGameMode(GameType.SPECTATOR);
        ServerPlayer rider = scene.player(20, 0);
        Boat boat = new Boat(scene.level, rider.getX(), rider.getY(), rider.getZ());
        scene.level.addFreshEntity(boat);
        rider.startRiding(boat, true);
        Zombie zombie = EntityType.ZOMBIE.create(scene.level);
        zombie.setPos(scene.spot(0, -5));
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        scene.level.addFreshEntity(zombie);
        ForceField field = place(scene, doom(), 0, 30, 0);
        ForceField[] brief = new ForceField[1];
        scene.after(
                10,
                () -> {
                    scene.check(field.holds(leaver), "Held");
                    scene.check(
                            !field.holds(creative) && !field.holds(watcher), "These are spared");
                    scene.check(!rider.isPassenger(), "Thrown off the boat");
                    scene.near(
                            zombie.getY(),
                            scene.floor.getY() + 1,
                            0.1,
                            "Not on the list, not moved");
                    leaver.setPos(leaver.position().add(0, 8, 0));
                });
        scene.after(
                12,
                () -> {
                    leaver.setOnGround(false);
                    scene.leave(leaver);
                    scene.check(
                            leaver.hasEffect(MobEffects.SLOW_FALLING),
                            "Floats down on coming back");
                    brief[0] = ForceFields.start(scene.level, scene.spot(20, 20), doom(), null, 5);
                });
        scene.after(
                25,
                () -> {
                    scene.check(!brief[0].isActive(), "Its time is up");
                    zombie.discard();
                    boat.discard();
                    field.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 200)
    public void twoFieldsDeathElytraAndAim(GameTestHelper helper) {
        Scene scene = new Scene(helper, 67);
        ServerPlayer player = scene.player(3, 0);
        ServerPlayer flier = scene.player(-3, 0);
        flier.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        flier.startFallFlying();
        ForceField chorus =
                place(
                        scene,
                        field(0, 0.01, 6, escape(FieldType.Way.CHORUS_FRUIT, 100, 0)),
                        0,
                        0,
                        0);
        ForceField none = place(scene, field(0, 0.02, 6), 0, 0, 0);
        scene.after(
                5,
                () -> {
                    scene.check(chorus.holds(player) && none.holds(player), "Both hold");
                    scene.check(!flier.isFallFlying(), "No gliding without ground");
                    ForceFields.chorus(player);
                    scene.check(!chorus.holds(player), "This one lets go of a chorus fruit");
                    scene.check(none.holds(player), "This one doesn't");
                    ThrownEnderpearl pearl = new ThrownEnderpearl(scene.level, player);
                    pearl.setDeltaMovement(0, 1, 0);
                    scene.level.addFreshEntity(pearl);
                    scene.check(
                            pearl.getDeltaMovement().x > 0.015,
                            "The field's share of the throw is taken back out");
                    pearl.discard();
                    player.kill();
                });
        scene.after(
                8,
                () -> {
                    scene.check(!ForceFields.holds(player), "Death ends it");
                    chorus.end();
                    none.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fields", timeoutTicks = 200)
    public void mobsOnTheListAreMovedByTheServer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 66);
        FieldType players = field(1, 0.1, 16);
        FieldType zombies =
                new FieldType(
                        200,
                        players.zones(),
                        List.of(
                                new ExtraCodecs.TagOrElementLocation(
                                        ResourceLocation.withDefaultNamespace("undead"), true)),
                        List.of(),
                        Optional.empty());
        Zombie zombie = EntityType.ZOMBIE.create(scene.level);
        zombie.setPos(scene.spot(10, 0));
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        scene.level.addFreshEntity(zombie);
        ForceField field = place(scene, zombies, 0, 0, 0);
        scene.after(
                21,
                () -> {
                    scene.near(out(scene, zombie.position()), 8, 0.3, "Pulled a tenth a tick");
                    zombie.discard();
                    field.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFileWithAMistakeIsLeftOutWhole(GameTestHelper helper) {
        // Its swirl is out of range, which would have been read as none.
        helper.assertTrue(
                FieldTypes.get(ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "broken"))
                        .isEmpty(),
                "A force field was read in part");
        helper.succeed();
    }
}
