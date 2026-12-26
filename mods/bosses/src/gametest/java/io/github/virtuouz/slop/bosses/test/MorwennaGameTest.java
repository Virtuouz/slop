package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.morwenna.DanceSettings;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaBehavior;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaConfig;
import io.github.virtuouz.slop.bosses.morwenna.NunSettings;
import io.github.virtuouz.slop.bosses.morwenna.TeleportSettings;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pillars of flame, and Morwenna's dance with them. */
public final class MorwennaGameTest implements FabricGameTest {
    private static final PillarSpec SPEC = DanceSettings.DEFAULT.pillar();

    private static List<Pillar> pillars(Scene scene) {
        return scene.level.getEntitiesOfClass(Pillar.class, new AABB(scene.floor).inflate(40));
    }

    /** A still Morwenna who only dances when told to. */
    private static Boss morwenna(Scene scene, double x, double z) {
        Boss boss = scene.still("morwenna", x, z);
        DanceSettings d = DanceSettings.DEFAULT;
        ((MorwennaBehavior) boss.behavior())
                .setConfig(
                        new MorwennaConfig(
                                new DanceSettings(
                                        d.beatSeconds(),
                                        d.fastBeatSeconds(),
                                        d.seconds(),
                                        600,
                                        d.pauseSeconds(),
                                        d.recoverySeconds(),
                                        d.range(),
                                        d.swayDegrees(),
                                        d.ringRadius(),
                                        d.ringPillars(),
                                        d.pillar()),
                                TeleportSettings.DEFAULT,
                                NunSettings.DEFAULT));
        return boss;
    }

    private static void dance(Scene scene, Boss boss) {
        scene.check(boss.behavior().perform(boss, "dance"), "Starts to dance");
    }

