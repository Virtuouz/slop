package io.github.virtuouz.slop.testbed;

import java.io.File;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Opens a new flat world, spawns a miniboss, runs commands and takes pictures, then quits. Does
 * nothing unless started with {@code :testbed:runBossShots}.
 *
 * <p>{@code slop.shots} is a list of steps separated by semicolons, each a tick and then a command
 * or {@code shot <name>}, such as {@code 20 time set night;40 shot dark}.
 */
public final class BossShots implements ClientModInitializer {
    private static final int SETTLE_TICKS = 60;

    private final Map<Integer, String> steps = new TreeMap<>();
    private boolean opened;
    private int tick = -SETTLE_TICKS;

    @Override
    public void onInitializeClient() {
        String script = System.getProperty("slop.shots", "");
        if (script.isBlank()) {
            return;
        }
        for (String step : script.split(";")) {
            String[] parts = step.strip().split(" ", 2);
            steps.merge(Integer.valueOf(parts[0]), parts[1], (a, b) -> a + "\n" + b);
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft game) {
        if (!opened && game.screen instanceof TitleScreen) {
            opened = true;
            open(game);
        }
        MinecraftServer server = game.getSingleplayerServer();
        if (server == null || game.player == null || game.level == null) {
            return;
        }
        tick++;
        String step = steps.remove(tick);
        if (step != null) {
            step.lines().forEach(line -> run(game, server, line));
        }
        if (steps.isEmpty()) {
            game.stop();
        }
    }

    private static void run(Minecraft game, MinecraftServer server, String line) {
        if (line.startsWith("shot ")) {
            Screenshot.grab(
                    new File(System.getProperty("slop.shots.folder")),
                    line.substring(5) + ".png",
                    game.getMainRenderTarget(),
                    message -> {});
        } else {
            server.execute(() ->
                    server.getCommands()
                            .performPrefixedCommand(server.createCommandSourceStack(), line));
        }
    }

    private static void open(Minecraft game) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        game.createWorldOpenFlows()
                .createFreshLevel(
                        "shots-" + System.currentTimeMillis(),
                        new LevelSettings(
                                "shots",
                                GameType.CREATIVE,
                                false,
                                Difficulty.NORMAL,
                                true,
                                rules,
                                WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false),
                        registries ->
                                registries
                                        .registryOrThrow(Registries.WORLD_PRESET)
                                        .getHolderOrThrow(WorldPresets.FLAT)
                                        .value()
                                        .createWorldDimensions(),
                        game.screen);
    }
}
