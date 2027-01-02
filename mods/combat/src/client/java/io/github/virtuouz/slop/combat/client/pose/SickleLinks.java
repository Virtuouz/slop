package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.mixin.client.rendering.LivingEntityRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Sample sockets inside the player render, after the guard and action have blended. */
public final class SickleLinks implements io.github.virtuouz.slop.combat.client.effect.Chains.Ends {
    private static final Map<LivingEntity, Matrix4f> torsos = new WeakHashMap<>();

    private record Hands(Vec3 haft, Vec3 guide, Vec3 palm) {}

    private static final Map<net.minecraft.world.entity.player.Player, Hands> sockets =
            new WeakHashMap<>();
    private static final Map<net.minecraft.world.entity.player.Player, Vec3> flying =
            new WeakHashMap<>();

    public SickleLinks() {
        Set<PlayerRenderer> known = Collections.newSetFromMap(new WeakHashMap<>());
        Set<LivingEntityRenderer<?, ?>> measured = Collections.newSetFromMap(new WeakHashMap<>());
        WorldRenderEvents.START.register(ctx -> {
            torsos.clear();
            sockets.clear();
            flying.clear();
            var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            for (var p : ctx.world().players()) {
                if (dispatcher.getRenderer(p) instanceof PlayerRenderer renderer
                        && known.add(renderer)) attach(renderer);
                if (!matches(p)) continue;
                for (var cable : io.github.virtuouz.slop.combat.impl.weapon.Cables.view(p)) {
                    var entity = load(p, cable.start().socket());
                    if (entity != null
                            && dispatcher.getRenderer(entity)
                                    instanceof LivingEntityRenderer<?, ?> r
                            && r.getModel() instanceof HumanoidModel<?>
                            && measured.add(r)) measure(r);
                }
            }
        });
    }

