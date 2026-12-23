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
                                    "lunge", 1.5F,
                                    "magma_breath", 1.5F,
                                    "ember_spit", 1F,
                                    "fissure", 1.5F,
                                    "enrage", 1F)),
                    new Look(
                            "gravelord",
                            1.2F,
                            Map.of(
                                    "cleave", 0.6F,
                                    "raise_dead", 2F,
                                    "chain_drag", 1.5F,
                                    "grave_breath", 1.5F,
                                    "nail_volley", 1F,
                                    "grasping_dead", 1.5F,
                                    "enrage", 1F)),
                    new Look(
                            "bone_sovereign",
                            1.2F,
                            Map.of(
                                    "aimed_arrow", 1F,
                                    "royal_guard", 2F,
                                    "arrow_rain", 1.5F,
                                    "soul_lance", 1.5F,
                                    "wraith_volley", 1F,
                                    "bone_prison", 1.5F,
                                    "enrage", 1F)),
                    new Look(
                            "silk_tyrant",
                            1.2F,
                            Map.of(
                                    "slash", 0.5F,
                                    "web_pounce", 1.5F,
                                    "silk_spit", 1F,
                                    "silk_lash", 1.5F,
                                    "venom_volley", 1F,
                                    "broodburst", 2F,
                                    "enrage", 1F)),
                    new Look(
                            "void_herald",
                            1.1F,
                            Map.of(
                                    "swipe", 0.5F,
                                    "veil", 1.5F,
                                    "void_pull", 1.5F,
                                    "void_gaze", 1.5F,
                                    "rift_orbs", 1F,
                                    "umbral_rifts", 1.5F,
                                    "enrage", 1F)),
                    new Look(
                            "hexmother",
                            1.15F,
                            Map.of(
                                    "potion_bolt", 0.8F,
                                    "triple_hex", 2F,
                                    "smoke_step", 0.5F,
                                    "lantern_ray", 1.5F,
                                    "crow_swarm", 1F,
                                    "witch_bog", 1.5F,
                                    "enrage", 1F)),
                    new Look(
                            "archsummoner",
                            1.25F,
                            Map.of(
                                    "fang_line", 1F,
                                    "dark_congregation", 2.5F,
                                    "iron_halo", 1F,
                                    "crimson_verdict", 1.5F,
                                    "grimoire_pages", 1F,
                                    "blood_sigil", 2F,
                                    "enrage", 1F)));

    private BossModels() {}

    public static void register() {
        VisibleBosses.setFactory(context ->
                ALL.stream()
                        .collect(
                                Collectors.toMap(
                                        Look::title, look -> new BossRenderer(context, look))));
    }
}
