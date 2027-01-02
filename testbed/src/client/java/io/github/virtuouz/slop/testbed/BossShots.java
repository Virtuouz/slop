package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.core.api.body.BodyMoves;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.client.fx.FxStats;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.metals.impl.anvil.Smithing;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens a new flat world, spawns a miniboss, runs commands and takes pictures, then quits. Does
 * nothing unless started with {@code :testbed:runBossShots}. {@code -Pworld=<name>} opens that
 * folder of {@code run/shots/saves} instead (or use {@code reopen shots-<number>} in a script), to
 * see land that a server has made.
 *
 * <p>{@code slop.shots} is a list of steps separated by semicolons, or {@code @} and the path of a
 * file with one, as a long list doesn't fit on a command line. Each is a tick and then a command or
 * {@code shot <name>}, such as {@code 20 time set night;40 shot dark}. {@code measure <name>
 * <ticks>} logs how long frames take and what the effects engine costs over those ticks, along with
 * processor time. {@code config <mod> <json>} writes and loads a mod's settings file. {@code menu
 * <n>} opens the block the player looks at and moves the first {@code n} hotbar items into its
 * first slots, and {@code gui <scale> <width> <height>} resizes the window and its screens. {@code
 * point <x> <y>} and {@code click <x> <y>} do that in the open screen, counted from its middle.
 * {@code distance <chunks>} is how far the game draws, and {@code settle} stops the script until
 * the world around the camera is loaded and drawn, and logs how much of it that is. {@code hud off}
 * hides the hud and the hand, {@code boxes on} shows the boxes in which creatures are hit, {@code
 * flashes off} turns off the game's flashes, {@code steady} keeps the camera still when the player
 * is hurt or slowed, and shows the dark brightly. {@code view}, {@code beside}, {@code watch} and
 * {@code film} are those of {@link Film}, {@code press} that of {@link Keys}, {@code trial} that of
 * {@link Trial} and {@code trace} that of {@link Hand}. {@code players <n>} shows that many other
 * players in rows of five around 0, 0, who wear what the player wears, every other one with slim
 * arms; {@code inventory} opens the player's inventory, {@code pause} pauses the game and {@code
 * close} closes any screen. {@code pack <name> <on|off>} adds or removes a resource pack. {@code
 * hold <forward|back|sprint|sneak|jump> <0|1>} presses or lets go of a key. {@code ability <slot>}
 * presses the ability key of the held weapon. {@code other <x> <z> <yaw> <wide|slim> [cape] [left]}
 * adds one more who holds and wears what the player does at that moment, and {@code pose
 * <stand|walk|sneak|swing>} is what they all do from then on. {@code act <kind> <step> <ticks>} has
 * them all do one of Slop Combat's moves, by the numbers of its message, and {@code body <movement>
 * <other movement> <0 to 1>} puts them into body movements, two and two with each other, until
 * {@code body none}. {@code friend <name> <x> <y> <z>} lets a second player join the server, who
 * stands still, and {@code helps <name> <ticks>} has them hold the use key on the player. {@code
 * shoots <name>} has them attack with a wand of Slop Magic. {@code smiths <name> <shape>} has them
 * shape what the player has in the hotbar's first slot on the anvil that the player looks at, with
 * a setting that strikes for them. {@code vigil} and {@code friend_vigil <name>} begin the steps of
 * {@link Vigils}. {@code save graves} saves every grave from then on instead of letting it pop.
 * {@code walk}, {@code hunt} and {@code halt} are those of {@link Walk}, {@code wears} and {@code
 * stance} those of {@link PackSteps}. {@code choices <active>} gives the player five trinkets to
 * choose from and {@code wheel <steps>} scrolls the mouse wheel.
 *
 * <p>{@code daylight <from> <to> <ticks>} moves the Overworld clock between two times of day. Use
 * it in a shots world with the daylight cycle off.
 *
 * <p>{@code land <seed>} opens a new world of the usual kind with structures. {@code go}, {@code
 * look} and {@code let go} are those of {@link Guide}.
 *
 * <p>{@code biome <id> [name]} takes the pictures of {@link BiomeShots}. Use {@code biome_client
 * off} or {@code biome_client on} before the step to compare the same land. A script with it opens
 * a new world of the usual kind instead of a flat one. {@code packs <id,id>} switches data packs on
 * for either; {@code file/<name>} is a folder or zip in {@code run/shots/datapacks}.
 */
public final class BossShots implements ClientModInitializer {
    static boolean traceThrows;

