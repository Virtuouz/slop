package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** The states of Bula that his fight sets. */
public final class BulaGameTest implements FabricGameTest {
    private static final int ARRIVED = 90;

    private static Bula bula(Boss boss) {
        return (Bula) boss.behavior();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void hisSurfaceBreaksOverTime(GameTestHelper helper) {
        Scene scene = new Scene(helper, 96);
        Boss boss = scene.still("bula", 0, 0);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        scene.after(
                ARRIVED,
                () -> {
                    scene.check(!boss.isArriving(), "He has arrived");
                    scene.near(boss.wear(), 0, 0, "He wanders in his first state");
                    scene.check(boss.look().isEmpty(), "In his usual look");
                    bula(boss).peel(boss, 1, 40);
                });
        scene.after(
                ARRIVED + 20,
                () -> {
                    scene.near(boss.wear(), 0.5, 0.06, "Half way");
                    boss.saveWithoutId(saved);
                });
        scene.after(
                ARRIVED + 45,
                () -> {
                    scene.near(boss.wear(), 1, 1.0E-4, "All the way");
                    boss.discard();
                    Boss loaded = Bosses.type("bula").create(scene.level);
                    loaded.load(saved);
                    scene.near(loaded.wear(), 0.5, 0.06, "As it was saved");
                    scene.keep(loaded);
                    scene.level.addFreshEntity(loaded);
                    back[0] = loaded;
                });
        scene.after(
                ARRIVED + 75,
                () -> {
                    Boss loaded = back[0];
                    scene.near(loaded.wear(), 1, 1.0E-4, "It goes on after a restart");
                    bula(loaded).peel(loaded, 0.3F, 0);
                    scene.near(loaded.wear(), 0.3, 1.0E-4, "At once");
                    loaded.giveUp();
                });
        scene.after(
                ARRIVED + 80 + Bula.HEAL_TICKS,
                () -> {
                    scene.near(back[0].wear(), 0, 1.0E-4, "Whole again without a fight");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void eachInstrumentWakesByItself(GameTestHelper helper) {
        Scene scene = new Scene(helper, 97);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = scene.still("bula", 0, 0);
        scene.after(
                ARRIVED,
                () -> {
                    var source =
                            scene.level
                                    .getServer()
                                    .createCommandSourceStack()
                                    .withLevel(scene.level)
                                    .withPosition(boss.position())
                                    .withSuppressedOutput();
                    var commands = scene.level.getServer().getCommands();
                    scene.check(boss.awake() == 0, "All of them sleep");
                    commands.performPrefixedCommand(source, "slop_bosses bula wake moon");
                    Bula.wake(boss, Instrument.HANDS);
                    for (Instrument one : Instrument.values()) {
                        scene.check(
                                Bula.isAwake(boss, one)
                                        == (one == Instrument.MOON || one == Instrument.HANDS),
                                one.id());
                    }
                    commands.performPrefixedCommand(source, "slop_bosses bula sleep moon");
                    scene.check(!Bula.isAwake(boss, Instrument.MOON), "The moon sleeps again");
                    scene.check(Bula.isAwake(boss, Instrument.HANDS), "The hands don't");
                    commands.performPrefixedCommand(source, "slop_bosses bula wake nothing");
                    scene.hit(boss, player, 1_000_000);
                    scene.check(boss.isDeadOrDying() && boss.awake() == 0, "All sleep in death");
                    scene.end();
                });
    }
}
