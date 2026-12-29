package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Swords, arrows and potions on every hitbox of the large bosses. */
public final class HitboxGameTest implements FabricGameTest {
    private static final int SHOT_TICKS = 10;

    /** Its own box, then its parts, in the order of its kind. */
    private static List<Entity> boxes(Boss boss) {
        List<Entity> boxes = new ArrayList<>();
        boxes.add(boss);
        boxes.addAll(boss.parts());
        return boxes;
    }

    private static void everyBoxFound(Scene scene, Boss boss) {
        for (Entity box : boxes(boss)) {
            AABB middle = AABB.ofSize(box.getBoundingBox().getCenter(), 0.5, 0.5, 0.5);
            List<Entity> found = scene.level.getEntities((Entity) null, middle, e -> true);
            scene.check(found.contains(box), "Nothing finds " + box + " at " + middle);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void blowsOnEveryBoxHurtTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 20);
        ServerPlayer player = scene.player(0, 20);
        player.setItemSlot(
                net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                new ItemStack(Items.NETHERITE_SWORD));
        Boss boss = scene.still("celophane", 0, 0);
        scene.after(
                10,
                () -> {
                    scene.check(!boss.parts().isEmpty(), "Hands missing during arrival");
                    for (Entity box : boxes(boss)) {
                        scene.check(!EnemyHitboxes.canLock(box), "Lock during arrival on " + box);
                    }
                });
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(boss.parts().size() == 4, "Parts: " + boss.parts());
                    boss.parts()
                            .forEach(part ->
                                    scene.check(
                                            part.isPickable() && EnemyHitboxes.is(part),
                                            "Can be aimed at"));
                    everyBoxFound(scene, boss);
                    BossPart hand = boss.part("hand_left");
                    hand.setInvulnerable(true);
                    scene.check(!EnemyHitboxes.canLock(hand), "Invulnerable hand");
                    scene.check(EnemyHitboxes.canLock(boss.part("hand_right")), "Other hand");
                    hand.setInvulnerable(false);
                    for (Entity box : boxes(boss)) {
                        scene.check(EnemyHitboxes.canLock(box), "Lock unavailable on " + box);
                        float before = boss.getHealth();
                        boss.invulnerableTime = 0;
                        scene.move(player, box.position().add(0, 0, box.getBbWidth() / 2 + 1));
                        player.attack(box);
                        scene.check(boss.getHealth() < before, "No harm through " + box);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void arrowsOnEveryBoxHurtTheBoss(GameTestHelper helper) {
        shootEveryBox(new Scene(helper, 21), "celophane", 5);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theTailAndHeadAreHitboxesToo(GameTestHelper helper) {
        shootEveryBox(new Scene(helper, 22), "ondine", 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aKneelingBossIsNoHigherThanItLooks(GameTestHelper helper) {
        Scene scene = new Scene(helper, 25);
        ServerPlayer player = scene.player(20, 20);
        Boss boss = scene.still("ondine", 0, 0);
        double standing = 5.5 * boss.getScale();
        BlockPos roof = BlockPos.containing(boss.position()).above(4);
        float[] health = new float[1];
        scene.after(Scene.ARRIVED, () -> scene.check(boss.expose(100), "Not weak"));
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.near(boss.getBbHeight(), 3.7 * boss.getScale(), 0.01, "Kneeling");
                    health[0] = boss.getHealth();
                    shootFromFront(scene, player, boss, 4.6);
                });
        scene.after(
                Scene.ARRIVED + 45,
                () -> {
                    scene.check(boss.getHealth() == health[0], "Hit in the air over its head");
                    shootFromFront(scene, player, boss, 1);
                });
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    scene.check(boss.getHealth() < health[0], "No harm to its body");
                    scene.level.setBlockAndUpdate(roof, Blocks.BEDROCK.defaultBlockState());
                });
        double[] at = new double[1];
        scene.after(Scene.ARRIVED + 90, () -> at[0] = boss.getY());
        scene.after(
                Scene.ARRIVED + 150,
                () -> {
                    scene.check(!boss.isWeak(), "Still weak");
                    scene.check(
                            boss.getBoundingBox().maxY <= roof.getY() + 0.001,
                            "Got up into the roof: " + boss.getBbHeight());
                    scene.near(boss.getY(), at[0], 0.001, "Moved by getting up");
                    scene.level.removeBlock(roof, false);
                });
        scene.after(
                Scene.ARRIVED + 170,
                () -> {
                    scene.near(boss.getBbHeight(), standing, 0.01, "Standing again");
                    health[0] = boss.getHealth();
                    shootFromFront(scene, player, boss, 4.6);
                });
        scene.after(
                Scene.ARRIVED + 185,
                () -> {
                    scene.check(boss.getHealth() < health[0], "No harm to its full height");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void arrowsPassOverABowedCelophane(GameTestHelper helper) {
        Scene scene = new Scene(helper, 26);
        ServerPlayer player = scene.player(20, 20);
        Boss boss = scene.still("celophane", 0, 0);
        float[] health = new float[1];
        scene.after(Scene.ARRIVED, () -> scene.check(boss.expose(100), "Not weak"));
        scene.after(
                Scene.ARRIVED + 55,
                () -> {
                    scene.near(boss.getBbHeight(), 4 * boss.getScale(), 0.01, "Bowed");
                    health[0] = boss.getHealth();
                    // Over her head too, which ends 6.5 up.
                    shootFromFront(scene, player, boss, 11, 12);
                });
        scene.after(
                Scene.ARRIVED + 75,
                () -> {
                    scene.check(boss.getHealth() == health[0], "Hit in the air above her");
                    shootFromFront(scene, player, boss, 2, 12);
                });
        scene.after(
                Scene.ARRIVED + 95,
                () -> {
                    scene.check(boss.getHealth() < health[0], "No harm to her face");
                    scene.end();
                });
    }

    private static void shootFromFront(Scene scene, ServerPlayer player, Boss boss, double up) {
        shootFromFront(scene, player, boss, up, 3);
    }

    private static void shootFromFront(
            Scene scene, ServerPlayer player, Boss boss, double up, double ahead) {
        Vec3 from = boss.position().add(0, up * boss.getScale(), ahead * boss.getScale());
        Arrow arrow =
                new Arrow(scene.level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        arrow.setOwner(player);
        arrow.shoot(0, 0, -1, 2, 0);
        boss.invulnerableTime = 0;
        scene.level.addFreshEntity(arrow);
    }

    /** One arrow at each box, from in front of it. */
    private static void shootEveryBox(Scene scene, String name, int count) {
        ServerPlayer player = scene.player(20, 20);
        Boss boss = scene.still(name, 0, 0);
        float[] before = new float[1];
        for (int i = 0; i < count; i++) {
            int index = i;
            scene.after(
                    Scene.ARRIVED + i * SHOT_TICKS,
                    () -> {
                        scene.check(boxes(boss).size() == count, "Boxes: " + boxes(boss));
                        Entity box = boxes(boss).get(index);
                        Vec3 aim = box.getBoundingBox().getCenter();
                        // The tail is behind, so it is shot from there.
                        double side = box.getZ() < boss.getZ() - 1 ? -1 : 1;
                        double from = side * (box.getBbWidth() / 2 + 1.5);
                        Arrow arrow =
                                new Arrow(
                                        scene.level,
                                        aim.x,
                                        aim.y,
                                        aim.z + from,
                                        new ItemStack(Items.ARROW),
                                        null);
                        arrow.setOwner(player);
                        arrow.shoot(0, 0, -side, 2, 0);
                        boss.invulnerableTime = 0;
                        before[0] = boss.getHealth();
                        scene.level.addFreshEntity(arrow);
                    });
            scene.after(
                    Scene.ARRIVED + i * SHOT_TICKS + SHOT_TICKS - 1,
                    () -> {
                        scene.check(
                                boss.getHealth() < before[0],
                                "The arrow at box " + index + " did nothing");
                        if (index == count - 1) {
                            scene.end();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aSplashOnAHandReachesTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 23);
        ServerPlayer player = scene.player(20, 20);
        Boss boss = scene.still("celophane", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    BossPart hand = boss.part("hand_right");
                    Vec3 aim = hand.getBoundingBox().getCenter();
                    ThrownPotion potion = new ThrownPotion(scene.level, aim.x, aim.y, aim.z + 3);
                    ItemStack stack = new ItemStack(Items.SPLASH_POTION);
                    stack.set(
                            net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                            new PotionContents(Potions.STRONG_HARMING));
                    potion.setItem(stack);
                    potion.setOwner(player);
                    potion.shoot(0, 0, -1, 1.5F, 0);
                    scene.level.addFreshEntity(potion);
                });
        scene.after(
                Scene.ARRIVED + 15,
                () -> {
                    scene.check(boss.getHealth() < boss.getMaxHealth(), "No harm from the splash");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void partsMoveFollowTheSizeAndGoWithTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 24);
        Boss boss = scene.still("celophane", 0, 0);
        // Pin it to the old standing position first. Otherwise it follows the arrival.
        boss.movePart("hand_right", new Vec3(6.7, 17.8, 4.5), 2);
        List<BossPart> parts = new ArrayList<>();
        scene.after(
                5,
                () -> {
                    BossPart hand = boss.part("hand_right");
                    // Facing south, its right is west.
                    scene.near(hand.getX() - boss.getX(), -6.7, 0.01, "Hand to the side");
                    scene.near(hand.getY() - boss.getY(), 17.8, 0.01, "Hand's height");
                    scene.near(hand.getZ() - boss.getZ(), 4.5, 0.01, "Hand ahead");
                    boss.movePart("hand_right", new Vec3(8, 0, 6), 2);
                });
        scene.after(
                30,
                () -> {
                    BossPart hand = boss.part("hand_right");
                    scene.near(hand.getY() - boss.getY(), 0, 0.01, "The hand came down");
                    everyBoxFound(scene, boss);
                    boss.resetPart("hand_right", 2);
                });
        scene.after(
                55,
                () -> {
                    BossPart hand = boss.part("hand_right");
                    scene.near(hand.getY() - boss.getY(), 17.8, 0.01, "And went back up");
                    parts.addAll(boss.parts());
                    boss.kill();
                });
        scene.after(
                57,
                () -> {
                    scene.check(parts.stream().allMatch(Entity::isRemoved), "Parts left behind");
                    scene.end();
                });
    }
}
