package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.HolePhase;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Celophane's Doom. All times are counted in ticks. */
public class DoomGameTest implements FabricGameTest {
    /** She starts, her hands reach their places and the hole is open. */
    private static final int OPEN = Scene.ARRIVED + 60;

    /** One second of warning, two of pause, no beam. */
    private static final DoomSettings QUICK = new DoomSettings(5, 2.0 / 3, 1, 2, 30, 24, 0);

    /** On the floor, and no more than a step from the column under the hole. */
    private static boolean underTheHole(AABB floor, Vec3 hole, Entity entity) {
        return floor.intersects(entity.getBoundingBox())
                && Math.hypot(entity.getX() - hole.x, entity.getZ() - hole.z) < 1.5;
    }

    private static DoomFight fight(Boss boss) {
        return ((CelophaneFight) boss.behavior()).doom();
    }

    private static Boss celophane(Scene scene, DoomSettings settings) {
        Boss boss = scene.still("celophane", 0, -12);
        fight(boss).setSettings(settings);
        // Lightning has tests of its own, and would strike the players these ones count on.
        ((CelophaneFight) boss.behavior())
                .lightning()
                .setSettings(new LightningSettings(0.8, 2.5, 9, 0, 3, 1, 6, 0.6, 1));
        return boss;
    }

    /** Whose arrows count, and whom nothing pulls. */
    private static ServerPlayer archer(Scene scene) {
        ServerPlayer player = scene.player(-20, -20);
        player.setGameMode(GameType.CREATIVE);
        return player;
    }

    private static void start(Scene scene, Boss boss) {
        scene.after(
                Scene.ARRIVED, () -> scene.check(fight(boss).start(boss), "Doom doesn't start"));
    }