    private static boolean noFire(Scene scene) {
        return BlockPos.betweenClosedStream(
                        scene.floor.offset(-24, 0, -24), scene.floor.offset(24, 4, 24))
                .noneMatch(pos -> scene.level.getBlockState(pos).is(Blocks.FIRE));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aPillarWarnsAndThenBurns(GameTestHelper helper) {
        Scene scene = new Scene(helper, 140);
        ServerPlayer player = scene.player(-6, 8);
        ServerPlayer resistant = scene.player(6, 8);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
        Boss boss = scene.still("placeholder", 0, 0);
        double[] lost = new double[2];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    Pillars.call(boss, player.position().add(0, 2, 0), SPEC);
                    Pillars.call(boss, resistant.position(), SPEC);
                    Pillars.call(boss, boss.position(), SPEC);
                    scene.near(
                            pillars(scene).get(0).getY(), scene.floor.getY() + 1, 0.01, "Ground");
                });
        // 16 ticks of warning.
        scene.after(
                Scene.ARRIVED + 14,
                () -> {
                    scene.near(player.getHealth(), 20, 0.01, "Only warned");
                    scene.check(pillars(scene).stream().noneMatch(Pillar::isBurning), "No yet");
                });
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    lost[0] = 20 - player.getHealth();
                    lost[1] = 20 - resistant.getHealth();
                    scene.check(lost[0] > 0 && player.isOnFire(), "Burnt: " + lost[0]);
                    scene.check(lost[1] > 0, "Fire resistance isn't complete");
                    scene.check(lost[1] < lost[0] / 2, "But it helps: " + lost[1]);
                    scene.near(boss.getHealth(), boss.getMaxHealth(), 0.01, "Spares the caller");
                    scene.check(noFire(scene), "No fire blocks");
                });
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    scene.check(pillars(scene).isEmpty(), "Gone: " + pillars(scene).size());
                    Pillars.call(boss, player.position(), SPEC);
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + 63,
                () -> {
                    scene.check(pillars(scene).isEmpty(), "Gone with the caller");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void theDeathIsNamed(GameTestHelper helper) {
        Scene scene = new Scene(helper, 141);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = scene.still("morwenna", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    player.setHealth(1);
                    Pillars.call(boss, player.position(), SPEC);
                });
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    scene.check(player.isDeadOrDying(), "Dead");
                    String message =
                            player.getLastDamageSource()
                                    .getLocalizedDeathMessage(player)
                                    .getContents()
                                    .toString();
                    scene.check(message.contains("slop_bosses.black_flame"), message);
                    scene.end();
                });
    }

    /** A mistype in the config must not throw while the pillar ticks, which stops the server. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void aMistypedLookBurnsAsBlackFlame(GameTestHelper helper) {
        Codec<PillarSpec> codec = PillarSpec.codec(SPEC);
        helper.assertTrue(
                codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"look\": \"Black Flame\"}"))
                        .isError(),
                "A look that can't be part of an id is refused");
        PillarSpec mistyped =
                codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"look\": \"blak_flame\"}"))
                        .getOrThrow();
        Scene scene = new Scene(helper, 147);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(Scene.ARRIVED, () -> Pillars.call(boss, player.position(), mistyped));
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    scene.check(player.getHealth() < 20, "Burnt: " + player.getHealth());
                    scene.check(
                            player.getLastDamageSource().getMsgId().endsWith("black_flame"),
                            player.getLastDamageSource().getMsgId());
                    scene.end();
                });
    }

    /** Every wave on the beat, with its warning, and the animation started anew with each pair. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void theDanceKeepsTheBeat(GameTestHelper helper) {
        Scene scene = new Scene(helper, 142);
        ServerPlayer player = scene.player(0, 12);
        player.setInvulnerable(true);
        Boss boss = morwenna(scene, 0, 0);
        // When each pillar was first there, and how old it was then.
        Map<Pillar, Long> seen = new LinkedHashMap<>();
        Map<Integer, Long> starts = new LinkedHashMap<>();
        List<Integer> late = new ArrayList<>();
        scene.after(Scene.ARRIVED, () -> dance(scene, boss));
        helper.onEachTick(() -> {
            long now = scene.level.getGameTime();
            for (Pillar pillar : pillars(scene)) {
                if (seen.putIfAbsent(pillar, now) == null && pillar.age() >= pillar.warnTicks()) {
                    late.add(pillar.age());
                }
            }
            if (boss.animation().equals("dance")) {
                starts.putIfAbsent(boss.animationSerial(), now);
            }
        });
        scene.after(
                Scene.ARRIVED + 300,
                () -> {
                    scene.check(late.isEmpty(), "Each warned first: " + late);
                    List<Long> times = seen.values().stream().toList();
                    // Twelve waves. The rings at the end aren't made of pillars.
                    scene.check(times.size() == 12, "Pillars: " + times.size());
                    for (int i = 1; i < 12; i++) {
                        scene.check(times.get(i) - times.get(i - 1) == 16, "On the beat: " + times);
                    }
                    List<Long> loops = starts.values().stream().toList();
                    scene.check(loops.size() == 6, "Six pairs: " + loops);
                    for (int i = 1; i < loops.size(); i++) {
                        scene.check(loops.get(i) - loops.get(i - 1) == 32, "In time: " + loops);
                    }
                    // The hand is up half a beat into each.
                    scene.check(times.get(0) - loops.get(0) == 8, "With the hand");
                    scene.check(noFire(scene), "No fire blocks");
                    scene.check(!((MorwennaBehavior) boss.behavior()).isDancing(), "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theWavesAimAtBothAndAhead(GameTestHelper helper) {
        Scene scene = new Scene(helper, 143);
        ServerPlayer standing = scene.player(-10, 10);
        ServerPlayer running = scene.player(8, -12);
        standing.setInvulnerable(true);
        running.setInvulnerable(true);
        Boss boss = morwenna(scene, 0, 0);
        List<Pillar> seen = new ArrayList<>();
        List<Double> fromStanding = new ArrayList<>();
        List<Double> fromRunning = new ArrayList<>();
        scene.after(Scene.ARRIVED, () -> dance(scene, boss));
        int[] tick = new int[1];
        helper.onEachTick(() -> {
            // A fifth of a block a tick, along z.
            int since = ++tick[0] - Scene.ARRIVED;
            if (since > 0 && since < 110) {
                scene.move(running, scene.spot(8, -12 + since * 0.2));
            }
            for (Pillar pillar : pillars(scene)) {
                if (!seen.contains(pillar)) {
                    seen.add(pillar);
                    if (pillar.getX() < scene.floor.getX()) {
                        fromStanding.add(pillar.position().distanceTo(standing.position()));
                    } else {
                        fromRunning.add(pillar.getZ() - running.getZ());
                    }
                }
            }
        });
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(
                            fromStanding.size() == 5 && fromRunning.size() == 5,
                            "Both in each wave: " + fromStanding + " " + fromRunning);
                    scene.check(fromStanding.stream().allMatch(d -> d < 0.5), "" + fromStanding);
                    scene.check(
                            fromRunning.stream().anyMatch(d -> Math.abs(d) < 0.5),
                            "At the runner: " + fromRunning);
                    scene.check(
                            fromRunning.stream().anyMatch(d -> d > 2),
                            "Ahead of the runner: " + fromRunning);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void lateInTheFightItIsFasterAndTwofold(GameTestHelper helper) {
        Scene scene = new Scene(helper, 144);
        ServerPlayer player = scene.player(0, 12);
        player.setInvulnerable(true);
        Boss boss = morwenna(scene, 0, 0);
        Map<Pillar, Long> seen = new LinkedHashMap<>();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.setHealth(boss.getMaxHealth() * 0.2F);
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                });
        // Past the change of phase.
        scene.after(Scene.ARRIVED + 40, () -> dance(scene, boss));
        helper.onEachTick(
                () -> pillars(scene).forEach(p -> seen.putIfAbsent(p, scene.level.getGameTime())));
        scene.after(
                Scene.ARRIVED + 280,
                () -> {
                    List<Long> times = seen.values().stream().toList();
                    scene.check(times.size() == 24, "Twice as many: " + times.size());
                    scene.check(times.get(0).equals(times.get(1)), "Two at once");
                    scene.check(times.get(2) - times.get(0) == 16, "First beat: " + times);
                    scene.check(times.get(22) - times.get(20) == 13, "Last beat: " + times);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theDanceBreaksOffWhenSheIsWeakOrDies(GameTestHelper helper) {
        Scene scene = new Scene(helper, 145);
        ServerPlayer player = scene.player(0, 16);
        player.setInvulnerable(true);
        Boss weak = morwenna(scene, -12, 0);
        Boss dies = morwenna(scene, 12, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    dance(scene, weak);
                    dance(scene, dies);
                });
        scene.after(
                Scene.ARRIVED + 50,
                () -> {
                    scene.check(!pillars(scene).isEmpty(), "Pillars");
                    weak.expose(100);
                    scene.hit(dies, player, 1_000_000);
                });
        scene.after(
                Scene.ARRIVED + 53,
                () -> {
                    scene.check(pillars(scene).isEmpty(), "Gone: " + pillars(scene).size());
                    scene.check(!((MorwennaBehavior) weak.behavior()).isDancing(), "Stops");
                    scene.check(weak.animation().isEmpty(), "To kneel");
                });
        scene.after(
                Scene.ARRIVED + 90,
                () -> {
                    scene.check(pillars(scene).isEmpty(), "No more");
                    scene.end();
                });
    }

    /** She never walks after anyone. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void sheDoesNotChase(GameTestHelper helper) {
        Scene scene = new Scene(helper, 146);
        ServerPlayer player = scene.player(0, 20);
        player.setInvulnerable(true);
        Boss boss = scene.boss("morwenna", 0, 0);
        Vec3 home = boss.position();
        scene.after(
                Scene.ARRIVED + 40,
                () -> {
                    scene.check(boss.getTarget() == player, "Sees the player");
                    scene.check(boss.position().subtract(home).horizontalDistance() < 0.5, "Stays");
                    scene.end();
                });
    }
}