    @Override
    public boolean matches(net.minecraft.world.entity.player.Player p) {
        return BuiltInRegistries.ITEM
                .getKey(p.getMainHandItem().getItem())
                .toString()
                .equals("slop_weapons:chain_sickle");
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
                    .equals("slop_weapons:chain_sickle")) return;
            var side = p.getMainArm();
            boolean left = side == HumanoidArm.LEFT;
            var context =
                    left
                            ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                            : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            var m = hand(side);
            var palm = socket(m, ThirdPerson.FIST);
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
            var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            sockets.put(
                    p,
                    new Hands(
                            eye.add(socket(pose, end.toVector3f())),
                            eye.add(socket(pose, rear.toVector3f())),
                            eye.add(socket(pose, palm.toVector3f()))));
        }
    }

    private static LivingEntity load(net.minecraft.world.entity.player.Player p, String socket) {
        if (!socket.startsWith("load_")) return null;
        return p.level().getEntity(Integer.parseInt(socket.substring(5))) instanceof LivingEntity b
                ? b
                : null;
    }

    @SuppressWarnings("unchecked")
    private static void measure(LivingEntityRenderer<?, ?> r) {
        var renderer = (LivingEntityRenderer<LivingEntity, HumanoidModel<LivingEntity>>) r;
        var layers =
                (LivingEntityRendererAccessor<LivingEntity, HumanoidModel<LivingEntity>>)
                        (Object) renderer;
        layers.callAddFeature(
                new RenderLayer<LivingEntity, HumanoidModel<LivingEntity>>(renderer) {
                    @Override
                    public void render(
                            PoseStack pose,
                            MultiBufferSource out,
                            int light,
                            LivingEntity b,
                            float walk,
                            float pace,
                            float partial,
                            float age,
                            float yaw,
                            float pitch) {
                        pose.pushPose();
                        getParentModel().body.translateAndRotate(pose);
                        torsos.put(b, new Matrix4f(pose.last().pose()));
                        pose.popPose();
                    }
                });
    }

    // Trace from the guide into the actual posed 8 by 12 by 4 torso.
    // End at the first face, including when the upper body leans behind the hips.
    private static Vec3 surface(Matrix4f torso, Vec3 guide) {
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var d = new Matrix4f(torso).invert().transformPosition(guide.subtract(eye).toVector3f());
        float high = .22f;
        d.y -= high;
        float side = Math.max(Math.abs(d.x) * 4, Math.abs(d.z) * 8);
        float cap = d.y < 0 ? -d.y / high : d.y / (.75f - high);
        d.div(Math.max(1, Math.max(side, cap)));
        d.y += high;
        return eye.add(new Vec3(torso.transformPosition(d)));
    }

    private static Vec3 contact(net.minecraft.world.entity.player.Player p) {
        for (var end : io.github.virtuouz.slop.combat.impl.weapon.Cables.view(p)) {
            if (p.level().getGameTime() - end.tick() > 3) continue;
            float u = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            var mob = load(p, end.start().socket());
            if (mob != null) {
                var torso = torsos.get(mob);
                var hands = sockets.get(p);
                Vec3 guide = hands == null ? p.getPosition(u).add(0, 1, 0) : hands.guide;
                if (torso != null) return surface(torso, guide);
                var pos = mob.getPosition(u);
                var near = guide.subtract(pos).multiply(1, 0, 1).normalize();
                return pos.add(0, mob.getBbHeight() * .62, 0)
                        .add(near.scale(.5 * mob.getBbWidth()));
            }
            return end.before().lerp(end.point(), u);
        }
        return null;
    }

    // The blade bites at a fixed world point on a brace. A multipart
    // bounding box can change centre every tick as the boss turns.
    private record Bite(double tick, Vec3 fixed) {}

    private final Map<net.minecraft.world.entity.player.Player, Bite> bites = new WeakHashMap<>();

    @Override
    public Vec3 loose(net.minecraft.world.entity.player.Player p, Vec3 grip) {
        var hook = contact(p);
        var seen = io.github.virtuouz.slop.combat.client.move.ClientRuns.of(p.getId());
        // Server confirmations can advance the predicted run by a tick
        // during a hit. Use the very same clock as the palm and loose item.
        var picture = MovePoses.rendered(p);
        if (hook == null || seen == null || picture == null) {
            bites.remove(p);
        } else {
            double tick = picture.tick();
            boolean braced = seen.node().startsWith("tow_");
            var bite = bites.get(p);
            if (bite == null || tick < bite.tick || braced != (bite.fixed != null)) {
                bite = new Bite(tick, braced ? hook : null);
                bites.put(p, bite);
            }
            // Carry flight velocity into the hook, then peel away before
            // ownership of the haft returns to the hand.
            double mix = Math.clamp(Math.min((tick - bite.tick) / 3, (34 - tick) / 6), 0, 1);
            grip = grip.lerp(braced ? bite.fixed : hook, mix * mix * (3 - 2 * mix));
        }
        // The wrist is still travelling during pickup. Target the rendered
        // fist, which includes the inertial join into the next node.
        var h = sockets.get(p);
        if (picture != null
                && seen != null
                && h != null
                && (seen.node().equals("reap_cut") || seen.node().equals("finish"))) {
            double w = Math.clamp((picture.tick() - 30) / 4, 0, 1);
            grip = grip.lerp(h.palm, w * w * (3 - 2 * w));
        }
        flying.put(p, grip);
        return grip;
    }

    private static Vec3 weight(net.minecraft.world.entity.player.Player p, Vec3 guide) {
        var seen = io.github.virtuouz.slop.combat.client.move.ClientRuns.of(p.getId());
        var rest = guide.add(0, -.32, 0);
        if (seen == null
                || seen.node().startsWith("reap")
                || seen.node().startsWith("tow_")
                || seen.node().equals("finish")) return rest;
        var live = contact(p);
        if (live != null) return live;
        float u = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        var point = seen.at("tip_l", Vec3.ZERO, seen.now(u));
        if (point == null) return rest;
        double blend = Math.clamp((point.distanceTo(guide) - .27) / .32, 0, 1);
        return rest.lerp(point, blend);
    }

    @Override
    public void draw(
            net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx,
            net.minecraft.world.entity.player.Player p) {
        var camera = ctx.camera();
        if (camera.getEntity() == p && !camera.isDetached()) return;
        var h = sockets.get(p);
        if (h == null) return;
        var eye = camera.getPosition();
        draw(
                ctx.consumers(),
                ctx.matrixStack().last(),
                flying.getOrDefault(p, h.haft).subtract(eye),
                h.guide.subtract(eye),
                weight(p, h.guide).subtract(eye));
    }

    private Vec3 mainHand;

    @Override
    public void own(
            net.minecraft.world.entity.player.Player p,
            boolean main,
            Vector3f fist,
            PoseStack stack,
            MultiBufferSource out) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var hand = new Vec3(stack.last().pose().transformPosition(new Vector3f(fist)));
        if (main) {
            mainHand = hand;
            return;
        }
        if (mainHand == null) return;
        var world =
                camera.getPosition().add(new Vec3(camera.rotation().transform(hand.toVector3f())));
        var tip = weight(p, world).subtract(camera.getPosition());
        var grip = flying.get(p);
        draw(
                out,
                new PoseStack().last(),
                grip == null
                        ? mainHand
                        : new Vec3(
                                camera.rotation()
                                        .transformInverse(
                                                grip.subtract(camera.getPosition()).toVector3f())),
                hand,
                new Vec3(camera.rotation().transformInverse(tip.toVector3f())));
    }

    private static final boolean TEST =
            net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("slop_testbed");

    private static void draw(
            MultiBufferSource buffers, PoseStack.Pose pose, Vec3 haft, Vec3 guide, Vec3 head) {
        var out = buffers.getBuffer(RenderType.lines());
        double gap = Math.max(span(out, pose, haft, guide), span(out, pose, guide, head));
        if (TEST) {
            if (!(gap <= .03)) throw new IllegalStateException("Open chain " + gap);
        }
        var iron = buffers.getBuffer(RenderType.debugQuads());
        box(iron, pose, head, .092, .107, 0xff35313c);
        box(iron, pose, head, .104, .059, 0xff93826b);
        box(iron, pose, head, .106, .028, 0xff504959);
    }

    private static void box(
            VertexConsumer out, PoseStack.Pose pose, Vec3 h, double x, double y, int color) {
        for (int[] face :
                new int[][] {
                    {0, 1, 3, 2},
                    {4, 6, 7, 5},
                    {0, 4, 5, 1},
                    {2, 3, 7, 6},
                    {0, 2, 6, 4},
                    {1, 5, 7, 3}
                })
            for (int i : face)
                out.addVertex(
                                pose,
                                (float) (h.x + ((i & 1) == 0 ? -x : x)),
                                (float) (h.y + ((i & 2) == 0 ? -y : y)),
                                (float) (h.z + ((i & 4) == 0 ? -x : x)))
                        .setColor(color);
    }

    private static double span(VertexConsumer out, PoseStack.Pose pose, Vec3 start, Vec3 end) {
        double distance = start.distanceTo(end);
        if (distance < .005) return distance;
        int count = Math.max(1, (int) Math.round(distance * 8));
        Vec3 a = start, axis = new Vec3(1, 0, 0);
        for (int i = 1; i <= count; i++) {
            Vec3 sag =
                    WeaponActions.chain(
                            start,
                            end,
                            distance + .075 * Math.max(0, 1 - distance / 1.55),
                            i / (double) count);
            Vec3 b = sag;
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
                int color = j < 3 ? 0xffc5b899 : 0xff222433;
                for (int k = j; k <= j + 1; k++) {
                    var x = ring[k];
                    out.addVertex(pose, (float) x.x, (float) x.y, (float) x.z)
                            .setColor(color)
                            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
                }
            }
            a = b;
        }
        return Math.max(
                new Vec3(start.toVector3f()).distanceTo(start),
                new Vec3(a.toVector3f()).distanceTo(end));
    }
}
