package io.github.virtuouz.slop.vigils.client.journey;

import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/** The looks a journey can have, by name. */
public final class JourneyPictures {
    private static final Map<ResourceLocation, Supplier<JourneyPicture>> ALL = new HashMap<>();

    static {
        register(SlopVigils.id("ash"), AshPicture::new);
        register(SlopVigils.id("rest"), RestPicture::new);
        register(SlopVigils.id("water"), WaterPicture::new);
    }

    private JourneyPictures() {}

    /** Call once, while the player's game starts. Each journey gets one of its own. */
    public static void register(ResourceLocation name, Supplier<JourneyPicture> picture) {
        ALL.put(name, picture);
    }

    /** One nobody knows is shown as nothing. */
    static JourneyPicture make(ResourceLocation name) {
        return ALL.getOrDefault(name, () -> new JourneyPicture() {}).get();
    }
}
