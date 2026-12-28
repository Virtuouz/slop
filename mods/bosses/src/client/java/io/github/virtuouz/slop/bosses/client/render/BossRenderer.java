package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.client.move.BossMoves;
import io.github.virtuouz.slop.bosses.client.move.MoveLight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Draws one kind of boss, with the model of the look it wears. */
final class BossRenderer extends EntityRenderer<Boss> {
    private final Map<String, LookRenderer<Boss>> looks = new HashMap<>();

    BossRenderer(EntityRendererProvider.Context context, BossKind kind) {
        super(context);
        // Made anew with every resource reload, which is also when files are looked for again.
        BossMoves.forget();
        kind.looks()
                .forEach((name, look) ->
                        looks.put(
                                name,
                                LookRenderer.create(
                                        context,
                                        Bosses.type(kind.name()),
                                        kind.name(),
                                        kind.width(),
                                        kind.height(),
                                        look)));
    }

    private LookRenderer<Boss> look(Boss boss) {
        return looks.getOrDefault(boss.look(), looks.get(""));
    }

    @Override
    public void render(
            Boss boss,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (boss.isGone()) {
            return;
        }
        if (CelophaneLight.applies(boss)) {
            CelophaneLight.render(
                    boss,
                    buffers,
                    light,
                    lit -> look(boss).render(boss, yaw, partialTick, pose, buffers, lit));
        } else {
            look(boss).render(boss, yaw, partialTick, pose, buffers, light);
        }
        MoveLight.draw(boss, pose, buffers, partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(Boss boss) {
        return look(boss).getTextureLocation(boss);
    }
}
