package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens a new flat world, spawns a miniboss, runs commands and takes pictures, then quits. Does
 * nothing unless started with {@code :testbed:runBossShots}.
 *
 * <p>{@code slop.shots} is a list of steps separated by semicolons, or {@code @} and the path of a
 * file with one, as a long list doesn't fit on a command line. Each is a tick and then a command
 * or {@code shot <name>}, such as {@code 20 time set night;40 shot dark}. {@code measure <name>
 * <ticks>} logs how long frames take over those ticks and how much processor time they cost, and
 * {@code config <mod> <json>} writes and loads a mod's settings file. {@code menu <n>} opens the
 * block the player looks at and moves the first {@code n} hotbar items into its first slots, and
 * {@code gui <scale> <width> <height>} resizes the window and its screens. {@code point <x> <y>}
 * and {@code click <x> <y>} do that in the open screen, counted from its middle. {@code hud off}
 * hides the hud and the hand, {@code flashes off} turns off the game's flashes, and {@code steady}
 * keeps the camera still when the player is hurt or slowed, and shows the dark brightly. {@code view} and
 * {@code film} are those of {@link Film}, {@code press} that of {@link Keys}.
 */
public final class BossShots implements ClientModInitializer {
    private static final int SETTLE_TICKS = 60;
    private static final Logger LOGGER = LoggerFactory.getLogger("boss-shots");

    private final Map<Integer, String> steps = new TreeMap<>();
    private final List<Float> frames = new ArrayList<>();
    private boolean opened;
    private String measuring;
    private int measureUntil;
    private long lastFrame;
    private long cpuBefore;
    private int tick = -SETTLE_TICKS;

    @Override
    public void onInitializeClient() {
        String script = System.getProperty("slop.shots", "");
        if (script.isBlank()) {
            return;
        }
        if (script.startsWith("@")) {
            script = read(script.substring(1));
        }
        for (String step : script.split(";")) {
            String[] parts = step.strip().split(" ", 2);
            steps.merge(Integer.valueOf(parts[0]), parts[1], (a, b) -> a + "\n" + b);
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.END.register(context -> frame());
    }

    private static String read(String file) {
        try {
            return Files.readString(Path.of(file)).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
        Film.tick();
        Keys.tick();
        String step = steps.remove(tick);
        if (step != null) {
            step.lines().forEach(line -> run(game, server, line));
        }
        if (measuring != null && tick >= measureUntil) {
            report();
        }
        if (steps.isEmpty() && measuring == null && !Film.busy()) {
            game.stop();
        }
    }

    private void frame() {
        long now = System.nanoTime();
        if (measuring != null && lastFrame != 0) {
            frames.add((now - lastFrame) / 1e6F);
        }
        lastFrame = now;
    }

    private void report() {
        Collections.sort(frames);
        double mean = frames.stream().mapToDouble(f -> f).average().orElse(0);
        // Processor time of all threads, which other programs on the computer disturb far less.
        double cpu = (processorTime() - cpuBefore) / 1e6 / Math.max(1, frames.size());
        LOGGER.info(
                "measured {}: {} frames, median {} ms, mean {} ms, processor {} ms a frame",
                measuring,
                frames.size(),
                frames.isEmpty() ? 0 : frames.get(frames.size() / 2),
                mean,
                cpu);
        frames.clear();
        measuring = null;
    }

    private void run(Minecraft game, MinecraftServer server, String line) {
        if (Film.run(game, line) || Keys.run(game, line)) {
            return;
        }
        if (line.startsWith("measure ")) {
            String[] parts = line.split(" ");
            measuring = parts[1];
            measureUntil = tick + Integer.parseInt(parts[2]);
            lastFrame = 0;
            cpuBefore = processorTime();
        } else if (line.startsWith("menu ")) {
            int items = Integer.parseInt(line.substring(5));
            server.execute(() -> openMenu(server.getPlayerList().getPlayers().getFirst(), items));
        } else if (line.startsWith("gui ")) {
            String[] parts = line.split(" ");
            game.getWindow().setWindowed(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
            game.options.guiScale().set(Integer.valueOf(parts[1]));
            game.resizeDisplay();
        } else if (line.startsWith("point ") || line.startsWith("click ")) {
            String[] parts = line.split(" ");
            point(
                    game,
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),
                    parts[0].equals("click"));
        } else if (line.startsWith("hud ") || line.startsWith("flashes ")) {
            // Without the hud the pictures show only the world; flashes off is the game's setting.
            if (line.startsWith("hud ")) {
                game.options.hideGui = line.endsWith("off");
            } else {
                game.options.hideLightningFlash().set(line.endsWith("off"));
            }
        } else if (line.equals("steady")) {
            game.options.damageTiltStrength().set(0.0);
            game.options.bobView().set(false);
            game.options.fovEffectScale().set(0.0);
            game.options.gamma().set(1.0);
        } else if (line.startsWith("config ")) {
            configure(line.split(" ", 3));
        } else if (line.startsWith("shot ")) {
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

    /** As if the player had clicked the block and put the items in. */
    private static void openMenu(ServerPlayer player, int items) {
        BlockHitResult hit = (BlockHitResult) player.pick(5, 0, false);
        player.openMenu(
                player.level()
                        .getBlockState(hit.getBlockPos())
                        .getMenuProvider(player.level(), hit.getBlockPos()));
        for (int i = 0; i < items; i++) {
            player.containerMenu
                    .getSlot(i)
                    .setByPlayer(player.getInventory().removeItemNoUpdate(i));
        }
    }

    private static void point(Minecraft game, int right, int down, boolean click) {
        if (game.screen == null) {
            LOGGER.warn("No screen is open");
            return;
        }
        double x = game.screen.width / 2 + right;
        double y = game.screen.height / 2 + down;
        double scale = game.getWindow().getGuiScale();
        // The cursor of a window without focus can't be moved, so the game is only told that it
        // was.
        long window = game.getWindow().getWindow();
        GLFWCursorPosCallback moved = GLFW.glfwSetCursorPosCallback(window, null);
        GLFW.glfwSetCursorPosCallback(window, moved);
        moved.invoke(window, x * scale, y * scale);
        if (click) {
            game.screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
            game.screen.mouseReleased(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }
    }

    private static long processorTime() {
        return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();
    }

    private static void configure(String[] parts) {
        try {
            Files.writeString(
                    FabricLoader.getInstance().getConfigDir().resolve(parts[1] + ".json"),
                    parts[2]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ConfigFile.all().stream()
                .filter(file -> file.modId().equals(parts[1]))
                .forEach(ConfigFile::load);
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
