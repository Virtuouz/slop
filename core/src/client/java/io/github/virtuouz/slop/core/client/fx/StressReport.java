package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.platform.GlUtil;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import io.github.virtuouz.slop.core.impl.fx.StressResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class StressReport {
    private static final int COUNT = StressScenes.ALL.size();
    private final List<StressResult> results = new ArrayList<>();
    private final int refresh = Minecraft.getInstance().getWindow().getRefreshRate();
    private boolean possibleCap;
    private final StringBuilder csv =
            new StringBuilder(
                    "particles,scene,frames,total_uploads,fps,mean_ms,p95_ms,p99_ms,cpu_ms_frame,uploads_frame,delta_fps,delta_mean_ms,delta_p95_ms,delta_p99_ms,delta_cpu_ms_frame,delta_uploads_frame,verdict,near_refresh\n");

    void add(int index, long uploads, long[] times, long cpu) {
        StressResult result = StressResult.measure(times, cpu, uploads);
        boolean nearRefresh = StressResult.nearRefresh(times, refresh);
        possibleCap |= nearRefresh;
        results.add(result);
        int row = index % COUNT;
        StressResult delta = result.minus(results.get(index - row));
        csv.append(ParticleStatus.byId(index / COUNT))
                .append(',')
                .append(StressScenes.ALL.get(row).name())
                .append(',')
                .append(times.length)
                .append(',')
                .append(uploads)
                .append(',')
                .append(result.columns())
                .append(',')
                .append(delta.columns())
                .append(',')
                .append(delta.verdict())
                .append(',')
                .append(nearRefresh)
                .append('\n');
    }

    private static String shader() {
        if (!SceneSkies.shaderPack()) return "off";
        try {
            Object name =
                    Class.forName("net.irisshaders.iris.Iris")
                            .getMethod("getCurrentPackName")
                            .invoke(null);
            if (name instanceof String pack && pack.matches("[-a-zA-Z0-9 ._+()]{1,120}"))
                return pack;
        } catch (ReflectiveOperationException ignored) {
            // Iris's public API only tells us whether a pack is on.
        }
        return "on (name unavailable)";
    }

    void finish() throws IOException {
        Minecraft game = Minecraft.getInstance();
        var window = game.getWindow();
        String limits =
                "Window FPS unlimited, VSync off. Refresh "
                        + (refresh > 0 ? refresh + " Hz" : "unknown");
        if (possibleCap) limits += ". Possible driver cap at screen refresh rate.";
        String header =
                "# GPU "
                        + GlUtil.getRenderer()
                        + "\n# "
                        + window.getWidth()
                        + "x"
                        + window.getHeight()
                        + "  render distance "
                        + game.options.getEffectiveRenderDistance()
                        + " chunks  shader "
                        + shader()
                        + "\n# "
                        + limits
                        + "\n";
        String name = "effects-" + System.currentTimeMillis() + ".csv";
        Files.writeString(
                game.gameDirectory.toPath().resolve(name),
                header + csv,
                StandardOpenOption.CREATE_NEW);
        SlopCore.LOGGER.info("Effects stress wrote {} ({} rows), {}", name, results.size(), limits);
        var chat = game.gui.getChat();
        chat.addMessage(Component.literal("Saved " + name));
        chat.addMessage(
                Component.literal("FPS  All / Dec / Min    ")
                        .append(label("no difference"))
                        .append("  ")
                        .append(label("noticeable"))
                        .append("  ")
                        .append(label("too much")));
        for (int row = 0; row < COUNT; row++) {
            MutableComponent line = Component.literal(StressScenes.ALL.get(row).name());
            for (int base = 0; base < results.size(); base += COUNT) {
                int column = 70 + 44 * (base / COUNT);
                line.append(" ".repeat(Math.max(1, (column - game.font.width(line) + 2) / 4)));
                var value = results.get(base + row);
                String verdict = value.minus(results.get(base)).verdict();
                line.append(
                        Component.literal(" " + Math.round(value.fps()) + " ")
                                .withStyle(row == 0 ? ChatFormatting.WHITE : color(verdict)));
                if (base + COUNT < results.size()) line.append(" /");
            }
            if (row == 0) {
                line.append(
                        Component.literal(
                                        possibleCap
                                                ? "  Driver cap? " + refresh + " Hz"
                                                : "  Uncapped, VSync off")
                                .withStyle(
                                        possibleCap ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            }
            chat.addMessage(line);
        }
    }

    private static MutableComponent label(String verdict) {
        return Component.literal(verdict).withStyle(color(verdict));
    }

    private static ChatFormatting color(String verdict) {
        return switch (verdict) {
            case "too much" -> ChatFormatting.RED;
            case "noticeable" -> ChatFormatting.YELLOW;
            default -> ChatFormatting.GREEN;
        };
    }
}
