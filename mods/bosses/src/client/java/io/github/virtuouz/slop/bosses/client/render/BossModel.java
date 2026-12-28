package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.client.move.BossMoves;
import io.github.virtuouz.slop.bosses.client.move.MoveClip;
import io.github.virtuouz.slop.bosses.client.move.MoveScene;
import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** The files of one look. */
@SuppressWarnings("deprecation") // the methods it wants instead only call these
final class BossModel extends GeoModel<BossAnimatable> {
    // Bones that turn to whom the boss looks at. No animation may move them.
    private static final List<String> HEAD_BONES = List.of("look", "head_look");

    private final BossFiles files;
    @Nullable private final Trails trails;
    // A missing animation is searched for every time, and several are asked for every frame.
    private final Map<String, Boolean> animations = new HashMap<>();
    private final Map<String, Map<String, BoneAnimation>> moved = new HashMap<>();

    // What the combat engine's moves need of it.
    @Nullable private BossMoves.Model moves;
    private final Map<String, MoveClip> clips = new HashMap<>();

    /**
     * @param trails what comes after its animations, or null if nothing does
     */
    BossModel(BossFiles files, @Nullable Trails trails) {
        this.files = files;
        this.trails = trails;
    }

    @Override
    public ResourceLocation getModelResource(BossAnimatable boss) {
        PlayerSkin skin = viewer();
        return files.viewerSkin() && skin != null && skin.model() == PlayerSkin.Model.SLIM
                ? files.slimModel()
                : files.model();
    }

    @Override
    public ResourceLocation getTextureResource(BossAnimatable boss) {
        PlayerSkin skin = viewer();
        return files.viewerSkin() && skin != null ? skin.texture() : files.texture();
    }

    @Override
    public ResourceLocation getAnimationResource(BossAnimatable boss) {
        return files.animations();
    }

    /** The skin of whoever looks, which the game has a default for until theirs is loaded. */
    @Nullable
    private static PlayerSkin viewer() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : player.getSkin();
    }

    /**
     * The animation to play for a name at a stage, or null if the model has none of them. See
     * {@link Look}.
     */
    @Nullable
    String animation(BossAnimatable boss, String name, int stage) {
        for (String candidate : Look.animationNames(name, stage)) {
            if (animations.computeIfAbsent(candidate, key -> getAnimation(boss, key) != null)) {
                return candidate;
            }
        }
        // The arrival goes by either name, and one without a way to get up again arrives anew.
        return switch (name) {
            case "revive" -> animation(boss, "spawn", stage);
            case "spawn" -> animation(boss, "arrival", stage);
            default -> null;
        };
    }

    /** Whether each animation bends into the next, see {@link SmoothJoins}. */
    boolean joinsSmoothly() {
        return getBone(SmoothJoins.MARK).isPresent();
    }

    /** The bones an animation moves, by name, or none for one it doesn't have. */
    Map<String, BoneAnimation> moved(BossAnimatable boss, String name) {
        return name.isEmpty()
                ? Map.of()
                : moved.computeIfAbsent(
                        name,
                        key -> {
                            Animation animation = getAnimation(boss, key);
                            return animation == null
                                    ? Map.of()
                                    : Arrays.stream(animation.boneAnimations())
                                            .collect(
                                                    Collectors.toMap(
                                                            BoneAnimation::boneName, bone -> bone));
                        });
    }

    /** Whether two animations it has move a bone in common. */
    boolean shareBones(BossAnimatable boss, String first, String second) {
        Set<String> moved =
                Arrays.stream(getAnimation(boss, first).boneAnimations())
                        .map(BoneAnimation::boneName)
                        .collect(Collectors.toSet());
        return Arrays.stream(getAnimation(boss, second).boneAnimations())
                .anyMatch(bone -> moved.contains(bone.boneName()));
    }

    @Override
    public void setCustomAnimations(
            BossAnimatable animatable, long id, AnimationState<BossAnimatable> state) {
        if (!holdsHead(state)) {
            turnHead(state);
        }
        if (joinsSmoothly()) {
            animatable.smooth(
                    id, getAnimationProcessor().getRegisteredBones(), state.getAnimationTick());
        }
        // Aiming reckons from the pose. Even a dying one's hands have to let go of what they
        // pointed at.
        if (state.getData(DataTickets.ENTITY) instanceof Boss boss) {
            if (boss.kind().name().equals("aveline") && animatable.blending(id)) {
                supportPoints();
            }
            Aim.apply(this, boss, files.drawScale(), state.getPartialTick());
            if (moves == null) {
                moves =
                        new BossMoves.Model(
                                name -> getBone(name).orElse(null),
                                name ->
                                        clips.computeIfAbsent(
                                                name, key -> new MoveClip(moved(animatable, key))),
                                MoveScene::of);
            }
            BossMoves.pose(
                    boss,
                    moves,
                    getAnimationProcessor().getRegisteredBones(),
                    state.getPartialTick());
        }
        // What hangs on the body comes after all that moves it.
        if (trails != null) {
            animatable.trail(
                    id,
                    trails,
                    state.getData(DataTickets.ENTITY),
                    files.drawScale(),
                    state.getPartialTick());
        }
    }

    // A stride can end anywhere. Blending the angles straightens the knees between
    // two valid poses. The hips and the separately animated shaft rise together.
    private void supportPoints() {
        GeoBone left = getBone("tip_left").orElse(null);
        GeoBone right = getBone("tip_right").orElse(null);
        GeoBone hips = getBone("hips").orElse(null);
        GeoBone shaft = getBone("scythe").orElse(null);
        if (left != null && right != null && hips != null && shaft != null) {
            supportPoints(left, right, hips, shaft);
        }
    }

    static void supportPoints(GeoBone left, GeoBone right, GeoBone hips, GeoBone shaft) {
        // The points are two pixels wide in the fourfold model. Allow for their diagonal.
        float lift = 1.6F - Math.min(Aim.height(left), Aim.height(right));
        if (lift > 0) {
            hips.setPosY(hips.getPosY() + lift);
            shaft.setPosY(shaft.getPosY() + lift);
        }
    }

    /** Whether it looks nowhere: dying, or down where its animation holds the head. */
    private static boolean holdsHead(AnimationState<BossAnimatable> state) {
        // Bosses and their followers, not the further models in an arena.
        if (!(state.getData(DataTickets.ENTITY) instanceof LivingEntity living)
                || living.isDeadOrDying()
                || living instanceof Animated shown && shown.isDying()) {
            return true;
        }
        return living instanceof Boss boss
                && boss.kind().weak().headStill()
                && (boss.isWeak() || boss.animation().equals("weak_end"));
    }

    private void turnHead(AnimationState<BossAnimatable> state) {
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        for (String name : HEAD_BONES) {
            getBone(name)
                    .ifPresent(bone -> {
                        bone.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
                        bone.setRotY(data.netHeadYaw() * Mth.DEG_TO_RAD);
                    });
        }
    }
}
