package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A restart, or an unloaded chunk, in the middle of a fight. */
public final class SavingGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aFightGoesOnAfterARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 60);
        ServerPlayer first = scene.player(-6, 8);
        ServerPlayer second = scene.player(6, 8);
        ServerPlayer third = scene.player(0, 12);
        Boss boss = scene.still("celophane", 0, 0);
        Vec3 home = boss.position();
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        double[] before = new double[2];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, first, 400);
                    scene.hit(boss, second, 400);
                    boss.fight().traded(third.getUUID(), scene.level.getGameTime());
                });
        scene.after(
                Scene.ARRIVED + 3,
                () -> {
                    boss.setBarName(Component.literal("Another name"));
                    boss.setStage(1);
                    boss.setGait("hover", "fly");
                    boss.hideBone("flame_1", true);
                    boss.expose(100);
                });
        scene.after(
                Scene.ARRIVED + 13,
                () -> {
                    before[0] = boss.getHealth();
                    before[1] = boss.toughness();
                    scene.check(boss.phase() > 0, "Past a phase");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + 20,
                () -> {
                    Boss loaded = Bosses.type("celophane").create(scene.level);
                    loaded.load(saved);
                    loaded.setNoAi(true);
                    scene.level.addFreshEntity(loaded);
                    scene.keep(loaded);
                    back[0] = loaded;
                });
        scene.after(
                Scene.ARRIVED + 26,
                () -> {
                    Boss loaded = back[0];
                    scene.near(loaded.getHealth(), before[0], 0.01, "Health");
                    scene.near(loaded.toughness(), before[1], 1.0E-6, "Toughness");
                    scene.check(loaded.phase() == boss.phase(), "Phase");
                    scene.check(loaded.stage() == 1, "Stage");
                    scene.check(loaded.walkAnimation().equals("fly"), "Gait");
                    scene.check(loaded.hiddenBones().contains("flame_1"), "Hidden bones");
                    scene.check(loaded.isWeak(), "Still in its weak state");
                    scene.check(!loaded.isArriving(), "It doesn't arrive again");
                    scene.check(loaded.home().equals(home), "Home");
                    scene.check(loaded.fight().participants().size() == 3, "Who fought");
                    scene.check(
                            loaded.bossBar().getName().getString().equals("Another name"),
                            "The bar's name");
                    scene.check(loaded.parts().size() == 4, "New parts: " + loaded.parts());
                });
        // 90 ticks of the state were left, and it was away for 7.
        scene.after(
                Scene.ARRIVED + 20 + 95,
                () -> {
                    scene.check(!back[0].isWeak(), "The state ends in its time");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aLongDeathDropsOnceAlsoAcrossARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 62);
        ServerPlayer player = scene.player(0, 14);
        // Hers takes seven seconds.
        Boss boss = scene.still("aveline", 0, 0);
        int left = boss.dyingTicks() - 30;
        CompoundTag saved = new CompoundTag();
        int[] drops = new int[1];
        Boss[] back = new Boss[1];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 1_000_000);
                    scene.check(boss.isDeadOrDying(), "Defeated");
                    drops[0] = scene.drops(boss).size();
                    scene.check(drops[0] > 0, "The drops are out at once");
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.check(!boss.isRemoved(), "Still showing its death");
                    boss.invulnerableTime = 0;
                    scene.check(
                            !boss.hurt(scene.level.damageSources().playerAttack(player), 50),
                            "Nothing hurts it now");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + 35,
                () -> {
                    Boss loaded = Bosses.type("aveline").create(scene.level);
                    loaded.load(saved);
                    scene.level.addFreshEntity(loaded);
                    scene.keep(loaded);
                    back[0] = loaded;
                });
        scene.after(
                Scene.ARRIVED + 35 + left - 10,
                () -> {
                    scene.check(!back[0].isRemoved(), "The death goes on");
                    scene.check(back[0].bossBar() == null, "No bar for the defeated");
                });
        scene.after(
                Scene.ARRIVED + 35 + left + 15,
                () -> {
                    scene.check(back[0].isRemoved(), "Then it is gone");
                    scene.check(
                            scene.drops(back[0]).size() == drops[0],
                            "No second drops: " + scene.drops(back[0]).size());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aFarewellComesBeforeTheDeathAlsoAcrossARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 63);
        ServerPlayer player = scene.player(0, 14);
        // Five seconds of farewell, then one of death.
        Boss boss = scene.still("celophane", 0, 0);
        CompoundTag saved = new CompoundTag();
        int[] drops = new int[1];
        Boss[] back = new Boss[1];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 1_000_000);
                    scene.check(boss.isDeadOrDying() && boss.isFarewell(), "Farewell");
                    drops[0] = scene.drops(boss).size();
                    scene.check(drops[0] > 0, "The drops are out at once");
                });
        scene.after(
                Scene.ARRIVED + 40,
                () -> {
                    scene.check(boss.isFarewell(), "Still the farewell");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + 45,
                () -> {
                    Boss loaded = Bosses.type("celophane").create(scene.level);
                    loaded.load(saved);
                    scene.level.addFreshEntity(loaded);
                    scene.keep(loaded);
                    back[0] = loaded;
                    scene.check(loaded.isFarewell(), "It goes on after a restart");
                    loaded.invulnerableTime = 0;
                    scene.check(
                            !loaded.hurt(scene.level.damageSources().playerAttack(player), 50),
                            "Nothing hurts it now");
                });
        // 60 of the 100 ticks were left, then 20 of death.
        scene.after(
                Scene.ARRIVED + 112,
                () -> {
                    scene.check(!back[0].isRemoved() && !back[0].isFarewell(), "Now the death");
                });
        scene.after(
                Scene.ARRIVED + 135,
                () -> {
                    scene.check(back[0].isRemoved(), "Then it is gone");
                    scene.check(
                            scene.drops(back[0]).size() == drops[0],
                            "No second drops: " + scene.drops(back[0]).size());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void anArrivalGoesOnAfterARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 61);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                10,
                () -> {
                    CompoundTag saved = boss.saveWithoutId(new CompoundTag());
                    Boss loaded = Bosses.type("placeholder").create(scene.level);
                    loaded.load(saved);
                    scene.check(loaded.isArriving(), "Still arriving");
                    scene.check(loaded.animation().equals("spawn"), "And shows it");
                    scene.end();
                });
    }
}
