package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What the attack engine makes of Celophane's fight, beyond how she plays. In ticks. */
public class CelophaneAttackGameTest implements FabricGameTest {
    /** Half a second of warning and nothing else, with room for more. */
    private static final String QUICK =
            """
            {"attacks": {"lightning": {"off": true}, "face_beam": {"off": true}, "fists": {"off": true},
              "doom": {"settings": {"warning_seconds": 0.5%s}}}}
            """;

    private static final int OPEN = Scene.ARRIVED + 15;

    private static DoomFight doom(Boss boss) {
        return ((CelophaneFight) boss.behavior()).doom();
    }

    private static Boss celophane(Scene scene, String more) {
        Boss boss = scene.still("celophane", 0, -12);
        boss.attacks().setRules(FightFiles.with(SlopBosses.id("celophane"), QUICK.formatted(more)));
        return boss;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_attacks", timeoutTicks = 300)
    public void bladesCountIfTheFileSaysSo(GameTestHelper helper) {
        Scene scene = new Scene(helper, 260);
        ServerPlayer player = scene.player(-20, -20);
        player.setGameMode(GameType.CREATIVE);
        Boss boss = celophane(scene, ", \"hits_per_hand\": 10, \"hits_from\": \"all\"");
        scene.after(Scene.ARRIVED, () -> scene.check(doom(boss).start(boss), "No Doom"));
        scene.after(
                OPEN,
                () -> {
                    for (int i = 0; i < 9; i++) {
                        boss.invulnerableTime = 0;
                        player.attack(boss.part("hand_left"));
                    }
                    scene.check(doom(boss).hits(0) == 9, "Nine blows: " + doom(boss).hits(0));
                    scene.check(!doom(boss).isDown(0), "Down too early");
                    // Her body is no hand.
                    scene.hit(boss, player, 1);
                    scene.check(doom(boss).hits(0) == 9, "A blow elsewhere counts");
                    boss.invulnerableTime = 0;
                    player.attack(boss.part("hand_left"));
                    scene.check(doom(boss).isDown(0), "Not down at ten");
                    scene.check(doom(boss).hits(1) == 0, "The other hand");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_attacks", timeoutTicks = 300)
    public void doomKillsAfterItsTime(GameTestHelper helper) {
        Scene scene = new Scene(helper, 261);
        ServerPlayer player = scene.player(-20, -20);
        Boss boss = celophane(scene, ", \"kills_after_seconds\": 2");
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 1);
                    scene.check(doom(boss).start(boss), "No Doom");
                });
        scene.after(
                OPEN + 25,
                () -> {
                    scene.check(player.isAlive(), "Dead too early");
                    scene.check(doom(boss).casting(), "Over too early");
                });
        scene.after(
                OPEN + 45,
                () -> {
                    scene.check(!player.isAlive(), "Alive after her time");
                    scene.check(!doom(boss).casting(), "Doom goes on");
                    scene.check(!boss.isWeak(), "She is weak without a hit");
                    scene.check(boss.hiddenBones().isEmpty(), "Bones: " + boss.hiddenBones());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_attacks", timeoutTicks = 300)
    public void operatorsCanStartEachAttack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 262);
        ServerPlayer player = scene.player(-20, 0);
        Boss boss = celophane(scene, "");
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 1);
                    scene.check(
                            "only during doom".equals(boss.attacks().cast("face_beam")),
                            "A beam without Doom");
                    move(scene, boss, "lightning");
                    scene.check(boss.attacks().running().contains("lightning"), "No lightning");
                    // Her hands are up for it.
                    scene.check(boss.attacks().cast("doom") != null, "Two at once");
                    boss.attacks().breakOff(Ending.STOPPED);
                    scene.check(boss.animation().isEmpty(), "Her hand stays up");
                    move(scene, boss, "doom");
                    scene.check(doom(boss).casting(), "No Doom");
                });
        scene.after(
                OPEN,
                () -> {
                    move(scene, boss, "face_beam");
                    scene.check(doom(boss).beam() != null, "No beam");
                    scene.check(boss.attacks().cast("lightning") != null, "Lightning beside it");
                    move(scene, boss, "stop");
                    scene.check(boss.attacks().running().isEmpty(), "Something goes on");
                    scene.check(doom(boss).beam() == null && !doom(boss).casting(), "Not over");
                    scene.end();
                });
    }

    private static void move(Scene scene, Boss boss, String name) {
        CommandSourceStack source =
                scene.level
                        .getServer()
                        .createCommandSourceStack()
                        .withLevel(scene.level)
                        .withPosition(boss.position());
        scene.level
                .getServer()
                .getCommands()
                .performPrefixedCommand(source, "slop_bosses move " + name);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_attacks", timeoutTicks = 300)
    public void doomFromAnOlderWorldGoesOn(GameTestHelper helper) {
        Scene scene = new Scene(helper, 263);
        Boss boss = celophane(scene, "");
        Boss[] back = new Boss[1];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    CompoundTag saved = new CompoundTag();
                    boss.saveWithoutId(saved);
                    boss.discard();
                    Vec3 ground = scene.spot(0, 12);
                    CompoundTag doom = new CompoundTag();
                    doom.putBoolean("casting", true);
                    doom.putInt("hits_left", 5);
                    doom.putInt("hits_right", 2);
                    doom.putBoolean("down_left", true);
                    doom.putDouble("x", ground.x);
                    doom.putDouble("y", ground.y);
                    doom.putDouble("z", ground.z);
                    doom.putDouble("height", 30);
                    saved.getCompound("slop_boss").put("doom", doom);
                    saved.getCompound("slop_boss").remove("attacks");
                    Boss loaded = Bosses.type("celophane").create(scene.level);
                    loaded.load(saved);
                    loaded.setNoAi(true);
                    scene.level.addFreshEntity(loaded);
                    scene.keep(loaded);
                    back[0] = loaded;
                });
        scene.after(
                Scene.ARRIVED + 5,
                () ->
                        scene.check(
                                doom(back[0]).state() == DoomFight.State.WARNING,
                                "No new warning"));
        scene.after(
                Scene.ARRIVED + 70,
                () -> {
                    DoomFight doom = doom(back[0]);
                    scene.check(doom.state() == DoomFight.State.CASTING, "Not casting");
                    scene.check(doom.isDown(0) && doom.hits(1) == 2, "Hands forgotten");
                    scene.near(doom.field().strength(), 2.0 / 3, 1.0E-6, "Strength");
                    scene.end();
                });
    }
}
