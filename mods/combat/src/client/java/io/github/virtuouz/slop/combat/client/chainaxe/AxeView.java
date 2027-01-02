package io.github.virtuouz.slop.combat.client.chainaxe;

import com.google.gson.JsonParser;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import io.github.virtuouz.slop.combat.impl.weapon.chainaxe.ChainAxe;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draw the iron head on the live end, independently of the hand pivot. */
public final class AxeView implements ChainAxe.View {
    private static final ResourceLocation ITEM = ResourceLocation.parse("slop_weapons:chain_axe");
    private boolean jump;
    private final List<float[]> boxes = new ArrayList<>();

    private void read(Minecraft game) {
        var file =
                ResourceLocation.parse(
                        "slop_weapons:weapon_models/chain_axe/metal/axe_head.geo.json");
        var asset = game.getResourceManager().getResource(file);
        if (asset.isEmpty()) return;
        try (var reader = asset.get().openAsReader()) {
            var bones =
                    JsonParser.parseReader(reader)
                            .getAsJsonObject()
                            .getAsJsonArray("minecraft:geometry")
                            .get(0)
                            .getAsJsonObject()
                            .getAsJsonArray("bones");
            for (var bone : bones) {
                var form = bone.getAsJsonObject();
                if (!form.get("name").getAsString().equals("f11_form")) continue;
                for (var e : form.getAsJsonArray("cubes")) {
                    float[] p = new float[6];
                    for (int i = 0; i < 3; i++) {
                        p[i] = e.getAsJsonObject().getAsJsonArray("origin").get(i).getAsFloat();
                        p[i + 3] =
                                p[i]
                                        + e.getAsJsonObject()
                                                .getAsJsonArray("size")
                                                .get(i)
                                                .getAsFloat();
                    }
                    boxes.add(p);
                }
            }
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    @Override
    public void register() {
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            boolean down = game.options.keyJump.isDown();
            if (down
                    && !jump
                    && game.player != null
                    && io.github.virtuouz.slop.combat.impl.weapon.Tether.of(game.player) == null
                    && game.screen == null) {
                var seen = ClientRuns.of(game.player.getId());
                if (seen != null
                        && seen.move().getPath().startsWith("chain_axe/")
                        && Set.of("climb", "pull", "chop", "brace", "rest")
                                .contains(seen.run().node())) {
                    var keys = new Steering(StepWay.BACK, OwnMove.steering().across());
                    OwnMove.send(InputMessage.Kind.PRESS, keys, 0);
                    OwnMove.send(InputMessage.Kind.RELEASE, keys, 0);
                }
            }
            jump = down;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (ctx.consumers() == null || ctx.matrixStack() == null) return;
            float dt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
            for (var player : ctx.world().players()) {
                var seen = ClientRuns.of(player.getId());
                if (player.isInvisible()
                        || !BuiltInRegistries.ITEM
                                .getKey(player.getMainHandItem().getItem())
                                .equals(ITEM)) continue;
                boolean active = seen != null && seen.move().getPath().startsWith("chain_axe/");
                if (player == ctx.camera().getEntity() && !ctx.camera().isDetached()) continue;
                double time = active ? seen.now(dt) : 0;
                Vec3 eye =
                        active
                                ? seen.at("blade", Vec3.ZERO, time)
                                : player.getRopeHoldPosition(dt).add(0, -.16, 0);
                Vec3 tip =
                        active
                                ? seen.at("tip", Vec3.ZERO, time)
                                : eye.add(player.getLookAngle().scale(.2));
                if (eye == null || tip == null) continue;
                Vec3 dir = tip.subtract(eye).normalize();
                for (var end : Cables.view(player)) {
                    if (end.slot() != 0 || ctx.world().getGameTime() - end.tick() > 4) continue;
                    var point =
                            end.before()
                                    .lerp(
                                            end.point(),
                                            ctx.world().getGameTime() - end.tick() > 1 ? 1 : dt);
                    dir = point.subtract(player.getEyePosition(dt)).normalize();
                    eye = point.subtract(dir.scale(.35));
                }
                if (boxes.isEmpty()) read(Minecraft.getInstance());
                var pose = ctx.matrixStack();
                var at = eye.subtract(ctx.camera().getPosition());
                pose.pushPose();
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(Axis.YP.rotation((float) Math.atan2(-dir.z, dir.x)));
                pose.mulPose(Axis.ZP.rotation((float) Math.asin(Math.clamp(dir.y, -1, 1))));
                // In the iron source the honed edge lies at negative local X.
                pose.mulPose(Axis.YP.rotation((float) Math.PI));
                float scale = 1.3f / 32;
                pose.scale(scale, scale, scale);
                var out = ctx.consumers().getBuffer(RenderType.debugQuads());
                for (float[] b : boxes) {
                    for (int i = 0; i < FACES.length; i++) {
                        int color = b[5] - b[2] < 1.5 ? 0xff929da4 : COLORS[i];
                        for (int mask : FACES[i])
                            out.addVertex(
                                            pose.last(),
                                            b[(mask & 1) * 3],
                                            b[1 + ((mask >> 1) & 1) * 3],
                                            b[2 + ((mask >> 2) & 1) * 3])
                                    .setColor(color);
                    }
                }
                pose.popPose();
            }
        });
    }

    private static final int[][] FACES = {
        {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}
    };
    private static final int[] COLORS = {
        0xff485265, 0xff455469, 0xff253045, 0xff788498, 0xff374052, 0xff818fa3
    };
}
