package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.testbed.mixin.ClientRunsClock;
import io.github.virtuouz.slop.testbed.mixin.PlayerPosesClock;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A take owns the client clock from the first full frame after the command. */
public final class Stage {
    @Nullable private static Stage active;
    private final Scene scene;
    private final StageMobs mobs;
    @Nullable private final SkyBarrage barrage;
    private final String sceneName;
    @Nullable private final OrbitTake orbit;
    @Nullable private final VaultTake vault;
    private final double from;
    private final double until;
    private final File folder;
    private final List<FigureClip> figures = FigureStand.take();
    @Nullable private final StageAudit audit;
    private final List<StageActor> actors = new ArrayList<>();
    private final CameraType previous;
    private final boolean hud;
    private final float originalRate;
    private float rate;
    private long poseClock;
    private long moveClock;
    private boolean started;
    private int frame;
    private int saved;
    private int tick;
    private double time;
    private Scene.View view;

    private Stage(Minecraft game, String[] args) {
        sceneName = args[1];
        scene = Scene.load(sceneName);
        mobs = new StageMobs(game, sceneName);
        orbit = sceneName.equals("s02") ? new OrbitTake() : null;
        vault = sceneName.equals("s07") ? new VaultTake() : null;
        String name = args.length > 2 ? args[2] : args[1];
        if (!name.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException(name);
        from = args.length > 3 ? Double.parseDouble(args[3]) : 0;
        until = args.length > 4 ? Double.parseDouble(args[4]) : scene.end();
        if (!(from >= 0 && until > from && until <= scene.end()))
            throw new IllegalArgumentException("Bad range");
        barrage = args[1].equals("s12") ? new SkyBarrage(!name.endsWith("-clean")) : null;
        folder = Film.folder(name);
        folder.mkdirs();
        audit = args.length > 5 && args[5].equals("audit") ? new StageAudit(folder) : null;
        previous = game.options.getCameraType();
        hud = game.options.hideGui;
        game.options.hideGui = true;
        game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        game.getToasts().clear();
        originalRate = rate = game.getSingleplayerServer().tickRateManager().tickrate();
        int width =
                switch (scene.aspect()) {
                    case "9:16" -> 720;
                    case "4:3" -> 960;
                    default -> 1280;
                };
        int height = width == 720 ? 1280 : 720;
        game.getWindow().setWindowed(width, height);
        game.resizeDisplay();
        view = scene.view(0);
    }

    static void start(Minecraft game, String line) {
        if (active != null) throw new IllegalStateException("Overlapping takes");
        active = new Stage(game, line.split(" +"));
    }

    static void drawOrbit(WorldRenderContext context) {
        if (active != null && active.orbit != null) active.orbit.draw(context, active.frame + 96);
    }

    @Nullable
    static StageAudit audit() {
        return active == null ? null : active.audit;
    }

    static boolean directed(net.minecraft.world.entity.player.Player player) {
        if (active == null) return false;
        for (var actor : active.actors) {
            if (actor.body() != player) continue;
            if (active.audit != null) active.audit.excluded(player);
            return true;
        }
        return false;
    }

    static int frameOf(String scene) {
        return active != null && active.sceneName.equals(scene) ? active.frame : -1;
    }

    public static boolean busy() {
        return active != null;
    }

    static boolean takeNamed(String name) {
        return active != null && active.folder.getName().equals(name);
    }

    static int frameFor(String name) {
        return active != null && active.started && active.sceneName.equals(name)
                ? active.frame
                : -1;
    }

    static boolean cleanTake() {
        return active != null && active.folder.getName().endsWith("-clean");
    }

    static float sceneTick() {
        return (float) active.time;
    }

    public static float roll() {
        return active == null ? 0 : (float) Math.toRadians(active.view.roll());
    }

    public static double fov() {
        return active == null ? 0 : active.view.fov();
    }

    static double timeFor(String name) {
        return active != null && active.sceneName.equals(name) ? active.time : -1;
    }

    static String takeName() {
        return active == null ? "" : active.folder.getName();
    }

    static void figures(WorldRenderContext context) {
        if (active == null) return;
        for (var clip : active.figures) FigureStand.paintFigure(context, clip, (float) active.time);
        if (active.started && active.scene.figures() != null)
            for (var drawing : active.scene.figures())
                if (active.time >= drawing.from())
                    FigureStand.paintFigure(context, drawing.clip(), (float) active.time);
        if (active.vault != null) active.vault.draw(context, (float) (594 + active.time * 1.5));
    }

    static Film.View camera() {
        return new Film.View(active.view.eye(), active.view.at());
    }

    /** Return the exact number of whole ticks needed, then render the residual. */
    public static int advance() {
        Stage take = active;
        Minecraft game = Minecraft.getInstance();
        if (!take.started) {
            // Breathing and trail sampling use absolute client ticks. Give every take
            // the same origin, beyond the startup blends, on this disposable stand.
            take.started = true;
            take.poseClock = PlayerPosesClock.getTicks();
            take.moveClock = ClientRunsClock.getTicks();
            PlayerPosesClock.setTicks(100);
            ClientRunsClock.setTicks(100);
            for (var actor : take.scene.actors()) {
                take.actors.add(
                        new StageActor(
                                game.level,
                                actor,
                                take.scene.seed(),
                                -9000 - take.actors.size(),
                                ClientRuns.now()));
            }
        }
        take.time = take.scene.time(take.frame);
        take.view = take.scene.view(take.time);
        take.rate(take.scene.rate(take.time));
        return (int) Math.floor(take.time) + 1 - take.tick;
    }

    private void rate(float value) {
        if (rate == value) return;
        rate = value;
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> server.tickRateManager().setTickRate(value));
    }

