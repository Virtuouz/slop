package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.impl.weapon.chainsaber.ChainSaber;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.mixin.client.rendering.LivingEntityRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Sample sockets inside the player render, after the guard and action have blended. */
public final class SaberLinks implements ChainSaber.Display {
    @Override
    public void install() {
        if (Minecraft.getInstance() == null) {
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED
                    .register(client -> install());
            return;
        }
        Minecraft.getInstance()
                .execute(() -> {
                    // Root travel advances the walk counter. Do not change the pose
                    // being blended into midway through a planted saber stroke.
                    var previous = MovePoses.guardPose;
                    MovePoses.guardPose =
                            (p, partial) -> {
                                var base = previous.sample(p, partial);
                                if (base != null
                                        || !MovePoses.shows(p)
                                        || !p.onGround()
                                        || p.isUsingItem()
                                        || p.isCrouching()
                                        || !BuiltInRegistries.ITEM
                                                .getKey(p.getMainHandItem().getItem())
                                                .toString()
                                                .equals("slop_weapons:chain_saber")) return base;
                                // Keep combat ready through the catch, even if the last
                                // opponent died while the walk counter was still active.
                                WaitingPose.contact(p);
                                if (p.walkAnimation.speed(partial) <= .05f)
                                    return WaitingPose.sample(p, partial);
                                return io.github.virtuouz.slop.combat.impl.pose.Waiting.opening(
                                        Clips.get(
                                                net.minecraft.resources.ResourceLocation.parse(
                                                        "slop_combat:chain_saber/main")),
                                        Bodies.side(p));
                            };
                    Set<PlayerRenderer> known = Collections.newSetFromMap(new WeakHashMap<>());
                    WorldRenderEvents.START.register(ctx -> {
                        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
                        for (var player : ctx.world().players()) {
                            if (dispatcher.getRenderer(player) instanceof PlayerRenderer renderer
                                    && known.add(renderer)) attach(renderer);
                        }
                    });
                });
    }

    @SuppressWarnings("unchecked")
    private static void attach(PlayerRenderer renderer) {
        var layers =
                (LivingEntityRendererAccessor<
                                AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>)
                        (Object) renderer;
        layers.callAddFeature(new Links(renderer));
    }

    private static final class Links
            extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Links(PlayerRenderer renderer) {
            super(renderer);
        }

        private PoseStack hand(HumanoidArm arm) {
            var m = new PoseStack();
            getParentModel().translateToHand(arm, m);
            m.mulPose(Axis.XP.rotationDegrees(-90));
            m.mulPose(Axis.YP.rotationDegrees(180));
            m.translate((arm == HumanoidArm.LEFT ? -1 : 1) / 16., .125, -.625);
            return m;
        }

        private Vec3 socket(PoseStack stack, Vector3f point) {
            return new Vec3(stack.last().pose().transformPosition(new Vector3f(point)));
        }

        @Override
        public void render(
                PoseStack pose,
                MultiBufferSource buffers,
                int light,
                AbstractClientPlayer p,
                float walk,
                float pace,
                float partial,
                float age,
                float yaw,
                float pitch) {
            var stack = p.getMainHandItem();
            if (!BuiltInRegistries.ITEM
                    .getKey(stack.getItem())
                    .toString()
                    .equals("slop_weapons:chain_saber")) return;
            var side = p.getMainArm();
            boolean left = side == HumanoidArm.LEFT;
            var context =
                    left
                            ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                            : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            var m = hand(side);
            var guide = socket(m, ThirdPerson.FIST);
            var rear = socket(hand(side.getOpposite()), ThirdPerson.FIST);
            ThirdPerson.holdItem(
                    getParentModel(),
                    p,
                    stack,
                    context,
                    side,
                    m,
                    buffers,
                    Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            var end = socket(m, ItemGrip.of(p, stack, context, left).grip());
            var out = buffers.getBuffer(RenderType.lines());
            span(out, pose.last(), rear, guide);
            span(out, pose.last(), guide, end);
        }
    }

    private static void span(VertexConsumer out, PoseStack.Pose pose, Vec3 start, Vec3 end) {
        double distance = start.distanceTo(end);
        if (distance < .005) return;
        int count = Math.max(1, (int) Math.round(distance * 8));
        Vec3 a = start, axis = new Vec3(1, 0, 0);
        for (int i = 1; i <= count; i++) {
            // Model Y points down. Reverse the common curve's vertical sag.
            Vec3 sag =
                    WeaponActions.chain(
                            start,
                            end,
                            distance + .055 * Math.max(0, 1 - distance / 2),
                            i / (double) count);
            Vec3 linear = start.lerp(end, i / (double) count);
            Vec3 b = linear.scale(2).subtract(sag);
            Vec3 dir = b.subtract(a).normalize();
            if (Math.abs(dir.dot(axis)) > .98)
                axis = Math.abs(dir.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
            Vec3 cross = dir.cross(axis).normalize();
            axis = cross.cross(dir);
            Vec3 w = (i % 2 == 0 ? axis : cross).scale(.039);
            Vec3 u = a.lerp(b, .18), v = a.lerp(b, .82);
            Vec3[] ring = {a, u.add(w), v.add(w), b, v.subtract(w), u.subtract(w), a};
            for (int j = 0; j < 6; j++) {
                Vec3 normal = ring[j + 1].subtract(ring[j]).normalize();
                int color = j < 3 ? 0xff555e69 : 0xff222433;
                for (int k = j; k <= j + 1; k++) {
                    var x = ring[k];
                    out.addVertex(pose, (float) x.x, (float) x.y, (float) x.z)
                            .setColor(color)
                            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
                }
            }
            a = b;
        }
    }
}
