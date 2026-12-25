package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Draws one kind of follower, as a boss is drawn. */
final class FollowerRenderer extends EntityRenderer<Follower> {
    private final Map<String, LookRenderer<Follower>> looks = new HashMap<>();

    FollowerRenderer(EntityRendererProvider.Context context, FollowerKind kind) {
        super(context);
        kind.looks()
                .forEach((name, look) ->
                        looks.put(
                                name,
                                LookRenderer.create(
                                        context,
                                        FollowerKinds.type(kind.name()),
                                        kind.name(),
                                        kind.width(),
                                        kind.height(),
                                        look)));
    }

    private LookRenderer<Follower> look(Follower follower) {
        return looks.getOrDefault(follower.look(), looks.get(""));
    }

    @Override
    public void render(
            Follower follower,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        look(follower).render(follower, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Follower follower) {
        return look(follower).getTextureLocation(follower);
    }
}
