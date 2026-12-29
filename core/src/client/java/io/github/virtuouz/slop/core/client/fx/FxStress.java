package io.github.virtuouz.slop.core.client.fx;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.impl.fx.StressRequest;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

final class FxStress {
    private static final long WARMUP = 2_000_000_000L;
    private static final long SAMPLE = 8_000_000_000L;
    private static final ParticleStatus[] DETAILS = ParticleStatus.values();
    @Nullable private static FxStress active;

    private final ClientLevel world;
    private final ThreadMXBean clock = ManagementFactory.getThreadMXBean();
    private final StressReport report = new StressReport();
    private long[] times = new long[4096];
    private int index = -1;
    private long began, first, last, cpu, uploads;
    private int frames;
    private boolean broken;

    private FxStress(ClientLevel world) {
        this.world = world;
    }

    static void register() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(game -> cancel());
        ClientPlayNetworking.registerGlobalReceiver(
                StressRequest.TYPE,
                (request, context) -> {
                    Minecraft game = context.client();
                    if (request.stop()) {
                        cancel();
                        say("Effects stress stopped.");
                    } else if (active != null) {
                        say("Already running. Use /slop effect stress stop to cancel.");
                    } else if (game.level != null) {
                        active = new FxStress(game.level);
                        try {
                            var window = game.getWindow();
                            window.setFramerateLimit(Options.UNLIMITED_FRAMERATE_CUTOFF);
                            window.updateVsync(false);
                            int seconds =
                                    (int) ((WARMUP + SAMPLE) / 1_000_000_000L)
                                            * DETAILS.length
                                            * StressScenes.ALL.size();
                            say(
                                    "Effects stress takes about "
                                            + seconds / 60
                                            + " min "
                                            + seconds % 60
                                            + " s. Stay still. Use /slop effect stress stop to cancel.");
                        } catch (RuntimeException error) {
                            fail(error);
                        }
                    }
                });
    }

    private static void say(String line) {
        Minecraft.getInstance().gui.getChat().addMessage(Component.literal(line));
    }

    static void cancel() {
        if (active != null) {
            active = null;
            Minecraft game = Minecraft.getInstance();
            var window = game.getWindow();
            try {
                window.setFramerateLimit(game.options.framerateLimit().get());
                window.updateVsync(game.options.enableVsync().get());
            } finally {
                FxClient.removeSamples();
            }
            SlopCore.LOGGER.info(
                    "Effects stress cleared, {} effects remain. Restored FPS limit {} and VSync {}",
                    FxClient.count(),
                    window.getFramerateLimit(),
                    game.options.enableVsync().get());
        }
    }

    static void check(Minecraft game) {
        if (active != null
                && (active.world != game.level
                        || game.player == null
                        || game.isPaused()
                        || !game.player.isAlive())) {
            cancel();
            say("Effects stress cancelled.");
        }
    }

    static void failed() {
        if (active != null) active.broken = true;
    }

    static ParticleStatus detail(ParticleStatus normal) {
        return active == null || active.index < 0
                ? normal
                : DETAILS[active.index / StressScenes.ALL.size()];
    }

    static long cpuTime() {
        return active == null || active.first == 0 ? 0 : active.clock.getCurrentThreadCpuTime();
    }

    static void spent(long before) {
        if (active != null && active.first != 0) active.cpu += cpuTime() - before;
    }

    static void uploaded() {
        if (active != null) active.uploads++;
    }

    static void frame(WorldRenderContext context) {
        if (active == null) return;
        try {
            if (active.world != context.world()) {
                cancel();
                return;
            }
            active.advance(context, System.nanoTime());
        } catch (RuntimeException | IOException | FxMistake error) {
            fail(error);
        }
    }

    private static void fail(Exception error) {
        cancel();
        say("Effects stress failed. See the log.");
        SlopCore.LOGGER.error("Effects stress failed", error);
    }

    // At world start the previous frame, including display waits and any ticks, is complete.
    private void advance(WorldRenderContext context, long now) throws FxMistake, IOException {
        if (broken) throw new IllegalStateException("A stress layer failed");
        if (index >= 0) {
            if (now - began < WARMUP) return;
            if (first == 0) {
                first = last = now;
                cpu = uploads = frames = 0;
                return;
            }
            if (frames == times.length) times = Arrays.copyOf(times, frames * 2);
            times[frames++] = now - last;
            last = now;
            if (now - first < SAMPLE) return;
            report.add(index, uploads, Arrays.copyOf(times, frames), cpu);
        } else if (!clock.isCurrentThreadCpuTimeSupported() || !clock.isThreadCpuTimeEnabled()) {
            cancel();
            say("Effects stress needs thread CPU timing enabled in Java.");
            return;
        }
        FxClient.removeSamples();
        int total = DETAILS.length * StressScenes.ALL.size();
        if (++index == total) {
            cancel();
            report.finish();
            return;
        }
        var scene = StressScenes.ALL.get(index % StressScenes.ALL.size());
        scene.play(world, context.camera());
        Minecraft.getInstance()
                .gui
                .setOverlayMessage(
                        Component.literal(
                                "Effects "
                                        + (index + 1)
                                        + "/"
                                        + total
                                        + " • "
                                        + detail(ParticleStatus.ALL)
                                        + " • "
                                        + scene.name()),
                        false);
        first = 0;
        began = System.nanoTime();
    }
}