    /** One-way delay in wall-clock milliseconds for the integrated client. */
    private static void delay(Minecraft game, long ms) {
        try {
            var field = net.minecraft.network.Connection.class.getDeclaredField("channel");
            field.setAccessible(true);
            var pipeline =
                    ((io.netty.channel.Channel) field.get(game.getConnection().getConnection()))
                            .pipeline();
            if (pipeline.get("film_delay") != null) pipeline.remove("film_delay");
            if (ms <= 0) return;
            pipeline.addFirst(
                    "film_delay",
                    new ChannelDuplexHandler() {
                        @Override
                        public void write(
                                ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
                            ctx.executor()
                                    .schedule(
                                            () -> ctx.writeAndFlush(message, promise),
                                            ms,
                                            TimeUnit.MILLISECONDS);
                        }

                        @Override
                        public void flush(ChannelHandlerContext ctx) {}

                        @Override
                        public void channelRead(ChannelHandlerContext ctx, Object message) {
                            ctx.executor()
                                    .schedule(
                                            () -> {
                                                ctx.fireChannelRead(message);
                                                ctx.fireChannelReadComplete();
                                            },
                                            ms,
                                            TimeUnit.MILLISECONDS);
                        }
                    });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final int SETTLE_TICKS = 60;
    private static final int QUIET_TICKS = 40;
    private static final int LONGEST_WAIT = 2400;
    private static final Logger LOGGER = LoggerFactory.getLogger("boss-shots");

    private final Map<Integer, String> steps = new TreeMap<>();
    private final List<Float> frames = new ArrayList<>();
    private final List<Integer> others = new ArrayList<>();
    // On the server's thread.
    private final Map<String, ServerPlayer> friends = new TreeMap<>();
    private String pose = "stand";
    // Two body movements, how far they have run out, and since when.
    private String[] body = {};
    private int bodySince;
    private String helper = "";
    private int helps;
    private boolean opened;
    private int dayStart;
    private int dayEnd;
    private int daySince;
    private int dayTicks;
    private String measuring;
    private int measureUntil;
    private long lastFrame;
    private long cpuBefore;
    private long drawnBefore;
    private boolean freePlay;
    private int tick = -SETTLE_TICKS;
    // While the script waits for the world: how long already, and since when nothing new came.
    private int waited = -1;
    private int quiet;
    private int chunks;

    @Override
    public void onInitializeClient() {
        Echo.register();
        String script = System.getProperty("slop.shots", "");
        if (script.isBlank()) {
            return;
        }
        if (script.startsWith("@")) {
            script = read(script.substring(1));
        }
        traceThrows = script.contains("film toss/");
        for (String step : script.split(";")) {
            if (step.isBlank()) continue;
            String[] parts = step.strip().split(" ", 2);
            // An exported tree on the film machine has no Git history.
            if (parts[1].startsWith("revision ")) {
                System.setProperty("slop.filmCommit", parts[1].substring(9).strip());
                continue;
            }
            steps.merge(Integer.valueOf(parts[0]), parts[1], (a, b) -> a + "\n" + b);
        }
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("slop_testbed", "places"),
                FabricLoader.getInstance().getModContainer("slop_testbed").orElseThrow(),
                ResourcePackActivationType.NORMAL);
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("slop_testbed", "moves"),
                FabricLoader.getInstance().getModContainer("slop_testbed").orElseThrow(),
                ResourcePackActivationType.ALWAYS_ENABLED);
        if (script.contains("pixel_trial:")) {
            ResourceManagerHelper.registerBuiltinResourcePack(
                    ResourceLocation.fromNamespaceAndPath("slop_testbed", "weapon_boxes"),
                    FabricLoader.getInstance().getModContainer("slop_testbed").orElseThrow(),
                    ResourcePackActivationType.ALWAYS_ENABLED);
        }
        Trace.register(script);
        if (script.contains("revision bubble_cost"))
            WorldRenderEvents.AFTER_ENTITIES.register(BubbleCost::draw);
        if (script.contains("revision staff_cost"))
            WorldRenderEvents.AFTER_ENTITIES.register(StaffCost::draw);
        WorldRenderEvents.LAST.register(Film::contacts);
        WorldRenderEvents.AFTER_ENTITIES.register(SetDetails::draw);
        WorldRenderEvents.AFTER_ENTITIES.register(Stage::drawMobs);
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("slop_testbed", "rolls"),
                FabricLoader.getInstance().getModContainer("slop_testbed").orElseThrow(),
                ResourcePackActivationType.NORMAL);
        Trial.register();
        if (script.contains("trial rope") && !DartTrial.ENABLED)
            WorldRenderEvents.AFTER_ENTITIES.register(RopeTrial::draw);
        WorldRenderEvents.AFTER_ENTITIES.register(BarrageTake::draw);
        MobActors.register();
        RibbonShots.register();
        Flight.register();
        if (script.contains("film cloth_study "))
            WorldRenderEvents.AFTER_ENTITIES.register(ClothStudy::draw);
        ClientTickEvents.END_WORLD_TICK.register(level -> Stage.tick());
        WorldRenderEvents.START.register(context -> Stage.beforeRender());
        WorldRenderEvents.LAST.register(context -> Stage.lights(context.camera().getPosition()));
        FigureStand.register();
        PavingStand.register();
        ScreenCues.register();
        // Run scripts after combat has sampled the keys and advanced local prediction.
        var shots = ResourceLocation.fromNamespaceAndPath("slop_testbed", "shots");
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(
                net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, shots);
        ClientTickEvents.END_CLIENT_TICK.register(shots, this::tick);
        WorldRenderEvents.END.register(context -> {
            frame();
            Guide.frame(Minecraft.getInstance());
            Hand.frame(Minecraft.getInstance());
        });
    }

    private static String read(String file) {
        try {
            return Files.readString(Path.of(file)).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private boolean playing;

    private void tick(Minecraft game) {
        if (playing) return;
        if (!opened && game.screen instanceof TitleScreen) {
            opened = true;
            open(game);
        }
        MinecraftServer server = game.getSingleplayerServer();
        if (server == null || game.player == null || game.level == null) {
            return;
        }
        if (waited >= 0 && !settled(game)) {
            return;
        }
        BiomeShots.tick(game, server);
        // The script waits for the pictures of a biome.
        if (Stage.busy()) return;
        if (!BiomeShots.busy() && !Guide.busy()) {
            tick++;
        }
        Film.tick();
        MobActors.tick();
        Flight.tick(server);
        FireShots.tick(game.player);
        Keys.tick();
        Hand.tick();
        Guide.tick(game);
        for (int id : others) {
            if (game.level.getEntity(id) instanceof RemotePlayer other) {
                move(other);
            }
        }
        server.execute(this::friends);
        server.execute(() -> Walk.tick(server));
        String step = BiomeShots.busy() || Guide.busy() ? null : steps.remove(tick);
        if (step != null) {
            step.lines().forEach(line -> run(game, server, line));
        }
        ReactionStage.tick(tick);
        // Vanilla sends daylight once a second. Keep a time lapse smooth between those packets.
        if (dayTicks > 0 && tick - daySince <= dayTicks) {
            long day = dayStart + (long) (dayEnd - dayStart) * (tick - daySince) / dayTicks;
            game.level.setDayTime(-day);
            server.execute(() -> server.overworld().setDayTime(day));
        }
        if (measuring != null && tick >= measureUntil) {
            report();
        }
        if (!freePlay
                && !playing
                && steps.isEmpty()
                && measuring == null
                && !Film.busy()
                && !BiomeShots.busy()
                && !Guide.busy()) {
            game.stop();
        }
    }

    /** Whether the script can go on, as no chunk came for two seconds and all of them are built. */
    private boolean settled(Minecraft game) {
        int now = game.level.getChunkSource().getLoadedChunksCount();
        quiet = now == chunks && game.levelRenderer.hasRenderedAllSections() ? quiet + 1 : 0;
        chunks = now;
        if (quiet < QUIET_TICKS && ++waited < LONGEST_WAIT) {
            return false;
        }
        LOGGER.info(
                "settled after {} ticks: {} chunks, {}",
                waited,
                chunks,
                game.levelRenderer.getSectionStatistics());
        waited = -1;
        return true;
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
                "measured {}: {} frames, median {} ms, mean {} ms, processor {} ms a frame, of that"
                        + " {} ms on the thread that draws",
                measuring,
                frames.size(),
                frames.isEmpty() ? 0 : frames.get(frames.size() / 2),
                mean,
                cpu,
                (drawingTime() - drawnBefore) / 1e6 / Math.max(1, frames.size()));
        // What the effects engine itself took of that.
        LOGGER.info("measured {}: {}", measuring, FxStats.report());
        frames.clear();
        measuring = null;
    }

    private void run(Minecraft game, MinecraftServer server, String line) {
        if (line.startsWith("wire ")) {
            delay(game, Long.parseLong(line.split(" ")[1]));
            return;
        }
        if (line.equals("freeplay")) {
            freePlay = true;
            return;
        }
        if (line.startsWith("packs ") || line.startsWith("land ") || line.startsWith("reopen ")) {
            return; // read before the world is made
        }
        if (line.equals("play dart") && DartTrial.ENABLED) {
            if (!DartView.is(game.player.getMainHandItem()))
                throw new IllegalStateException("Missing practice dart");
            LOGGER.info("Dart practice ready at {}", game.player.position());
            // A longer verification script can continue from this same checkpoint.
            playing = steps.isEmpty();
            return;
        }
        if (Film.run(game, line)
                || PavingStand.run(line)
                || MobActors.run(game, line)
                || ScreenCues.run(game, line)
                || FilmSet.run(game, server, line)
                || Echo.run(game, line)
                || FireShots.run(line)
                || Trial.run(game, line)
                || RibbonShots.run(game, line)
                || Flight.run(server, friends, line)
                || FigureStand.run(game, line)
                || Keys.run(game, line)
                || Hand.run(game, line)
                || Guide.run(line)
                || Walk.run(server, line)
                || PackSteps.run(game, server, line, friends::get, others)
                || BiomeShots.run(game, server, line)) {
            return;
        }
        if (line.equals("settle")) {
            waited = 0;
            quiet = 0;
        } else if (line.startsWith("daylight ")) {
            String[] span = line.split(" ");
            dayStart = Integer.parseInt(span[1]);
            dayEnd = Integer.parseInt(span[2]);
            dayTicks = Integer.parseInt(span[3]);
            daySince = tick;
        } else if (line.startsWith("measure ")) {
            String[] parts = line.split(" ");
            measuring = parts[1];
            measureUntil = tick + Integer.parseInt(parts[2]);
            lastFrame = 0;
            cpuBefore = processorTime();
            drawnBefore = drawingTime();
            FxStats.reset();
            // As fast as it can, or the wait for the next frame hides the difference.
            game.options.framerateLimit().set(260);
            game.options.enableVsync().set(false);
        } else if (line.startsWith("menu ")) {
            int items = Integer.parseInt(line.substring(5));
            server.execute(() -> openMenu(server.getPlayerList().getPlayers().getFirst(), items));
        } else if (line.startsWith("choices ")) {
            int active = Integer.parseInt(line.substring(8));
            server.execute(
                    () -> ChoiceShots.show(server.getPlayerList().getPlayers().getFirst(), active));
        } else if (line.startsWith("wheel ")) {
            long window = game.getWindow().getWindow();
            var scroll = GLFW.glfwSetScrollCallback(window, null);
            GLFW.glfwSetScrollCallback(window, scroll);
            scroll.invoke(window, 0, Double.parseDouble(line.substring(6)));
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
        } else if (line.startsWith("distance ")) {
            // In chunks, as in the video settings.
            game.options.renderDistance().set(Integer.valueOf(line.substring(9)));
            // The server sends no more chunks than the player's game has asked for.
            game.options.broadcastOptions();
        } else if (line.startsWith("boxes ")) {
            game.getEntityRenderDispatcher().setRenderHitBoxes(line.endsWith("on"));
        } else if (line.startsWith("reaction ")) {
            ReactionStage.command(game, others.getLast(), line, tick);
        } else if (line.startsWith("other ")) {
            String[] parts = line.split(" ");
            addPlayer(
                    game,
                    Double.parseDouble(parts[1]),
                    Double.parseDouble(parts[2]),
                    Float.parseFloat(parts[3]),
                    parts[4].equals("slim") ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE,
                    line.contains(" cape"));
            if (line.endsWith(" left")) {
                ((RemotePlayer) game.level.getEntity(others.getLast()))
                        .setMainArm(HumanoidArm.LEFT);
            }
        } else if (line.startsWith("body ")) {
            String[] parts = line.substring(5).split(" ");
            body = parts.length < 3 ? new String[0] : parts;
            bodySince = tick;
            BodyMoves.when(ResourceLocation.parse("slop_testbed:others"), 1000, this::bodyOf);
        } else if (line.startsWith("pose ")) {
            pose = line.substring(5);
        } else if (line.startsWith("hold ")) {
            boolean down = line.endsWith(" 1");
            switch (line.split(" ")[1]) {
                case "sneak" -> game.options.keyShift.setDown(down);
                case "sprint" -> game.options.keySprint.setDown(down);
                case "jump" -> game.options.keyJump.setDown(down);
                case "back" -> game.options.keyDown.setDown(down);
                default -> game.options.keyUp.setDown(down);
            }
        } else if (line.startsWith("act ")) {
            String[] parts = line.split(" ");
            int kind = Integer.parseInt(parts[1]);
            int part = Integer.parseInt(parts[2]);
            float ticks = Float.parseFloat(parts[3]);
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            for (int id : others) {
                ServerPlayNetworking.send(player, new ActionMessage(id, kind, part, ticks, 0, 1));
            }
        } else if (line.startsWith("players ")) {
            showPlayers(game, Integer.parseInt(line.substring(8)));
        } else if (line.equals("close")) {
            game.player.closeContainer();
        } else if (line.equals("inventory")) {
            game.setScreen(new InventoryScreen(game.player));
        } else if (line.startsWith("pack ")) {
            // Reloads in the background, which takes some seconds.
            String pack = "file/" + line.split(" ")[1];
            List<String> packs = new ArrayList<>(game.getResourcePackRepository().getSelectedIds());
            packs.remove(pack);
            if (line.endsWith(" on")) {
                packs.add(pack);
            }
            game.getResourcePackRepository().setSelected(packs);
            game.reloadResourcePacks();
        } else if (line.startsWith("screenkey ")) {
            // A key for the open screen, by GLFW's number.
            if (game.screen != null) {
                game.screen.keyPressed(Integer.parseInt(line.substring(10)), 0, 0);
            }
        } else if (line.startsWith("chat ")) {
            // A command as the player types it, so that the answer shows in their chat.
            game.player.connection.sendCommand(line.substring(5));
        } else if (line.equals("pause")) {
            game.pauseGame(false);
        } else if (line.equals("save graves")) {
            GraveEvents.TIME_UP.register((all, grave) -> true);
        } else if (line.startsWith("duels ")) {
            int count = Integer.parseInt(line.substring(6));
            server.execute(() -> duels(server, count));
        } else if (line.startsWith("friend ")) {
            server.execute(() -> join(server, line.split(" ")));
        } else if (line.startsWith("helps ")) {
            String[] parts = line.split(" ");
            server.execute(() -> {
                helper = parts[1];
                helps = Integer.parseInt(parts[2]);
            });
        } else if (line.startsWith("smiths ")) {
            String[] parts = line.split(" ");
            server.execute(() ->
                    smith(
                            friends.get(parts[1]),
                            server.getPlayerList().getPlayers().getFirst(),
                            ResourceLocation.parse(parts[2])));
        } else if (line.startsWith("shoots ")) {
            server.execute(() -> Casting.attack(friends.get(line.split(" ")[1])));
        } else if (line.startsWith("vigil ")) {
            server.execute(() ->
                    Vigils.run(server.getPlayerList().getPlayers().getFirst(), line.split(" ")));
        } else if (line.startsWith("friend_vigil ")) {
            // The friend's name comes second, as in the other steps with one.
            String[] parts = line.split(" ", 3);
            server.execute(
                    () -> Vigils.run(friends.get(parts[1]), ("vigil " + parts[2]).split(" ")));
        } else if (line.equals("steady") || line.equals("steady daylight")) {
            Film.daylight = line.endsWith(" daylight");
            Film.steady = true;
            game.options.damageTiltStrength().set(0.0);
            game.options.bobView().set(false);
            game.options.fovEffectScale().set(0.0);
            game.options.gamma().set(1.0);
        } else if (line.startsWith("friend_swing ") || line.startsWith("friend_hits ")) {
            // Send the same two messages as the owner of a legacy weapon. The
            // server still checks timing, reach, damage and the held stack.
            server.execute(() -> {
                var args = line.split(" ");
                var friend = friends.get(args[1]);
                friend.setYRot(0);
                friend.setYHeadRot(0);
                friend.setYBodyRot(0);
                if (args[0].equals("friend_swing")) {
                    if (!Swings.attack(friend, 1, 0)) LOGGER.warn("Swing refused for {}", args[1]);
                } else {
                    var ids =
                            friend
                                    .serverLevel()
                                    .getEntitiesOfClass(
                                            Zombie.class, friend.getBoundingBox().inflate(3))
                                    .stream()
                                    .map(Zombie::getId)
                                    .toList();
                    if (!Swings.hits(friend, 1, ids)) LOGGER.warn("Hits refused for {}", args[1]);
                }
            });
        } else if (line.startsWith("boss_trial ")) {
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                String[] args = line.split(" ");
                if (args[1].equals("cue")) BossTrial.cue(player, args[2]);
                else BossTrial.strike(player, args[2]);
            });
        } else if (line.equals("clear_reach_foes")) {
            // Remove only staged opponents. Killing one creates a false hurt flash.
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                for (var foe :
                        player.serverLevel()
                                .getEntitiesOfClass(
                                        Zombie.class,
                                        player.getBoundingBox().inflate(30),
                                        z -> z.getTags().contains("reach_foe"))) foe.discard();
            });
        } else if (line.equals("zombie_strike")
                || line.equals("mob_strike")
                || line.equals("golem_strike")) {
            boolean golem = line.equals("golem_strike");
            // Stage the real melee call on cue, without waiting for a random target choice.
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var nearby =
                        player.serverLevel()
                                .getEntitiesOfClass(
                                        net.minecraft.world.entity.Mob.class,
                                        player.getBoundingBox().inflate(3),
                                        mob ->
                                                (golem
                                                                ? mob
                                                                        instanceof
                                                                        net.minecraft.world.entity
                                                                                .animal.IronGolem
                                                                : line.equals("mob_strike")
                                                                        || mob instanceof Zombie)
                                                        && mob.isAlive()
                                                        && mob.isWithinMeleeAttackRange(player)
                                                        && mob.hasLineOfSight(player));
                if (nearby.size() != 1) {
                    LOGGER.warn("Expected one mob in melee range, found {}", nearby.size());
                    return;
                }
                var attacker = nearby.getFirst();
                attacker.swing(InteractionHand.MAIN_HAND);
                attacker.doHurtTarget(player);
            });
        } else if (line.startsWith("ability ")) {
            // As its key would, which another part of the game reads.
            if (!OwnMove.ability(Integer.parseInt(line.substring(8)), Steering.NONE)) {
                LOGGER.warn("error: no ability began for {}", line);
            }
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

    @Nullable
    private BodyMoves.Move bodyOf(Player player) {
        int place = others.indexOf(player.getId());
        if (place < 0 || body.length == 0) {
            return null;
        }
        // The first with the second, the third with the fourth.
        int with = place ^ 1;
        return new BodyMoves.Move(
                ResourceLocation.parse(body[place % 2]),
                tick - bodySince,
                Double.parseDouble(body[2]),
                with < others.size() ? player.level().getEntity(others.get(with)) : null);
    }

    /** What their own games would do: let them live on, and use what they point at. */
    private void friends() {
        friends.values().removeIf(ServerPlayer::isRemoved);
        friends.values().forEach(ServerPlayer::doTick);
        if (!duels.isEmpty()) fight();
        ServerPlayer friend = friends.get(helper);
        // A held key acts again every four ticks.
        if (helps > 0 && helps-- % 4 == 0 && friend != null) {
            ServerPlayer player = friend.server.getPlayerList().getPlayers().getFirst();
            friend.lookAt(EntityAnchorArgument.Anchor.EYES, player.position());
            UseEntityCallback.EVENT
                    .invoker()
                    .interact(friend, friend.level(), InteractionHand.MAIN_HAND, player, null);
        }
    }

    private static void smith(ServerPlayer friend, ServerPlayer player, ResourceLocation shape) {
        BlockHitResult hit = (BlockHitResult) player.pick(8, 0, false);
        friend.lookAt(
                EntityAnchorArgument.Anchor.EYES, hit.getBlockPos().above().getBottomCenter());
        friend.setYBodyRot(friend.getYRot());
        friend.openMenu(
                player.level()
                        .getBlockState(hit.getBlockPos())
                        .getMenuProvider(player.level(), hit.getBlockPos()));
        friend.containerMenu.getSlot(0).setByPlayer(player.getInventory().removeItemNoUpdate(0));
        if (!Smithing.choose(
                friend, new Smithing.Choose(friend.containerMenu.containerId, shape, true))) {
            LOGGER.warn("error: {} can't shape {}", friend.getScoreboardName(), shape);
        }
    }

    private record Duel(ServerPlayer player, Husk target, Vec3 mark) {}

    private final List<Duel> duels = new ArrayList<>();
    private int elapsed;
    private int blows;
    private long work;

    /** duels N gives N friends the player's weapons and one training dummy each. */
    private void duels(MinecraftServer server, int count) {
        ServerPlayer owner = server.getPlayerList().getPlayers().getFirst();
        for (int i = 0; i < count; i++) {
            String name = "Duel" + i;
            int x = (i % 5 - 2) * 3;
            int z = -4 * (i / 5);
            join(
                    server,
                    new String[] {"friend", name, Integer.toString(x), "-60", Integer.toString(z)});
            ServerPlayer player = friends.get(name);
            player.setYRot(0);
            player.setYHeadRot(0);
            player.setYBodyRot(0);
            player.setItemSlot(EquipmentSlot.MAINHAND, owner.getMainHandItem().copy());
            player.setItemSlot(EquipmentSlot.OFFHAND, owner.getOffhandItem().copy());
            Husk target = new Husk(EntityType.HUSK, server.overworld());
            target.setNoAi(true);
            target.setSilent(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            target.setHealth(1000);
            target.moveTo(x, -60, z + 1.55, 180, 0);
            server.overworld().addFreshEntity(target);
            duels.add(new Duel(player, target, target.position()));
        }
    }

    private void fight() {
        long begin = System.nanoTime();
        for (int i = 0; i < duels.size(); i++) {
            Duel duel = duels.get(i);
            if (Weapon.of(duel.player).isPresent()) {
                press(duel, i);
                continue;
            }
            int phase = elapsed - i % 16;
            if (phase < 0) continue;
            int number = 1 + phase / 16;
            if (phase % 16 == 0) {
                duel.target.setPos(duel.mark);
                if (duel.target.getHealth() < 200) duel.target.setHealth(1000);
                duel.target.setDeltaMovement(Vec3.ZERO);
                Swings.attack(duel.player, number, 0);
            } else if (phase % 16 == 2) {
                float before = duel.target.getHealth();
                Swings.hits(duel.player, number, List.of(duel.target.getId()));
                if (duel.target.getHealth() < before) blows++;
            }
        }
        work += System.nanoTime() - begin;
        if (++elapsed % 160 == 0) {
            LOGGER.info(
                    "Duels: {} hits in 160 ticks, {} ms per tick inside fight",
                    blows,
                    work / 160e6);
            blows = 0;
            work = 0;
        }
    }

    /**
     * A weapon with moves goes through its combo again and again. Presses that come early do
     * nothing.
     */
    private void press(Duel duel, int at) {
        if (elapsed < at) return;
        if (elapsed % 40 == at) {
            duel.target.setPos(duel.mark);
            duel.player.teleportTo(duel.mark.x, duel.mark.y, duel.mark.z - 1.55);
        }
        // A blow falls between two of these, unlike a swing's.
        if (duel.target.getHealth() < duel.target.getMaxHealth()) {
            blows++;
            duel.target.setHealth(duel.target.getMaxHealth());
        }
        for (var kind : List.of(InputMessage.Kind.PRESS, InputMessage.Kind.RELEASE)) {
            PlayerMoves.input(duel.player, new InputMessage(1, kind, Steering.NONE.code()));
        }
    }

    /** A player whom nobody steers. Unlike {@code players}, the server knows them. */
    private void join(MinecraftServer server, String[] parts) {
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(
                                UUID.nameUUIDFromBytes(parts[1].getBytes(StandardCharsets.UTF_8)),
                                parts[1]),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        server.overworld(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(
                Double.parseDouble(parts[2]),
                Double.parseDouble(parts[3]),
                Double.parseDouble(parts[4]));
        friends.put(parts[1], player);
    }

    /** Only in this game: the server knows nothing of them. */
    private void showPlayers(Minecraft game, int count) {
        for (int id : others) {
            game.level.removeEntity(id, Entity.RemovalReason.DISCARDED);
        }
        others.clear();
        for (int i = 0; i < count; i++) {
            PlayerSkin.Model arms = i % 2 == 0 ? PlayerSkin.Model.WIDE : PlayerSkin.Model.SLIM;
            addPlayer(game, (i % 5 - 2) * 1.6, -(i / 5) * 1.6, 0, arms, false);
        }
    }

    private void addPlayer(
            Minecraft game, double x, double z, float turned, PlayerSkin.Model arms, boolean cape) {
        RemotePlayer other = new Other(game, profile(others.size(), arms), cape);
        // Far from the numbers the server gives.
        other.setId(-1000 - others.size());
        other.absMoveTo(x, -60, z, turned, 0);
        other.setYHeadRot(turned);
        other.setYBodyRot(turned);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot != EquipmentSlot.BODY) {
                other.setItemSlot(slot, game.player.getItemBySlot(slot).copy());
            }
        }
        game.level.addEntity(other);
        others.add(other.getId());
    }

    private void move(RemotePlayer other) {
        other.setPose(pose.equals("sneak") ? Pose.CROUCHING : Pose.STANDING);
        if (pose.equals("walk")) {
            // As if they walked, but on the spot.
            other.walkAnimation.update(0.9F, 0.4F);
            double yaw = Math.toRadians(other.getYRot());
            other.xo = other.getX() + 0.2 * Math.sin(yaw);
            other.zo = other.getZ() - 0.2 * Math.cos(yaw);
        } else if (pose.equals("swing") && tick % 10 == 0) {
            other.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** Shows the second layer of their skin, and a cape if asked for one. */
    private static final class Other extends RemotePlayer {
        private static final ResourceLocation CAPE =
                ResourceLocation.withDefaultNamespace("textures/block/red_wool.png");

        private final boolean cape;

        private Other(Minecraft game, GameProfile profile, boolean cape) {
            super(game.level, profile);
            this.cape = cape;
            entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 127);
        }

        @Override
        public PlayerSkin getSkin() {
            PlayerSkin skin = super.getSkin();
            return cape
                    ? new PlayerSkin(
                            skin.texture(),
                            skin.textureUrl(),
                            CAPE,
                            skin.elytraTexture(),
                            skin.model(),
                            skin.secure())
                    : skin;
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

    /** Everything here runs on the thread that draws. */
    private static long drawingTime() {
        return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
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

    /** The script's lines that begin with this word, without it. */
    private List<String> asked(String word) {
        return steps.values().stream()
                .flatMap(String::lines)
                .filter(line -> line.startsWith(word + " "))
                .map(line -> line.substring(word.length() + 1))
                .toList();
    }

    /** Switches packs on and brings those of {@code run/shots/datapacks} into the new world. */
    private WorldDataConfiguration packs(Minecraft game, String world) {
        List<String> packs = new ArrayList<>(List.of("vanilla", "fabric"));
        asked("packs").forEach(line -> packs.addAll(List.of(line.split(","))));
        if (asked("biome").stream().anyMatch(id -> id.startsWith("slop_biomes_example:"))) {
            packs.add("slop_biomes:example");
        }
        Path from = Path.of(System.getProperty("slop.shots.folder"), "datapacks");
        Path to = game.gameDirectory.toPath().resolve("saves/" + world + "/datapacks");
        for (String pack : packs) {
            if (pack.startsWith("file/")) {
                copy(from.resolve(pack.substring(5)), to.resolve(pack.substring(5)));
            }
        }
        return new WorldDataConfiguration(
                new DataPackConfig(packs, List.of()), FeatureFlags.DEFAULT_FLAGS);
    }

    private static void copy(Path from, Path to) {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path file : files.toList()) {
                Path copy = to.resolve(from.relativize(file).toString());
                if (Files.isDirectory(file)) {
                    Files.createDirectories(copy);
                } else {
                    Files.createDirectories(copy.getParent());
                    Files.copy(file, copy);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void open(Minecraft game) {
        String saved = System.getProperty("slop.shots.world", "");
        if (saved.isEmpty())
            saved =
                    asked("reopen").stream()
                            .filter(name -> name.matches("shots-[0-9]+"))
                            .findFirst()
                            .orElse("");
        if (!saved.isEmpty()) {
            game.createWorldOpenFlows().openWorld(saved, game::stop);
            return;
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        boolean land = !asked("land").isEmpty();
        boolean biomes = land || !asked("biome").isEmpty();
        if (biomes) {
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        }
        String world = "shots-" + System.currentTimeMillis();
        game.createWorldOpenFlows()
                .createFreshLevel(
                        world,
                        new LevelSettings(
                                "shots",
                                GameType.CREATIVE,
                                false,
                                Difficulty.NORMAL,
                                true,
                                rules,
                                biomes || !asked("packs").isEmpty()
                                        ? packs(game, world)
                                        : WorldDataConfiguration.DEFAULT),
                        new WorldOptions(
                                land ? Long.parseLong(asked("land").getFirst()) : 1, land, false),
                        registries ->
                                registries
                                        .registryOrThrow(Registries.WORLD_PRESET)
                                        .getHolderOrThrow(
                                                biomes ? WorldPresets.NORMAL : WorldPresets.FLAT)
                                        .value()
                                        .createWorldDimensions(),
                        game.screen);
    }
}
