package io.github.virtuouz.slop.combat.client.camera;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class Sight {
    private static final Matrix4f VIEW = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;

    private Sight() {}

    static void register() {
        WorldRenderEvents.LAST.register(context -> {
            if (ClientSettings.get().combatCamera()) {
                VIEW.set(context.projectionMatrix()).mul(context.positionMatrix());
                camera = context.camera().getPosition();
            }
        });
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        if (!ClientSettings.get().combatCamera()
                || game.options.hideGui
                || game.player == null
                || game.screen != null) {
            return;
        }
        Vec3 mark = CombatCamera.mark();
        if (mark != null && CombatCamera.clear(game.player, camera, mark)) {
            draw(graphics, mark, true);
        }
        if (CombatCamera.shoulder(game)) {
            draw(graphics, aim(game.player, delta.getGameTimeDeltaPartialTick(true)), false);
        }
    }

    /** The first thing on the player's ray, even beyond melee reach. */
    private static Vec3 aim(LocalPlayer player, float partial) {
        Vec3 from = player.getEyePosition(partial);
        Vec3 end = player.pick(64, partial, false).getLocation();
        EntityHitResult hit =
                ProjectileUtil.getEntityHitResult(
                        player,
                        from,
                        end,
                        new AABB(from, end).inflate(1),
                        e -> e.isPickable() && !e.isSpectator(),
                        from.distanceToSqr(end));
        return hit == null ? end : hit.getLocation();
    }

    private static Vector4f project(Vec3 point) {
        Vec3 d = point.subtract(camera);
        return VIEW.transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
    }

    static Vec3 screen(Vec3 point) {
        Vector4f p = project(point);
        double aspect =
                (double) Minecraft.getInstance().getWindow().getWidth()
                        / Minecraft.getInstance().getWindow().getHeight();
        return new Vec3(p.x * aspect / p.w, p.y / p.w, p.w);
    }

    private static void draw(GuiGraphics graphics, Vec3 point, boolean locked) {
        Vector4f p = project(point);
        if (p.w <= .05) {
            return;
        }
        int x = Math.round((1 + p.x / p.w) * graphics.guiWidth() / 2);
        int y = Math.round((1 - p.y / p.w) * graphics.guiHeight() / 2);
        if (locked) {
            for (int side = -1; side <= 1; side += 2) {
                int edge = x + side * 10;
                graphics.fill(edge - 1, y - 4, edge + 2, y + 5, 0xb0201009);
                graphics.fill(edge, y - 3, edge + 1, y + 4, 0xffebba72);
                graphics.fill(edge - side, y - 1, edge - side + 1, y + 2, 0xffffdfa0);
            }
        } else {
            graphics.fill(x - 4, y - 1, x + 5, y + 2, 0x9a110c09);
            graphics.fill(x - 1, y - 4, x + 2, y + 5, 0x9a110c09);
            graphics.fill(x - 3, y, x + 4, y + 1, 0xfff2ead8);
            graphics.fill(x, y - 3, x + 1, y + 4, 0xfff2ead8);
        }
    }
}
