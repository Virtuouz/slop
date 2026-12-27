package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.mob.LookMotion;
import io.github.virtuouz.slop.mobaffixes.mob.LookNames;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jetbrains.annotations.Nullable;

/**
 * The models: those of the titled minibosses, listed here, and the tier looks, which the resource
 * packs list. A mob with neither looks like its normal self.
 */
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
                                    "relight", 0.25F,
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

    /**
     * A title's boss model, and what a mob of a lower tier needs when it borrows it.
     *
     * @param standIns its moves that look most like what the normal mob does
     */
    record Title(Look look, Map<String, String> standIns, Map<String, LookSpec.Anchor> anchors) {
        private static Map<String, LookSpec.Part> parts(String title, boolean toned) {
            Map<String, LookSpec.Part> parts = new HashMap<>(PARTS.getOrDefault(title, Map.of()));
            if (toned) {
                parts.putAll(TONED_PARTS.getOrDefault(title, Map.of()));
            }
            return parts;
        }

        /**
         * @param toned drawn for a tier below the bosses: without the glow, and showing what the
         *     normal mob does and holds
         */
        LookSpec spec(boolean toned) {
            String name = look.title();
            return new LookSpec(
                    !toned,
                    LookSpec.geo("entity/" + name),
                    LookSpec.image(name),
                    List.of(LookSpec.animation("entity/" + name)),
                    look.size(),
                    0.6F,
                    !toned,
                    look.strikes(),
                    Map.of(),
                    Map.of(),
                    parts(name, toned),
                    null,
                    toned ? standIns : Map.of(),
                    toned ? anchors : Map.of(),
                    LookMotion.USUAL);
        }
    }

    private static final Map<String, Map<String, String>> STAND_INS =
            Map.of(
                    "walking_cataclysm", Map.of("attack", "headbutt"),
                    "gravelord", Map.of("attack", "cleave"),
                    "bone_sovereign", Map.of("draw_bow", "aimed_arrow"),
                    "silk_tyrant", Map.of("attack", "slash"),
                    "void_herald", Map.of("attack", "swipe", "angry", "enrage"),
                    "archsummoner", Map.of("cast", "dark_congregation"));

    // Held things, for boss models that were drawn without bones for them.
    private static final Map<String, Map<String, LookSpec.Anchor>> ANCHORS =
            Map.of(
                    "gravelord",
                    Map.of("item_right", new LookSpec.Anchor("forearm_right", 0, -9, -1)),
                    "bone_sovereign",
                    Map.of("item_right", new LookSpec.Anchor("forearm_right", 0, -9, -1)),
                    "void_herald",
                    Map.of(
                            "item_right", new LookSpec.Anchor("hand_right", 0, -3, 0),
                            "carried_block", new LookSpec.Anchor("body", 0, 4, -10)),
                    "hexmother",
                    Map.of("item_right", new LookSpec.Anchor("hand_right", 0, -2, 0)),
                    "archsummoner",
                    Map.of("item_right", new LookSpec.Anchor("hand_right", 0, -2, 0)));

    // What a boss's own model has that only shows now and then: the spider's cocoon, in her weak
    // state.
    private static final Map<String, Map<String, LookSpec.Part>> PARTS =
            Map.of(
                    "silk_tyrant",
                    Map.of("playing_cocoon", new LookSpec.Part(List.of("shell"), List.of())));

    // What it needs besides when a lower tier borrows it. A skeleton with a sword or nothing has no
    // bow of spine.
    private static final Map<String, Map<String, LookSpec.Part>> TONED_PARTS =
            Map.of(
                    "bone_sovereign",
                    Map.of("holding_bow", new LookSpec.Part(List.of("bow"), List.of())));

    private static final Map<String, Title> TITLES =
            ALL.stream()
                    .collect(
                            Collectors.toMap(
                                    Look::title,
                                    look ->
                                            new Title(
                                                    look,
                                                    STAND_INS.getOrDefault(look.title(), Map.of()),
                                                    ANCHORS.getOrDefault(look.title(), Map.of()))));

    private BossModels() {}

    public static void register() {
        VisibleBosses.setFactory(Renderers::new);
    }

    /** Made again with every resource reload, and each renderer the first time it is needed. */
    private static final class Renderers implements VisibleBosses.Models {
        private final EntityRendererProvider.Context context;
        private final LookFiles files;
        private final Map<String, BossRenderer> made = new HashMap<>();
        // Asked for several times a frame for every mob, so each answer is kept.
        private final Map<String, BossRenderer> looks = new HashMap<>();

        Renderers(EntityRendererProvider.Context context) {
            this.context = context;
            files = new LookFiles(context.getResourceManager());
        }

        @Override
        @Nullable
        public EntityRenderer<?> title(String title) {
            Title boss = TITLES.get(title);
            return boss == null ? null : renderer(title, () -> boss.spec(false));
        }

        @Override
        public EntityRenderer<?> look(String look) {
            return looks.computeIfAbsent(look, this::find);
        }

        @Override
        @Nullable
        public EntityRenderer<?> ownLook(String look) {
            return files.isFinished(look) ? look(look) : null;
        }

        private BossRenderer find(String look) {
            Title boss = TITLES.get(LookNames.bossModel(look));
            Optional<String> found = LookNames.resolve(look, files::has);
            if (found.isPresent()) {
                return renderer(found.get(), () -> files.spec(found.get(), boss));
            }
            // No look yet, so it borrows the boss model, toned down below boss tier.
            boolean toned = !LookNames.tier(look).isMiniboss();
            String name = boss.look().title();
            return renderer(toned ? name + "#toned" : name, () -> boss.spec(toned));
        }

        private BossRenderer renderer(String key, Supplier<LookSpec> spec) {
            return made.computeIfAbsent(key, k -> new BossRenderer(context, spec.get()));
        }
    }
}
