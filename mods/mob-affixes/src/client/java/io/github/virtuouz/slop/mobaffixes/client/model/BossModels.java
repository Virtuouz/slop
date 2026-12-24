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
                                    "burnout", 3F,
                                    "enrage", 1F)),
                    new Look(
                            "gravelord",
                            1.2F,
                            Map.of(
                                    "cleave", 0.6F,
                                    "raise_dead", 2F,
                                    "chain_drag", 1.5F,
                                    "grasping_dead", 1.5F,
                                    "stone_falls", 1F,
                                    "stone_lift", 1.5F,
                                    "unburdened_cleave", 0.6F,
                                    "enrage", 1F)),
                    new Look(
                            "bone_sovereign",
                            1.2F,
                            Map.of(
                                    "aimed_arrow", 1F,
                                    "royal_guard", 2F,
                                    "arrow_rain", 1.5F,
                                    "soul_lance", 1.5F,
                                    "bone_prison", 1.5F,
                                    "collapse", 1F,
                                    "rebuild", 1.5F,
                                    "rebuild_cracked", 4F,
                                    "enrage", 1F)),
                    new Look(
                            "silk_tyrant",
                            1.2F,
                            Map.ofEntries(
                                    Map.entry("slash", 0.5F),
                                    Map.entry("web_pounce", 1.5F),
                                    Map.entry("silk_spit", 1F),
                                    Map.entry("silk_lash", 1.5F),
                                    Map.entry("ambush", 1F),
                                    Map.entry("ambush_drop", 1.5F),
                                    Map.entry("cocoon_spin", 1.5F),
                                    Map.entry("cocoon_heal", 0.2F),
                                    Map.entry("cocoon_torn", 0.4F),
                                    Map.entry("cocoon_rise", 0.4F),
                                    Map.entry("cocoon_burst", 0.1F),
                                    Map.entry("enrage", 1F))),
                    new Look(
                            "void_herald",
                            1.1F,
                            Map.of(
                                    "swipe", 0.5F,
                                    "veil", 1.5F,
                                    "void_pull", 1.5F,
                                    "void_gaze", 1.5F,
                                    "rift_orbs", 1F,
                                    "eye_seals", 0.4F,
                                    "eye_opens", 0.8F,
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
                                    "relight", 1.2F,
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
                                    "price_paid", 0.3F,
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
