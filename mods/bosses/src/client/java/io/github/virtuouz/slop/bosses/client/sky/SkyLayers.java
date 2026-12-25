package io.github.virtuouz.slop.bosses.client.sky;

import io.github.virtuouz.slop.bosses.sky.SkyPane;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * What else is behind a hole in the sky, such as an eye that looks at the player: drawn over the
 * night and behind the falling pieces, and only seen through the hole. A scene names one with
 * {@code layer}.
 */
public final class SkyLayers {
    /** Draws one frame of it, with depth testing on. */
    @FunctionalInterface
    public interface Layer {
        void render(Frame frame);
    }

    /**
     * @param matrix to camera space, for a vertex's position. The origin is the middle of the
     *     break, x is to the right, y up and z toward the player; 1 is from the middle to the end
     *     of the longest cracks. What is behind the sky has a z below 0
     * @param seconds since the sky broke
     */
    public record Frame(Matrix4f matrix, float seconds, float partialTick, SkyPane pane) {}

    private static final Map<ResourceLocation, Layer> LAYERS = new HashMap<>();

    private SkyLayers() {}

    public static void register(ResourceLocation id, Layer layer) {
        LAYERS.put(id, layer);
    }

    static Layer get(ResourceLocation id) {
        return LAYERS.get(id);
    }
}
