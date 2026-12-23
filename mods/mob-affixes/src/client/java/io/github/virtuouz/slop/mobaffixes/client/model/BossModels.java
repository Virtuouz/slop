package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The titled minibosses that have a model. The rest look like their normal mob. */
public final class BossModels {
    /**
     * @param title the keyword ID, which is also the name of its files
     * @param size how much larger the server makes this mob. The model is drawn at its final size.
     * @param strikes the second at which each move strikes in the animation file
     */
    record Look(String title, float size, Map<String, Float> strikes) {}

    private static final List<Look> ALL =
            List.of(
                    new Look(
                            "walking_cataclysm",
                            1.15F,
                            Map.of(
                                    "headbutt", 0.5F,
                                    "cataclysm", 2F,
                                    "pulse", 1.5F,
                                    "lunge", 1.5F)));

    private BossModels() {}

    public static void register() {
        VisibleBosses.setFactory(context ->
                ALL.stream()
                        .collect(
                                Collectors.toMap(
                                        Look::title, look -> new BossRenderer(context, look))));
    }
}
