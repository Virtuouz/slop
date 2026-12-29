package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.weapons.impl.zergit.BiterMessage;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Two columns on the near side of the body keep both hands' work visible. */
final class BiterView {
    private static final RenderType CALM = texture("biter");
    private static final RenderType FED = texture("fed_biter");
    private static final RenderType WOUND = texture("bite_marks");

    private record View(BiterMessage brood, long start, int arrived) {}

    private static final Map<Integer, Map<UUID, View>> VIEWS = new HashMap<>();

    private BiterView() {}

    private static RenderType texture(String name) {
        return RenderType.entityTranslucentEmissive(
                ResourceLocation.parse("slop_weapons:textures/entity/" + name + ".png"));
    }

    static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> VIEWS.clear());
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> VIEWS.remove(entity.getId()));
        ClientPlayNetworking.registerGlobalReceiver(
                BiterMessage.TYPE,
                (msg, ctx) -> {
                    var owners = VIEWS.computeIfAbsent(msg.body(), id -> new LinkedHashMap<>());
                    var old = owners.get(msg.giver());
                    int before = old == null ? 0 : old.brood.count();
                    if (msg.count() > 0 || msg.fed() || msg.burst() > 0)
                        owners.put(
                                msg.giver(),
                                new View(
                                        msg,
                                        ctx.player().level().getGameTime(),
                                        msg.count() - before));
                    else owners.remove(msg.giver());
                    if (owners.isEmpty()) VIEWS.remove(msg.body());
                });
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
                (gui, delta) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.player == null
                            || !mc.options.getCameraType().isFirstPerson()
                            || mc.options.hideGui) return;
                    var owners = VIEWS.get(mc.player.getId());
                    if (owners == null) return;
                    double clock =
                            (mc.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * .32;
                    int i = 0;
                    for (var view : owners.values()) {
                        var brood = view.brood;
                        var image =
                                ResourceLocation.parse(
                                        "slop_weapons:textures/entity/"
                                                + (brood.fed() ? "fed_biter" : "biter")
                                                + ".png");
                        for (int j = 0; j < brood.count(); j++, i++) {
                            int x =
                                    gui.guiWidth() / 2
                                            + (i % 2 == 0 ? -1 : 1) * (106 + i / 2 % 3 * 18)
                                            - 10;
                            int y =
                                    gui.guiHeight()
                                            - 40
                                            - i / 6 * 21
                                            + (int) (3 * Math.sin(clock + i));
                            gui.blit(image, x, y, 0, 0, 20, 20, 20, 20);
                        }
                    }
                });
        WorldRenderEvents.AFTER_ENTITIES.register(BiterView::draw);
    }

    static ResourceLocation fill(ResourceLocation name, LivingEntity holder) {
        if (holder == null) holder = Minecraft.getInstance().player;
        if (holder == null) return name;
        UUID owner = holder.getUUID();
        boolean some = false;
        for (var owners : VIEWS.values()) {
            var view = owners.get(owner);
            if (view == null || view.brood.count() == 0) continue;
            var nest = view.brood;
            if (nest.fed()) return name.withSuffix("2");
            some = true;
        }
        return some ? name.withSuffix("1") : name;
    }

    private static void draw(WorldRenderContext context) {
        if (VIEWS.isEmpty() || context.consumers() == null || context.matrixStack() == null) return;
        var camera = context.camera();
        var world = context.world();
        float part = context.tickCounter().getGameTimeDeltaPartialTick(false);
        var poses = context.matrixStack();
        var iterator = VIEWS.values().iterator();
        while (iterator.hasNext()) {
            var owners = iterator.next();
            var broods = owners.values().iterator();
            int lane = 0;
            int lanes = owners.size();
            while (broods.hasNext()) {
                var view = broods.next();
                double offset = lane++ - (lanes - 1) * .5;
                var nest = view.brood;
                double age = world.getGameTime() - view.start + part;
                if (nest.count() == 0 && !nest.fed() && age >= 10) {
                    broods.remove();
                    continue;
                }
                var body = world.getEntity(nest.body());
                if (body == null
                        || body.isInvisible()
                        || body == camera.getEntity() && !camera.isDetached()) continue;
                var center = body.getPosition(part).subtract(camera.getPosition());
                if (center.lengthSqr() > 48 * 48) continue;
                double height = body.getBbHeight();
                double width = body.getBbWidth();
                double size = Math.min(.43, Math.max(.18, height * .136));
                // Keep simultaneous broods side by side, including while one bursts.
                if (lanes > 1) size = Math.min(size, (width + .24) / (lanes * 2.2));
                var left = new Vec3(camera.getLeftVector());
                var toward = center.add(0, height * .5, 0).normalize().scale(-width * .77 - .13);
                boolean burst = nest.burst() > 0 && age < 10;
                var origin = nest.from() != 0 && age < 9 ? world.getEntity(nest.from()) : null;
                int count = burst ? nest.burst() : nest.count();
                // Two punctures stay bright for the remainder of the weakness after a bite.
                boolean marks = count == 0 && nest.fed();
                if (marks) count = 2;
                var out =
                        context.consumers()
                                .getBuffer(marks ? WOUND : nest.fed() || burst ? FED : CALM);
                double phase = (body.tickCount + part) * .43;
                for (int i = 0; i < count; i++) {
                    int side = i % 2 == 0 ? 1 : -1;
                    double x = side * Math.min(width * .26, size * .54);
                    double y = height * (.76 - .127 * (i / 2) - .049 * (i % 2));
                    double scale = marks ? .43 : 1 + .06 * Math.sin(phase + i);
                    if (burst) {
                        double t = age / 10;
                        double spread = t < .24 ? 1 - t * 3 : .28 + (t - .24) * 4;
                        x *= spread;
                        y = height * .53 + (y - height * .53) * spread;
                        scale = (1 - t) * (1.2 + Math.sin(t * Math.PI) * 1.4);
                    }
                    Vec3 at =
                            center.add(toward)
                                    .add(left.scale(x + offset * size * 2.2))
                                    .add(0, y + .012 * Math.sin(phase + i * 2), 0);
                    if (origin != null && i >= count - view.arrived) {
                        double t = Math.clamp((age - (i % 5) * .55) / 6, 0, 1);
                        at =
                                origin.getPosition(part)
                                        .subtract(camera.getPosition())
                                        .add(0, origin.getBbHeight() * .6, 0)
                                        .lerp(at, t)
                                        .add(0, 4 * t * (1 - t) * (.48 + .12 * (i % 5)), 0);
                    }
                    poses.pushPose();
                    poses.translate(at.x, at.y, at.z);
                    poses.mulPose(camera.rotation());
                    poses.mulPose(
                            Axis.ZP.rotationDegrees(
                                    (float) (side * (23 + 9 * Math.sin(phase + i)))));
                    float r = (float) (size * scale * .5);
                    vertex(out, poses.last(), -r, -r, 0, 1);
                    vertex(out, poses.last(), r, -r, 1, 1);
                    vertex(out, poses.last(), r, r, 1, 0);
                    vertex(out, poses.last(), -r, r, 0, 0);
                    poses.popPose();
                }
            }
            if (owners.isEmpty()) iterator.remove();
        }
    }

    private static void vertex(
            VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v) {
        out.addVertex(pose, x, y, 0)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 0, 1);
    }
}
