package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens a new flat world, spawns a miniboss, runs commands and takes pictures, then quits. Does
 * nothing unless started with {@code :testbed:runBossShots}.
 *
 * <p>{@code slop.shots} is a list of steps separated by semicolons, each a tick and then a command
 * or {@code shot <name>}, such as {@code 20 time set night;40 shot dark}. {@code measure <name>
 * <ticks>} logs how long frames take over those ticks and how much processor time they cost, and
 * {@code config <mod> <json>} writes and loads a mod's settings file. {@code menu <n>} opens the
 * block the player looks at and moves the first {@code n} hotbar items into its first slots, and
 * {@code gui <scale> <width> <height>} resizes the window and its screens. {@code hud off} hides
 * the hud and the hand, {@code flashes off} turns off the game's flashes. {@code players <n>} shows
 * that many other players in rows of five around 0, 0, who wear what the player wears, every other
 * one with slim arms; {@code inventory} opens the player's inventory.
 */
public final class BossShots implements ClientModInitializer {
    private static final int SETTLE_TICKS = 60;
    private static final Logger LOGGER = LoggerFactory.getLogger("boss-shots");

    private final Map<Integer, String> steps = new TreeMap<>();
    private final List<Float> frames = new ArrayList<>();
    private final List<Integer> others = new ArrayList<>();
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
        for (String step : script.split(";")) {
            String[] parts = step.strip().split(" ", 2);
            steps.merge(Integer.valueOf(parts[0]), parts[1], (a, b) -> a + "\n" + b);
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.END.register(context -> frame());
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
        if (measuring != null && tick >= measureUntil) {
            report();
        }
        if (steps.isEmpty() && measuring == null) {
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
        } else if (line.startsWith("hud ") || line.startsWith("flashes ")) {
            // Without the hud the pictures show only the world; flashes off is the game's setting.
            if (line.startsWith("hud ")) {
                game.options.hideGui = line.endsWith("off");
            } else {
                game.options.hideLightningFlash().set(line.endsWith("off"));
            }
        } else if (line.startsWith("players ")) {
            showPlayers(game, Integer.parseInt(line.substring(8)));
        } else if (line.equals("inventory")) {
            game.setScreen(new InventoryScreen(game.player));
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

    /** Only in this game: the server knows nothing of them. */
    private void showPlayers(Minecraft game, int count) {
        for (int id : others) {
            game.level.removeEntity(id, Entity.RemovalReason.DISCARDED);
        }
        others.clear();
        for (int i = 0; i < count; i++) {
            PlayerSkin.Model arms = i % 2 == 0 ? PlayerSkin.Model.WIDE : PlayerSkin.Model.SLIM;
            RemotePlayer other = new RemotePlayer(game.level, profile(i, arms));
            // Far from the numbers the server gives.
            other.setId(-1000 - i);
            other.absMoveTo((i % 5 - 2) * 1.6, -60, -(i / 5) * 1.6, 0, 0);
            other.setYHeadRot(0);
            other.setYBodyRot(0);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                    other.setItemSlot(slot, game.player.getItemBySlot(slot).copy());
                }
            }
            game.level.addEntity(other);
            others.add(other.getId());
        }
    }

    /** The game gives a skin by the ID to whoever has none. */
    private static GameProfile profile(int number, PlayerSkin.Model arms) {
        for (int i = number * 1000; ; i++) {
            UUID id = new UUID(0, i);
            if (DefaultPlayerSkin.get(id).model() == arms) {
                return new GameProfile(id, "Other" + number);
            }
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