    public static float partial() {
        return (float) (active.time - Math.floor(active.time));
    }

    public static float delta() {
        return active.frame == 0 ? 1 : (float) (active.time - active.scene.time(active.frame - 1));
    }

    static void tick() {
        Stage take = active;
        if (take == null || !take.started) return;
        take.tick++;
        for (StageActor actor : take.actors) actor.tick(take.tick);
    }

    static void drawBarrage(WorldRenderContext context) {
        if (active != null && active.barrage != null)
            active.barrage.draw(context, active.frame + 1073);
    }

    static void drawDistantHits(WorldRenderContext context) {
        double time = timeFor("s09");
        if (time >= 0) DistantPlayers.draw(context, DistantHits.FIRST + (float) (time * 1.5));
    }

    static void lights(Vec3 eye) {
        Stage take = active;
        if (take != null && take.scene.lights() != null)
            CourtRenderer.draw(eye, take.scene.lights(), take.time);
    }

    static void drawMobs(WorldRenderContext context) {
        if (active != null) active.mobs.draw(context, active.frame);
    }

    static void beforeRender() {
        Stage take = active;
        if (take == null) return;
        for (StageActor actor : take.actors) actor.flash(take.time);
    }

    static void drawn(Minecraft game) {
        Stage take = active;
        if (take == null || take.tick == 0) return;
        if (take.audit != null)
            for (var actor : take.actors)
                actor.record(
                        take.audit,
                        take.frame,
                        take.time,
                        take.time >= take.from ? take.saved : -1);
        if (take.time >= take.from) {
            File file = new File(take.folder, String.format(Locale.ROOT, "%05d.png", take.saved++));
            Film.save(game, file, take.scene.letterbox());
        }
        if (take.scene.time(++take.frame) >= take.until) {
            take.actors.forEach(StageActor::remove);
            FigureStand.clearCast();
            PlayerPosesClock.setTicks(take.poseClock + take.tick);
            ClientRunsClock.setTicks(take.moveClock + take.tick);
            take.rate(take.originalRate);
            game.options.setCameraType(take.previous);
            game.options.hideGui = take.hud;
            active = null;
        }
    }
}