    /** An arrow from just before one of her hands. */
    private static void shoot(Scene scene, ServerPlayer player, Boss boss, String part) {
        BossPart box = boss.part(part);
        Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
        Vec3 from = box.position().add(0, box.getBbHeight() / 2, 0).add(front.scale(5));
        Arrow arrow =
                new Arrow(scene.level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        arrow.setOwner(player);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.shoot(-front.x, -front.y, -front.z, 2, 0);
        boss.invulnerableTime = 0;
        scene.level.addFreshEntity(arrow);
    }

    /** No settings overlay. A normal cast still has its warning, column and constant size. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 1100)
    public void herOwnHandsStillHoldTheOriginalDoom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 230);
        archer(scene);
        Boss boss = scene.still("celophane", 0, -12);
        DoomFight doom = fight(boss);
        start(scene, boss);
        scene.after(
                OPEN - 5,
                () -> {
                    scene.check(doom.state() == DoomFight.State.WARNING, "Warning cut short");
                    scene.check(
                            boss.animation().equals("doom_start"), "She didn't raise her hands");
                    scene.check(
                            boss.hiddenBones().contains("doom_star"), "The star is still there");
                    scene.check(doom.field() == null && doom.hole() == null, "Opened early");
                });
        scene.after(
                OPEN + 5,
                () -> {
                    scene.check(
                            doom.state() == DoomFight.State.CASTING,
                            "Not open after three seconds");
                    scene.check(
                            doom.field()
                                    .type()
                                    .equals(FieldTypes.get(SlopBosses.id("doom")).orElseThrow()),
                            "The column changed");
                    scene.near(doom.hole().getY() - boss.getY(), 30, 0.6, "Height");
                    scene.check(boss.loop().equals("doom"), "Wrong pose");
                });
        scene.after(
                OPEN + 85,
                () -> {
                    BlackHole hole = doom.hole();
                    scene.check(
                            hole.phase(0).equals(HolePhase.at(hole.look(), 85, -1)),
                            "Hole still growing");
                    for (int i = 0; i < 5; i++) {
                        doom.strike(boss, 1);
                    }
                    scene.check(doom.isDown(1), "Five hits");
                    scene.check(
                            hole.phase(0).sphere() == 1 && hole.phase(0).glow() == 1,
                            "Flicker or shrink");
                });
        scene.after(
                OPEN + 905,
                () -> {
                    scene.check(
                            doom.state() == DoomFight.State.CASTING,
                            "The bell ended ordinary Doom");
                    scene.check(doom.hole().phase(0).sphere() == 1, "Size changed");
                    scene.near(doom.field().strength(), 2.0 / 3, 1.0E-6, "Pull");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 500)
    public void fiveHitsBringEachHandDownAndBothEndIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 220);
        ServerPlayer player = archer(scene);
        Boss boss = celophane(scene, QUICK);
        DoomFight doom = fight(boss);
        ForceField[] field = new ForceField[1];
        BlackHole[] hole = new BlackHole[1];
        start(scene, boss);
        // Not before the hole is open.
        scene.after(Scene.ARRIVED + 5, () -> doom.strike(boss, 0));
        scene.after(
                OPEN,
                () -> {
                    scene.check(doom.state() == DoomFight.State.CASTING, "Not casting");
                    scene.check(doom.hits(0) == 0, "A hit before the hole counted");
                    scene.check(boss.loop().equals("doom"), "Clip: " + boss.loop());
                    field[0] = doom.field();
                    hole[0] = doom.hole();
                    scene.check(field[0].strength() == 1, "Full strength");
                    scene.check(boss.part("hand_left").getY() > boss.getY() + 30, "Not raised");
                    float before = boss.getHealth();
                    boss.invulnerableTime = 0;
                    player.attack(boss.part("hand_left"));
                    scene.check(boss.getHealth() < before, "The blade didn't land");
                    scene.check(doom.hits(0) == 0, "A blade counts");
                    // One shot of three arrows.
                    for (int i = 0; i < 3; i++) {
                        shoot(scene, player, boss, "hand_left");
                    }
                });
        scene.after(
                OPEN + 10,
                () -> {
                    scene.check(doom.hits(0) == 1, "Three arrows of a shot: " + doom.hits(0));
                    scene.check(doom.hits(1) == 0, "The other hand");
                    scene.check(boss.hiddenBones().contains("extra_hurt1_left"), "No cracks");
                    Vec3 at = boss.part("hand_left").position().add(0, 3, 0);
                    Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
                    Snowball ball = new Snowball(scene.level, player);
                    ball.setPos(at.add(front.scale(4)));
                    ball.shoot(-front.x, 0, -front.z, 2, 0);
                    scene.level.addFreshEntity(ball);
                });
        for (int i = 0; i < 2; i++) {
            scene.after(OPEN + 20 + i * 10, () -> shoot(scene, player, boss, "hand_left"));
        }
        scene.after(
                OPEN + 45,
                () -> {
                    scene.check(doom.hits(0) == 4 && !doom.isDown(0), "Four: " + doom.hits(0));
                    shoot(scene, player, boss, "hand_left");
                });
        scene.after(
                OPEN + 75,
                () -> {
                    scene.check(doom.isDown(0) && !doom.isDown(1), "Left is down at five");
                    scene.check(doom.state() == DoomFight.State.CASTING, "The right goes on");
                    scene.near(field[0].strength(), 2.0 / 3, 1.0E-6, "A third weaker");
                    scene.check(hole[0].look().uneven() > 0, "The disk turns evenly");
                    scene.check(boss.loop().equals("doom_limp_left"), "Clip: " + boss.loop());
                    scene.check(boss.part("hand_left").getY() < boss.getY() + 25, "Still raised");
                });
        for (int i = 0; i < 5; i++) {
            scene.after(OPEN + 80 + i * 10, () -> shoot(scene, player, boss, "hand_right"));
        }
        scene.after(
                OPEN + 135,
                () -> {
                    scene.check(doom.state() == DoomFight.State.IDLE, "Doom goes on");
                    scene.check(!field[0].isActive(), "The pull goes on");
                    scene.check(hole[0].isRemoved() || hole[0].isCollapsing(), "The hole stays");
                    scene.check(boss.isWeak(), "Not weak");
                    scene.check(boss.loop().equals("bowed"), "Clip: " + boss.loop());
                    scene.check(boss.hiddenBones().contains("hand_left_skin"), "Hand mended");
                });
        scene.after(
                OPEN + 135 + 140,
                () -> {
                    scene.check(!boss.isWeak(), "Still weak");
                    scene.check(!boss.hiddenBones().contains("hand_left_skin"), "Not mended");
                    scene.check(boss.loop().isEmpty(), "Clip: " + boss.loop());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 400)
    public void aRestartKeepsOneHandDown(GameTestHelper helper) {
        Scene scene = new Scene(helper, 221);
        archer(scene);
        Boss boss = celophane(scene, QUICK);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        ForceField[] field = new ForceField[1];
        start(scene, boss);
        scene.after(
                OPEN,
                () -> {
                    for (int i = 0; i < 5; i++) {
                        fight(boss).strike(boss, 0);
                    }
                    fight(boss).strike(boss, 1);
                    fight(boss).strike(boss, 1);
                });
        scene.after(
                OPEN + 25,
                () -> {
                    field[0] = fight(boss).field();
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                OPEN + 28,
                () -> {
                    scene.check(!field[0].isActive(), "The pull outlives her");
                    Boss loaded = Bosses.type("celophane").create(scene.level);
                    loaded.load(saved);
                    loaded.setNoAi(true);
                    fight(loaded).setSettings(QUICK);
                    scene.level.addFreshEntity(loaded);
                    scene.keep(loaded);
                    back[0] = loaded;
                });
        scene.after(
                OPEN + 32,
                () ->
                        scene.check(
                                fight(back[0]).state() == DoomFight.State.WARNING,
                                "No new warning"));
        scene.after(
                OPEN + 90,
                () -> {
                    DoomFight doom = fight(back[0]);
                    scene.check(doom.state() == DoomFight.State.CASTING, "Not casting again");
                    scene.check(doom.isDown(0) && doom.hits(1) == 2, "Hands forgotten");
                    scene.near(doom.field().strength(), 2.0 / 3, 1.0E-6, "Strength");
                    scene.check(back[0].loop().equals("doom_limp_left"), "Clip");
                    scene.check(back[0].hiddenBones().contains("hand_left_skin"), "Bones");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 500)
    public void itEndsWithHerAndWithTheFight(GameTestHelper helper) {
        Scene scene = new Scene(helper, 222);
        ServerPlayer player = archer(scene);
        Boss boss = celophane(scene, QUICK);
        DoomFight doom = fight(boss);
        ForceField[] field = new ForceField[1];
        BlackHole[] hole = new BlackHole[1];
        Runnable take =
                () -> {
                    field[0] = doom.field();
                    hole[0] = doom.hole();
                    scene.check(field[0] != null && field[0].isActive(), "No pull");
                };
        Runnable gone =
                () -> {
                    scene.check(doom.state() == DoomFight.State.IDLE, "Doom goes on");
                    scene.check(!field[0].isActive(), "The pull goes on");
                    scene.check(hole[0].isRemoved() || hole[0].isCollapsing(), "The hole stays");
                };
        start(scene, boss);
        // Everyone leaves: she gives up.
        scene.after(
                OPEN,
                () -> {
                    take.run();
                    boss.giveUp();
                    gone.run();
                    scene.check(boss.hiddenBones().isEmpty(), "Bones: " + boss.hiddenBones());
                    scene.check(doom.start(boss), "Doesn't start again");
                });
        scene.after(
                OPEN + 60,
                () -> {
                    take.run();
                    for (int i = 0; i < 5; i++) {
                        doom.strike(boss, 1);
                    }
                    scene.check(doom.isDown(1) && !doom.isDown(0), "The right alone");
                    scene.check(boss.loop().equals("doom_limp_right"), "Clip: " + boss.loop());
                    scene.hit(boss, player, 1_000_000);
                    scene.check(boss.isDeadOrDying(), "Not defeated");
                    gone.run();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 600)
    public void itStartsAtThirtyPercentAndComesAgain(GameTestHelper helper) {
        Scene scene = new Scene(helper, 223);
        ServerPlayer player = archer(scene);
        player.setGameMode(GameType.SURVIVAL);
        Boss boss = celophane(scene, QUICK);
        DoomFight doom = fight(boss);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 1);
                    boss.setHealth(boss.getMaxHealth() * 0.4F);
                });
        scene.after(
                Scene.ARRIVED + 80,
                () -> {
                    scene.check(doom.state() == DoomFight.State.IDLE, "Doom above 30 %");
                    boss.setHealth(boss.getMaxHealth() * 0.29F);
                });
        scene.after(
                Scene.ARRIVED + 140,
                () -> scene.check(doom.state() == DoomFight.State.IDLE, "Over her cry"));
        scene.after(
                Scene.ARRIVED + 210,
                () -> {
                    scene.check(doom.state() == DoomFight.State.CASTING, "No Doom at 30 %");
                    // The pull has had its part; no death here.
                    player.setGameMode(GameType.CREATIVE);
                    for (int side = 0; side < 2; side++) {
                        for (int i = 0; i < 5; i++) {
                            doom.strike(boss, side);
                        }
                    }
                });
        // The weak state, then the pause.
        scene.after(
                Scene.ARRIVED + 210 + 130,
                () -> scene.check(doom.state() == DoomFight.State.IDLE, "No pause"));
        scene.after(
                Scene.ARRIVED + 210 + 200,
                () -> {
                    scene.check(doom.state() != DoomFight.State.IDLE, "It doesn't come again");
                    scene.check(!doom.isDown(0) && !doom.isDown(1), "Hands not whole");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 500)
    public void theCenterKillsAndWhatTheyCarriedFalls(GameTestHelper helper) {
        Scene scene = new Scene(helper, 224);
        ServerPlayer player = scene.player(-20, -20);
        player.setGameMode(GameType.CREATIVE);
        Boss boss = celophane(scene, QUICK);
        DoomFight doom = fight(boss);
        String[] message = new String[1];
        Vec3[] under = new Vec3[1];
        start(scene, boss);
        scene.after(
                OPEN,
                () -> {
                    player.setGameMode(GameType.SURVIVAL);
                    player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
                    player.giveExperienceLevels(10);
                    // Single things, so that the game throws each its own way.
                    for (int i = 0; i < 20; i++) {
                        player.getInventory().add(new ItemStack(Items.WOODEN_SWORD));
                    }
                    under[0] = doom.field().center();
                    // Off the very middle, as someone pulled in from one side is.
                    scene.move(player, under[0].add(2, 0, 0));
                });
        scene.after(
                OPEN + 5,
                () -> {
                    scene.check(!player.isAlive(), "Alive in the center");
                    message[0] =
                            ((TranslatableContents)
                                            player.getLastDamageSource()
                                                    .getLocalizedDeathMessage(player)
                                                    .getContents())
                                    .getKey();
                    scene.check(
                            message[0].equals("death.attack.slop_bosses.doom.no_bow"),
                            "Message: " + message[0]);
                });
        scene.after(
                OPEN + 120,
                () -> {
                    AABB floor = new AABB(scene.floor).inflate(24, 3, 24);
                    // All that could have been thrown, also off the floor and down to the ground.
                    AABB anywhere = new AABB(scene.floor).inflate(64, 128, 64);
                    List<ItemEntity> items =
                            scene.level.getEntitiesOfClass(ItemEntity.class, anywhere);
                    String where =
                            items.stream()
                                            .map(i -> i.getItem().getItem() + " " + i.position())
                                            .collect(Collectors.joining(", "))
                                    + " with the hole at "
                                    + under[0];
                    scene.check(
                            items.stream().anyMatch(i -> i.getItem().is(Items.DIAMOND)),
                            "The diamonds aren't on the ground: " + where);
                    scene.check(
                            items.stream().filter(i -> i.getItem().is(Items.WOODEN_SWORD)).count()
                                    == 20,
                            "Not every sword is there: " + where);
                    scene.check(
                            items.stream().allMatch(i -> underTheHole(floor, under[0], i)),
                            "Not everything lies under the hole: " + where);
                    List<ExperienceOrb> orbs =
                            scene.level.getEntitiesOfClass(ExperienceOrb.class, anywhere);
                    scene.check(
                            !orbs.isEmpty()
                                    && orbs.stream()
                                            .allMatch(o -> underTheHole(floor, under[0], o)),
                            "The experience isn't under the hole: "
                                    + orbs.stream().map(o -> o.position().toString()).toList());
                    scene.level
                            .getEntitiesOfClass(ExperienceOrb.class, floor)
                            .forEach(ExperienceOrb::discard);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 300)
    public void onlyAPearlBreaksTheGrasp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 225);
        ServerPlayer player = scene.player(-20, -20);
        player.setGameMode(GameType.CREATIVE);
        Boss boss = celophane(scene, QUICK);
        DoomFight doom = fight(boss);
        start(scene, boss);
        scene.after(
                OPEN,
                () -> {
                    player.setGameMode(GameType.SURVIVAL);
                    Vec3 center = doom.field().center();
                    scene.move(player, new Vec3(center.x + 6, scene.floor.getY() + 1, center.z));
                });
        scene.after(
                OPEN + 3,
                () -> {
                    ForceField field = doom.field();
                    scene.check(field.holds(player), "Not grasped");
                    player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 100));
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
                    // A wind charge or an explosion.
                    ForceFields.thrown(player);
                });
        scene.after(
                OPEN + 8,
                () -> {
                    scene.check(doom.field().holds(player), "Freed without a pearl");
                    ForceFields.pearl(player);
                    scene.check(!doom.field().holds(player), "A pearl doesn't free");
                    player.setGameMode(GameType.CREATIVE);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 200)
    public void theHoleHangsOverGround(GameTestHelper helper) {
        Scene scene = new Scene(helper, 226);
        archer(scene);
        // So far ahead of her is past the floor's edge.
        Boss boss = celophane(scene, new DoomSettings(5, 0.5, 1, 2, 30, 44, 0));
        start(scene, boss);
        scene.after(
                OPEN,
                () -> {
                    Vec3 center = fight(boss).field().center();
                    BlockPos under = BlockPos.containing(center.x, scene.floor.getY(), center.z);
                    scene.check(
                            scene.level.getBlockState(under).is(Blocks.BEDROCK),
                            "Over the void: " + center);
                    scene.near(center.y - under.getY() - 1, 30, 0.001, "Height");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "doom", timeoutTicks = 300)
    public void theBeamSparesTheGraspAndEndsWithDoom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 227);
        ServerPlayer player = scene.player(-20, -20);
        player.setGameMode(GameType.CREATIVE);
        // A beam every ten minutes: only the ones fired here.
        Boss boss = celophane(scene, new DoomSettings(5, 0.5, 1, 2, 30, 24, 600));
        DoomFight doom = fight(boss);
        start(scene, boss);
        scene.after(
                OPEN,
                () -> {
                    player.setGameMode(GameType.SURVIVAL);
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    Vec3 center = doom.field().center();
                    scene.move(player, new Vec3(center.x + 6, scene.floor.getY() + 1, center.z));
                });
        scene.after(
                OPEN + 3,
                () -> {
                    scene.check(doom.field().holds(player), "Not grasped");
                    scene.check(!doom.fire(boss), "Aimed at someone in the grasp");
                    ForceFields.pearl(player);
                    scene.move(player, scene.spot(-20, -20));
                });
        scene.after(
                OPEN + 6,
                () -> {
                    scene.check(doom.fire(boss), "No beam");
                    BeamHandle beam = doom.beam();
                    scene.check(boss.animation().equals("doom_beam_charge"), boss.animation());
                    for (int i = 0; i < 5; i++) {
                        doom.strike(boss, 0);
                        doom.strike(boss, 1);
                    }
                    scene.check(beam.over(), "The beam goes on without her hands");
                    player.setGameMode(GameType.CREATIVE);
                    scene.end();
                });
    }
}
