package io.github.virtuouz.slop.testbed;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import org.joml.Vector3f;

final class BeamEscapeStand {
    private static FigureClip tint(int color) {
        var p = BeamEscape.RUNNER;
        var colors = new HashMap<>(p.colors());
        colors.replaceAll((part, original) -> color);
        return new FigureClip(p.origin(), p.tracks(), p.parents(), List.of(), colors, Map.of());
    }

    static void draw(WorldRenderContext context, FigureStand stand, int f) {
        boolean dressed = !Stage.takeNamed("s22-clean");
        boolean flash = dressed && f >= 2067 && f <= 2072;
        var stack = context.matrixStack();
        if (flash) {
            // Exposure proxy. Bring the two silhouettes in front of the white card
            // without changing their projected size or the camera path.
            var out = context.consumers().getBuffer(RenderType.beaconBeam(stand.white, false));
            for (int i = 0; i < 4; i++) {
                int u = i == 1 || i == 2 ? 1 : 0;
                int v = i < 2 ? 1 : 0;
                var corner =
                        new Vector3f(4 * u - 2, 2 - 4 * v, -1).rotate(context.camera().rotation());
                out.addVertex(corner.x, corner.y, corner.z)
                        .setColor(0xfffaf9fc)
                        .setUv(u, v)
                        .setLight(LightTexture.FULL_BRIGHT)
                        .setNormal(0, 0, 1);
            }
            stack.pushPose();
            stack.scale(.09f, .09f, .09f);
        } else {
            FigureStand.paintFigure(context, BeamEscape.KNIGHT, f);
        }
        if (dressed && f >= 2016 && f <= 2018)
            FigureStand.paintFigure(context, tint(0x347bff), 2016);
        if (dressed && f >= 2066 && f <= 2079) {
            FigureStand.paintFigure(
                    context, tint(f == 2066 ? 0x100c18 : flash ? 0xe3daff : 0x9c87ce), 2066);
        }
        if (flash) {
            if (f >= 2069) FigureStand.paintFigure(context, tint(0x493458), f);
            stack.popPose();
        } else if (!dressed || f != 2066) {
            FigureStand.paintFigure(context, BeamEscape.RUNNER, f);
        }
    }
}
