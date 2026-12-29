package io.github.virtuouz.slop.bosses.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/**
 * How a boss is drawn: the names of its files in {@code assets/slop_bosses} and how its model is
 * meant to be used.
 *
 * <p><b>Stages.</b> A boss has a stage, from 0, that its fight sets. An animation {@code
 * <name>_<n>} is played for {@code <name>} at stage n; a stage without one uses the next lower, and
 * then plain {@code <name>}. {@link StageBones} show and hide bones by stage.
 *
 * <p><b>The viewer's skin.</b> A look with {@code viewerSkin} wears the skin of whoever looks, so
 * that each player sees their own. Its model is laid out as a player skin, in a 64x64 space, with a
 * second file {@code <model>_slim} for slim arms. The outer layers are the bones {@code hat},
 * {@code jacket}, {@code sleeve_right}, {@code sleeve_left}, {@code trouser_right} and {@code
 * trouser_left}, which are hidden for a player who turned them off.
 *
 * <p><b>Overlay.</b> With one, the model is drawn twice: first without the bones whose names start
 * with {@code over_}, then only those, with the overlay's texture and glowmask.
 *
 * @param model of {@code geo/entity/<model>.geo.json}
 * @param texture of {@code textures/entity/<texture>.png}, not used with {@code viewerSkin}
 * @param animations of {@code animations/entity/<animations>.animation.json}
 * @param viewerSkin drawn with the viewing player's skin
 * @param overlay the second pass's texture, or null for one pass
 * @param drawScale the model is drawn this much larger, such as 0.25 for one made at four times its
 *     size so that its boxes are whole
 * @param stageBones the bones that only some stages show
 * @param deathStages the stages whose bones are shown while it dies, or empty for the one it is in
 * @param walkSpeeds the blocks per second {@code walk} was made for, at scale 1, by stage; empty to
 *     play it as made. A stage beyond the last uses the last
 * @param runSpeeds the same for {@code run}, which is played only if both are given
 */
