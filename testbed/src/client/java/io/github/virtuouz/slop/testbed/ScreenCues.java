package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.Inputs;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A seekable effect track for the film stand. All times on the sheet are 30 Hz frames. */
final class ScreenCues {
    private static final List<String> CONTROLS =
            List.of(
                    "PanX", "PanY", "Rush", "Spin", "PivotX", "PivotY", "Ring", "Wave", "Split",
                    "Grade", "Glow", "Shade", "Top", "Bottom", "Ice", "Threads", "Flash", "Ink");
    private static PostChain chain;
    private static List<FxFile.Layer> layers = List.of();
    private static float frame;
    private static Vec3 origin;
    private static int width, height;

    private ScreenCues() {}

    private record Lens(Map<String, Curve> curves) implements FxKinds.Plan {
        @Override
        public boolean covers() {
            return false;
        }
    }

    static void register() {
        FxKinds.register(
                "slop_testbed:lens",
                keys -> {
                    Map<String, Curve> tracks = new LinkedHashMap<>();
                    for (String control : CONTROLS) {
                        tracks.put(
                                control,
                                keys.curve(control, control.startsWith("Pivot") ? 0.5F : 0));
                    }
                    return new Lens(tracks);
                });
        FxKinds.register("slop_testbed:fracture", Fracture::read);
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (chain != null) frame += 1.5F;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ScreenCues::world);
        WorldRenderEvents.END.register(ScreenCues::finish);
    }

    static boolean run(Minecraft game, String line) {
        if (!line.startsWith("screen ")) return false;
        if (line.equals("screen off")) {
            if (chain != null) chain.close();
            chain = null;
            layers = List.of();
            return true;
        }
        String[] p = line.split(" ");
        var resources = game.getResourceManager();
        var sheet =
                ResourceLocation.fromNamespaceAndPath("slop_testbed", "screen/" + p[1] + ".json");
        try (var reader = resources.openAsReader(sheet)) {
            layers = FxFile.read(sheet.toString(), JsonParser.parseReader(reader)).layers();
            if (chain == null) {
                chain =
                        new PostChain(
                                game.getTextureManager(),
                                resources,
                                game.getMainRenderTarget(),
                                ResourceLocation.fromNamespaceAndPath(
                                        "slop_testbed", "shaders/post/screen.json"));
                width = 0;
            }
        } catch (IOException | FxMistake e) {
            throw new IllegalArgumentException(line, e);
        }
        frame = Float.parseFloat(p[2]);
        origin =
                new Vec3(
                        Double.parseDouble(p[3]),
                        Double.parseDouble(p[4]),
                        Double.parseDouble(p[5]));
        return true;
    }

    private static float now(WorldRenderContext context) {
        return frame + 1.5F * context.tickCounter().getGameTimeDeltaPartialTick(false);
    }

    private static void world(WorldRenderContext context) {
        if (chain == null || context.consumers() == null) return;
        FxDraw draw = new FxDraw();
        draw.buffers = context.consumers();
        draw.world = context.world();
        draw.eye = context.camera().getPosition();
        draw.at = Frame.of(origin, 0);
        draw.time = now(context) / 1.5F;
        draw.in = name -> draw.time * 1.5F;
        for (var layer : layers) {
            if (layer.plan() instanceof Fracture shell) shell.draw(draw);
        }
    }

    private static void finish(WorldRenderContext context) {
        if (chain == null) return;
        var target = Minecraft.getInstance().getMainRenderTarget();
        if (width != target.width || height != target.height) {
            width = target.width;
            height = target.height;
            chain.resize(width, height);
        }
        float at = now(context);
        Inputs inputs = name -> at;
        chain.setUniform("Frame", at);
        for (var layer : layers) {
            if (layer.plan() instanceof Lens lens) {
                lens.curves.forEach((key, value) -> chain.setUniform(key, value.at(inputs)));
            }
        }
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        chain.process(0);
        target.bindWrite(true);
        RenderSystem.enableDepthTest();
    }
}
