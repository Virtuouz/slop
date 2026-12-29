package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** Join the two pommels in the same camera space after both hand poses are known. */
public final class FeederCord {
    private static int first;
    private static boolean firstLeft;
    private static boolean own;
    private static Vector3f start;

    private FeederCord() {}

    public static void hand(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers) {
        var main = holder.getMainHandItem();
        var off = holder.getOffhandItem();
        if (!((Zergit.held(main) && Zergit.dagger(holder, off))
                || (Zergit.held(off) && Zergit.dagger(holder, main)))) return;
        var model =
                Minecraft.getInstance()
                        .getItemRenderer()
                        .getModel(stack, holder.level(), holder, holder.getId());
        poses.pushPose();
        model.getTransforms().getTransform(context).apply(left, poses);
        float grip = -.28f - 4.8f / 32 * .707f;
        var end = poses.last().pose().transformPosition(new Vector3f(grip, grip, 0));
        poses.popPose();
        if (start == null
                || first != holder.getId()
                || firstLeft == left
                || own != context.firstPerson()) {
            first = holder.getId();
            firstLeft = left;
            own = context.firstPerson();
            start = end;
            return;
        }
        Vector3f a = start;
        start = null;
        if (a.distanceSquared(end) > 4) return;
        var out = buffers.getBuffer(RenderType.debugQuads());
        // Clear the wearer's legs even when both hands are down.
        float yaw = (float) Math.toRadians(holder.yBodyRot);
        float ahead = own ? 0 : .31f;
        Vector3f sag =
                new Vector3f(
                        -ahead * (float) Math.sin(yaw),
                        own ? -.035f : -.19f,
                        ahead * (float) Math.cos(yaw));
        float radius = own ? .005f : .016f;
        Vector3f last = a;
        for (int i = 1; i <= 16; i++) {
            float t = i / 16f;
            var next = new Vector3f(a).lerp(end, t).fma(4 * t * (1 - t), sag);
            var normal = new Vector3f(next).sub(last);
            if (own) normal.set(-normal.y, normal.x, 0);
            else
                normal.cross(
                        new Vector3f(
                                Minecraft.getInstance()
                                        .gameRenderer
                                        .getMainCamera()
                                        .getLookVector()));
            if (normal.lengthSquared() > 1e-8f) {
                normal.normalize(radius);
                out.addVertex(last.x - normal.x, last.y - normal.y, last.z).setColor(0xff40121d);
                out.addVertex(next.x - normal.x, next.y - normal.y, next.z).setColor(0xff40121d);
                out.addVertex(next.x + normal.x, next.y + normal.y, next.z).setColor(0xffc4665c);
                out.addVertex(last.x + normal.x, last.y + normal.y, last.z).setColor(0xffc4665c);
            }
            last = next;
        }
    }
}
