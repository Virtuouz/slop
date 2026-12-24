package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** Draws the further models in a boss's arena. */
final class PropRenderer extends EntityRenderer<BossProp> {
    private final EntityRendererProvider.Context context;
    private final Map<String, LookRenderer<BossProp>> looks = new HashMap<>();

    PropRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.context = context;
    }

    @Nullable
    private LookRenderer<BossProp> look(BossProp prop) {
        BossKind kind = Bosses.kind(prop.kindName());
        Look look = kind == null ? null : kind.looks().get(prop.look());
        return look == null
                ? null
                : looks.computeIfAbsent(
                        prop.kindName() + "/" + prop.look(),
                        key ->
                                LookRenderer.create(
                                        context,
                                        prop.getType(),
                                        kind.name(),
                                        kind.width(),
                                        kind.height(),
                                        look));
    }

    @Override
    public void render(
            BossProp prop,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        LookRenderer<BossProp> renderer = look(prop);
        if (renderer == null) {
            return;
        }
        pose.pushPose();
        // GeckoLib turns and sizes only living things.
        pose.mulPose(
                Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, prop.yRotO, prop.getYRot())));
        pose.scale(prop.size(), prop.size(), prop.size());
        renderer.render(prop, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BossProp prop) {
        LookRenderer<BossProp> renderer = look(prop);
        return renderer == null
                ? MissingTextureAtlasSprite.getLocation()
                : renderer.getTextureLocation(prop);
    }
}
