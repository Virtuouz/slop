package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.*;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.scene.net.SceneStartMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStopMessage;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class BloodMoonGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void upgradeKeepsOldChoices(GameTestHelper h) throws IOException {
        Path dir = Files.createTempDirectory("events");
        Path file = dir.resolve("events.json");
        String old =
                """
                {"max_mobs":7,"director":{"enabled":true},"disabled":["test:custom"]}
                """;
        Files.writeString(file, old);
        var config =
                new ConfigFile<>(
                        "events",
                        file,
                        EventSettings.CODEC,
                        EventSettings.DEFAULTS,
                        EventSettings.UPGRADE);
        h.assertTrue(
                config.load()
                        && config.load()
                        && config.get().director().enabled()
                        && config.get().maxMobs() == 7
                        && config.get()
                                .disabled()
                                .equals(List.of(ResourceLocation.parse("test:custom"), MOON)),
                "Changed existing choices");
        Files.delete(file);
        Files.delete(dir.resolve("events.json.old"));
        Files.delete(dir);
        h.succeed();
    }

    private static final ResourceLocation MOON = SlopEvents.id("blood_moon");

    @GameTest(template = EMPTY_STRUCTURE)
    public void throughDawnOrTheLastKill(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var settings = SlopEvents.CONFIG;
        var day = level.getDayTime();
        var facts = Facts.world(level.getServer());
        var rank = SlopEvents.id("netherite_defeated");
        try (var house = new SwarmGameTest.House(h, SwarmGameTest.Kind.STONE)) {
            var player = house.player;
            var book = house.book;
            level.setDayTime(11000);
            h.assertTrue(
                    book.definitions.containsKey(MOON) && !book.start(MOON, player),
                    "Missing or enabled");
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100));
            book.reload();
            level.setDayTime(35000);
            h.assertTrue(!book.start(MOON, player), "Wrong moon");
            level.setDayTime(13000);
            h.assertTrue(!book.start(MOON, player), "Too late");
            level.setDayTime(11000);
            h.assertTrue(book.start(MOON, player), "Missing provider blocked the gate");
            book.tick();
            h.assertTrue(
                    book.running.get(MOON).status().contains("2000 ticks left"),
                    "Wrong dusk countdown");
            level.setBlockAndUpdate(house.pos, Blocks.RED_BED.defaultBlockState());
            player.startSleeping(house.pos);
            book.wakeSleepers();
            h.assertTrue(
                    !player.isSleeping() && level.getDayTime() == 11000, "Slept through warning");
            level.setBlockAndUpdate(house.pos, Blocks.AIR.defaultBlockState());
            player.moveTo(house.pos.getCenter());
            level.setDayTime(13000);
            book.tick();
            var id = book.running.get(MOON).run;
            for (int wave = 1; wave <= 3; wave++) {
                for (int i = 0; i < 80; i++) book.tick();
                var run = book.running.get(MOON);
                var attackers = mobs(level, id).stream().filter(mob -> mob.isAlive()).toList();
                h.assertTrue(
                        run != null && run.phase == wave && attackers.size() == wave + 2,
                        "Missing wave "
                                + wave
                                + " living "
                                + attackers.size()
                                + " "
                                + book.lastFailures);
                h.assertTrue(
                        Scenes.running(level).stream()
                                .flatMap(scene -> scene.scene().steps().stream())
                                .anyMatch(step ->
                                        step.step() instanceof SkyStep sky
                                                && sky.stage() == run.phase),
                        "Missing sky");
                h.assertTrue(attackers.stream().allMatch(EventActions::owned), "Missing owner");
                if (wave == 2) {
                    attackers.getFirst().setHealth(5);
                    book = restart(h, book, true);
                    h.assertTrue(
                            Scenes.running(level).isEmpty() && mobs(level, id).isEmpty(),
                            "Orphans after crash");
                    for (int i = 0; i < 80; i++) book.tick();
                    attackers = mobs(level, id);
                    h.assertTrue(
                            attackers.size() == 4
                                    && attackers.stream().anyMatch(mob -> mob.getHealth() == 5),
                            "Bad restored roster");
                }
                if (wave == 3) {
                    book = restart(h, book, false);
                    for (int i = 0; i < 80; i++) book.tick();
                    attackers = mobs(level, id);
                    h.assertTrue(
                            attackers.stream()
                                            .filter(mob ->
                                                    mob.getItemBySlot(EquipmentSlot.HEAD)
                                                                    .is(Items.DIAMOND_HELMET)
                                                            && mob.getMaxHealth() > 24)
                                            .count()
                                    == 1,
                            "Missing or repeated vanilla leader");
                }
                attackers.forEach(mob -> mob.hurt(level.damageSources().genericKill(), 1000));
                book.tick();
            }
            h.assertTrue(
                    book.running.isEmpty()
                            && Scenes.running(level).isEmpty()
                            && facts.happened(MOON),
                    "Victory did not end cleanly");
            long victories = facts.get(MOON).count();
            level.setDayTime(11000);
            h.assertTrue(book.start(MOON, player), "Second start failed");
            book.tick();
            book.skip(book.running.get(MOON));
            for (int i = 0; i < 80; i++) book.tick();
            var again = book.running.get(MOON).run;
            h.assertTrue(!mobs(level, again).isEmpty(), "No attackers before dawn");
            level.setDayTime(23000);
            h.assertTrue(
                    book.running.get(MOON).status().contains("1000 ticks left"),
                    "Missed sunrise limit");
            level.setDayTime(24000);
            book.tick();
            h.assertTrue(
                    book.running.isEmpty()
                            && Scenes.running(level).isEmpty()
                            && mobs(level, again).isEmpty()
                            && facts.get(MOON).count() == victories,
                    "Sunrise left state or counted a victory");
            house.check();
            for (String tier : List.of("diamond", "netherite")) {
                Signals.send(
                        level.getServer(),
                        new Signal(
                                Signals.BOSS_DIED,
                                Map.of("source", "slop_mob_affixes", "rank", tier),
                                Set.of()));
                h.assertTrue(facts.happened(rank) == tier.equals("netherite"), "Wrong rank filter");
            }
        } finally {
            level.setDayTime(day);
            SlopEvents.CONFIG = settings;
            facts.clear(rank);
            facts.clear(MOON);
            reset(level);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sky_audience")
    public void onlyLivingViewersInRange(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var first = join(h, pos);
        var other = join(h, pos.east(12));
        Set<UUID> visible = new HashSet<>();
        SceneMessages.listen((player, message) -> {
            if (message instanceof SceneStartMessage start && start.scene().equals(MOON)) {
                var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                var definition = SceneDefinition.CODEC.parse(ops, start.definition()).getOrThrow();
                h.assertTrue(
                        player == first && definition.steps().getFirst().step() instanceof SkyStep,
                        "Wrong audience or payload");
                visible.add(start.run());
            }
            if (message instanceof SceneStopMessage stop && player == first)
                visible.remove(stop.run());
        });
        var steps =
                List.of(
                        new SceneDefinition.Timed(
                                0, false, new SkyStep(SlopEvents.id("ring"), 1, 300, false)));
        var a = Scenes.present(level, MOON, steps, pos.getCenter(), 10, 50);
        var b = Scenes.present(level, MOON, steps, pos.getCenter(), 10, 0);
        h.assertTrue(visible.size() == 2, "Lost a background");
        Scenes.stop(level, b);
        h.assertTrue(visible.equals(Set.of(a.uuid())), "Shared cleanup");
        first.teleportTo(level.getServer().getLevel(Level.NETHER), 0, 100, 0, 0, 0);
        h.runAfterDelay(
                3,
                () -> {
                    h.assertTrue(visible.isEmpty(), "Sky crossed dimensions");
                    first.teleportTo(level, pos.getX(), pos.getY(), pos.getZ(), 0, 0);
                });
        h.runAfterDelay(
                6,
                () -> {
                    h.assertTrue(visible.contains(a.uuid()), "Sky missing on return");
                    first.setHealth(0);
                });
        h.runAfterDelay(
                9,
                () -> {
                    h.assertTrue(visible.isEmpty(), "Dead viewer");
                    SceneMessages.listen(null);
                    Scenes.stop(level, a);
                    leave(first);
                    leave(other);
                    h.succeed();
                });
    }
}
