package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.aveline.AvelineBoxes;
import io.github.virtuouz.slop.bosses.aveline.AvelineBoxes.Box;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** That the table says where she is drawn, AvelineBoxesTest checks. Here her hitboxes obey it. */
public class AvelineGameTest implements FabricGameTest {
    private static final double SLACK = 0.2;

    /** All through each of her moves of the last stage, and at rest between them. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void herHitboxesFollowHerInTheAir(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        Boss boss = scene.still("aveline", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.setStage(3));
        int begin = Scene.ARRIVED + 10;
        for (String move : List.of("dash", "turn", "weak_end", "change_2_3")) {
            String clip = move.startsWith("change") ? move : move + "_3";
            int blend = Look.blendTicks(move);
            int length = AvelineBoxes.ticks(clip);
            int from = begin;
            scene.after(from - 1, () -> obeys(scene, boss, "idle_3", 0));
            scene.after(from, () -> boss.play(move, blend + length + 5));
            for (int tick = 1; tick <= length; tick++) {
                int at = tick;
                scene.after(from + blend + at, () -> obeys(scene, boss, clip, at));
            }
            begin += blend + length + 20;
        }
        scene.after(begin, scene::end);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void herHitboxesSinkWithHerWhenSheIsWeak(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        Boss boss = scene.still("aveline", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.setStage(3));
        int begin = Scene.ARRIVED + 10;
        scene.after(begin, () -> boss.expose(80));
        int down = AvelineBoxes.ticks("weak_start_3");
        scene.after(begin + 4 + down / 2, () -> obeys(scene, boss, "weak_start_3", down / 2));
        // Her model has no clip for a new phase: she stays down meanwhile.
        scene.after(begin + 4 + down + 10, () -> boss.play("phase", 30));
        for (int tick : new int[] {1, 20, 45}) {
            scene.after(begin + 4 + down + tick, () -> obeys(scene, boss, "weak_3", tick));
        }
        scene.after(begin + 120, () -> obeys(scene, boss, "idle_3", 0));
        scene.after(begin + 121, scene::end);
    }

    private static int length(String change) {
        return Look.blendTicks(change) + AvelineBoxes.ticks(change);
    }

    /** A blow in the middle of a change does nothing, and neither does she. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void nothingHurtsHerWhileSheChanges(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = scene.still("aveline", 0, 0);
        int begin = Scene.ARRIVED;
        float[] health = new float[2];
        scene.after(
                begin,
                () -> {
                    scene.hit(boss, player, 1);
                    boss.setHealth(boss.getMaxHealth() * 0.6F);
                    health[0] = player.getHealth();
                });
        scene.after(
                begin + 2,
                () -> {
                    scene.check(boss.isChanging(), "She changes");
                    scene.check(boss.animation().equals("change_1_2"), "Seen: " + boss.animation());
                    scene.check(boss.stage() == 2, "To her second stage");
                });
        int last = length("change_1_2") - 3;
        for (int tick : new int[] {3, last / 2, last}) {
            scene.after(
                    begin + tick,
                    () -> {
                        float before = boss.getHealth();
                        scene.hit(boss, player, 50);
                        scene.check(boss.getHealth() == before, "Nothing hurts her");
                        scene.check(!boss.expose(), "Nor does she kneel");
                    });
        }
        scene.after(
                begin + length("change_1_2") + 3,
                () -> {
                    scene.check(!boss.isChanging() && boss.stage() == 2, "It is over");
                    scene.check(player.getHealth() == health[0], "It hurt nobody");
                    float before = boss.getHealth();
                    scene.hit(boss, player, 5);
                    scene.check(boss.getHealth() < before, "Now a blow counts again");
                    scene.end();
                });
    }

    /** From her first stage to below the last threshold at once: she goes through both changes. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aBlowThatSkipsAStageShowsBothChanges(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = scene.still("aveline", 0, 0);
        int begin = Scene.ARRIVED;
        scene.after(
                begin,
                () -> {
                    scene.hit(boss, player, 1);
                    boss.setHealth(boss.getMaxHealth() * 0.2F);
                });
        int second = begin + length("change_1_2");
        int over = second + length("change_2_3");
        scene.after(
                begin + 5,
                () -> scene.check(boss.animation().equals("change_1_2"), "First the arm"));
        for (int tick = begin + 5; tick < over - 5; tick += 4) {
            scene.after(
                    tick,
                    () -> {
                        float before = boss.getHealth();
                        scene.hit(boss, player, 50);
                        scene.check(boss.getHealth() == before, "No gap between the two");
                    });
        }
        scene.after(
                second + 5,
                () -> {
                    scene.check(boss.animation().equals("change_2_3"), "Then the heart");
                    scene.check(boss.stage() == 3, "To her last stage");
                });
        scene.after(
                over + 4,
                () -> {
                    scene.check(!boss.isChanging() && boss.stage() == 3, "Both are over");
                    scene.end();
                });
    }

    /** On her knee she can still be hurt, and she gets up before she changes. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void sheStandsUpBeforeSheChanges(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = scene.still("aveline", 0, 0);
        int begin = Scene.ARRIVED;
        int weak = 60;
        scene.after(
                begin,
                () -> {
                    scene.hit(boss, player, 1);
                    boss.expose(weak);
                    boss.setHealth(boss.getMaxHealth() * 0.6F);
                });
        scene.after(
                begin + weak - 10,
                () -> {
                    scene.check(boss.isWeak() && !boss.isChanging(), "She still kneels");
                    float before = boss.getHealth();
                    scene.hit(boss, player, 5);
                    scene.check(boss.getHealth() < before, "And can be hurt");
                });
        scene.after(
                begin + weak + 10,
                () -> {
                    scene.check(boss.animation().equals("weak_end"), "Up: " + boss.animation());
                    scene.check(boss.isChanging(), "Nobody hurts her on the way");
                });
        scene.after(
                begin + weak + 30,
                () -> {
                    scene.check(boss.animation().equals("change_1_2"), "Then: " + boss.animation());
                    scene.end();
                });
    }

    /** Her death is seen to its end. What she leaves is there from the start, as for every boss. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void herBodyStaysUntilItIsAsh(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        Boss boss = scene.still("aveline", 0, 0);
        scene.after(Scene.ARRIVED, boss::kill);
        int stays = length("death");
        scene.after(
                Scene.ARRIVED + stays - 2,
                () -> scene.check(!boss.isRemoved(), "She still lies there"));
        scene.after(
                Scene.ARRIVED + stays + 2,
                () -> {
                    scene.check(boss.isRemoved(), "Now she is gone");
                    scene.end();
                });
    }

    /** She hangs so high that her own box ends below her face. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aBlowOnHerFaceInTheAirHits(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1505);
        ServerPlayer player = scene.player(0, 5);
        Boss boss = scene.still("aveline", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.setStage(3));
        scene.after(
                Scene.ARRIVED + 15,
                () -> {
                    Box face = AvelineBoxes.at("idle_3", "head", 0);
                    Vec3 middle = place(boss, face).add(0, face.height() / 2, 0);
                    scene.check(
                            middle.y > boss.getBoundingBox().maxY,
                            "Her own box is lower: " + middle);
                    Vec3 eye = middle.add(Vec3.directionFromRotation(0, boss.yBodyRot).scale(2.5));
                    EntityHitResult hit =
                            ProjectileUtil.getEntityHitResult(
                                    player,
                                    eye,
                                    middle,
                                    new AABB(eye, middle).inflate(2),
                                    one -> one instanceof BossPart,
                                    9);
                    scene.check(hit != null, "The blow finds her face");
                    float before = boss.getHealth();
                    hit.getEntity().hurt(player.damageSources().playerAttack(player), 5);
                    scene.check(boss.getHealth() < before, "And hurts her");
                    scene.end();
                });
    }

    private static void obeys(Scene scene, Boss boss, String clip, int tick) {
        for (PartSpec spec : boss.kind().parts()) {
            Box box = AvelineBoxes.at(clip, spec.name(), tick);
            BossPart part = boss.part(spec.name());
            String what = spec.name() + " in " + clip + " at " + tick;
            Vec3 place = place(boss, box);
            scene.near(part.getX(), place.x, SLACK, what + " east");
            scene.near(part.getY(), place.y, SLACK, what + " up");
            scene.near(part.getZ(), place.z, SLACK, what + " south");
            scene.near(part.getBbWidth(), box.width(), SLACK, what + " wide");
            scene.near(part.getBbHeight(), box.height(), SLACK, what + " high");
        }
    }

    private static Vec3 place(Boss boss, Box box) {
        Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
        Vec3 at = box.at();
        return boss.position().add(front.scale(at.z)).add(-front.z * at.x, at.y, front.x * at.x);
    }
}