public record Look(
        String model,
        String texture,
        String animations,
        boolean viewerSkin,
        @Nullable String overlay,
        float drawScale,
        List<StageBones> stageBones,
        List<Integer> deathStages,
        List<Double> walkSpeeds,
        List<Double> runSpeeds) {
    /** Bones whose names start so are left out until {@code hideBone(name, false)} shows them. */
    public static final String EXTRA_BONES = "extra_";

    /** The prefix of the bones that only the overlay draws. */
    public static final String OVERLAY_BONES = "over_";

    private static final Pattern LIFTS = Pattern.compile("lightning_(wave|reach|upbeat)_");
    private static final Pattern CHANGE = Pattern.compile("change_(\\d{1,2})_(\\d{1,2})");

    /**
     * Bones whose names start so are drawn only from one stage to another, with all on them.
     *
     * @param last the last stage that shows them
     */
    public record StageBones(String prefix, int first, int last) {
        public static StageBones from(String prefix, int first) {
            return new StageBones(prefix, first, Integer.MAX_VALUE);
        }

        public static StageBones until(String prefix, int last) {
            return new StageBones(prefix, 0, last);
        }
    }

    /** A model with its texture and animations under the same name. */
    public static Look of(String name) {
        return new Look(
                name, name, name, false, null, 1, List.of(), List.of(), List.of(), List.of());
    }

    /** The viewer's skin, as large as the game draws a player, with an overlay of its own. */
    public static Look viewerSkin(String name) {
        return new Look(
                name,
                name,
                name,
                true,
                name + "_overlay",
                0.9375F,
                List.of(),
                List.of(),
                List.of(),
                List.of());
    }

    /** The same model and animations with another texture. */
    public Look textured(String other) {
        return new Look(
                model,
                other,
                animations,
                viewerSkin,
                overlay,
                drawScale,
                stageBones,
                deathStages,
                walkSpeeds,
                runSpeeds);
    }

    public Look drawn(float scale) {
        return new Look(
                model,
                texture,
                animations,
                viewerSkin,
                overlay,
                scale,
                stageBones,
                deathStages,
                walkSpeeds,
                runSpeeds);
    }

    public Look stages(StageBones... bones) {
        return new Look(
                model,
                texture,
                animations,
                viewerSkin,
                overlay,
                drawScale,
                List.of(bones),
                deathStages,
                walkSpeeds,
                runSpeeds);
    }

    public Look dying(Integer... stages) {
        return new Look(
                model,
                texture,
                animations,
                viewerSkin,
                overlay,
                drawScale,
                stageBones,
                List.of(stages),
                walkSpeeds,
                runSpeeds);
    }

    public Look gaits(List<Double> walk, List<Double> run) {
        return new Look(
                model,
                texture,
                animations,
                viewerSkin,
                overlay,
                drawScale,
                stageBones,
                deathStages,
                walk,
                run);
    }

    /** The model's file for a viewer with slim or wide arms. */
    public String model(boolean slimViewer) {
        return viewerSkin && slimViewer ? model + "_slim" : model;
    }

    /** Whether the bone, with all on it, is left out when these stages are shown. */
    public boolean hides(String bone, int... stages) {
        return stageBones.stream()
                .anyMatch(rule ->
                        bone.startsWith(rule.prefix)
                                && Arrays.stream(stages)
                                        .noneMatch(stage ->
                                                stage >= rule.first && stage <= rule.last));
    }

    /** The stages whose bones are shown now. */
    public int[] shownStages(int stage, String animation, boolean dying) {
        if (dying && !deathStages.isEmpty()) {
            return deathStages.stream().mapToInt(Integer::intValue).toArray();
        }
        Matcher change = CHANGE.matcher(animation);
        return change.matches()
                ? new int[] {Integer.parseInt(change.group(1)), Integer.parseInt(change.group(2))}
                : new int[] {stage};
    }

    /**
     * The same while the animation is still blended in. Its first sizes hide what isn't there yet,
     * but only once it has begun.
     */
    public int[] stagesBefore(int stage, String animation) {
        Matcher change = CHANGE.matcher(animation);
        return new int[] {change.matches() ? Integer.parseInt(change.group(1)) : stage};
    }

    /**
     * Whether a pass draws the bone's own boxes. Its children are asked for themselves.
     *
     * @param overlayPass the second pass
     */
    public boolean draws(String bone, boolean overlayPass) {
        return overlay == null || bone.startsWith(OVERLAY_BONES) == overlayPass;
    }

    /**
     * The ticks over which an animation blends in from what was before. A short one, such as a
     * flinch, has to start at once, or most of it would be lost.
     */
    public static int blendTicks(String animation) {
        // Celophane's lightning: each clip goes on where the one before it ends, but for those that
        // lift her hands out of whatever she did.
        if (animation.startsWith("lightning_")) {
            return LIFTS.matcher(animation).lookingAt() ? 6 : 0;
        }
        return switch (animation) {
            case "hurt", "weak_hurt", "sink", "rise", "dance" -> 0;
            // Morwenna's last form comes out of a pool or a portal, from where nobody saw her.
            case "uppercut", "pool_swipe", "portal_dash" -> 0;
            // So large a body doesn't snap into it.
            case "peel" -> 6;
            default -> 4;
        };
    }

    /**
     * The same, for when it is known what played before. Raised hands that something else needs, or
     * that a blow brings down, take longer to come home than a small change of pose.
     */
    public static int blendTicks(String before, String animation) {
        // A row that ends early, for want of players: no clips are made for that.
        if (animation.startsWith("lightning_down") && !before.startsWith("lightning_lift")) {
            return 6;
        }
        boolean raised = before.startsWith("lightning_") && !before.startsWith("lightning_down");
        return raised && !animation.startsWith("lightning_") ? 12 : blendTicks(animation);
    }

    /** Whether it is laid over what the body does: a shot at a hand that holds Doom. */
    public static boolean isHandHit(String animation) {
        return animation.startsWith("doom_hit_") || animation.startsWith("doom_last_hit_");
    }

    /** What Celophane finishes while Doom goes on, whatever else happens to her hands. */
    public static boolean finishesDuringDoom(String animation) {
        return animation.startsWith("doom_down_")
                || animation.startsWith("doom") && animation.endsWith("_beam_end");
    }

    /** The names to look for, in order, for an animation at a stage. */
    public static List<String> animationNames(String name, int stage) {
        List<String> names = new ArrayList<>();
        for (int at = stage; at >= 0; at--) {
            names.add(name + "_" + at);
        }
        names.add(name);
        return names;
    }

    /** The speed of a gait at a stage, or 0 if none is given. */
    public static double speed(List<Double> speeds, int stage) {
        return speeds.isEmpty() ? 0 : speeds.get(Math.clamp(stage, 0, speeds.size() - 1));
    }
}
