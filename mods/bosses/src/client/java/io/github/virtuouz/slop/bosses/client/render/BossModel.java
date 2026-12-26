package io.github.virtuouz.slop.bosses.client.render;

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
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** The files of one look. */
@SuppressWarnings("deprecation") // the methods it wants instead only call these
final class BossModel extends GeoModel<BossAnimatable> {
    // Bones that turn to whom the boss looks at. No animation may move them.
    private static final List<String> HEAD_BONES = List.of("look", "head_look");

    private final BossFiles files;
    // A missing animation is searched for every time, and several are asked for every frame.
    private final Map<String, Boolean> animations = new HashMap<>();

    BossModel(BossFiles files) {
        this.files = files;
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
        // First: even a dying one's hands have to let go of what they pointed at.
        if (state.getData(DataTickets.ENTITY) instanceof Boss boss) {
            Aim.apply(this, boss, files.drawScale(), state.getPartialTick());
        }
        // Bosses and their followers, not the further models in an arena.
        if (!(state.getData(DataTickets.ENTITY) instanceof LivingEntity living)
                || living.isDeadOrDying()
                || living instanceof Animated shown && shown.isDying()) {
            return;
        }
        if (living instanceof Boss boss
                && boss.kind().weak().headStill()
                && (boss.isWeak() || boss.animation().equals("weak_end"))) {
            return;
        }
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
