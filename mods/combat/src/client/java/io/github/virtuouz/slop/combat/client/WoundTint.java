package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.weapon.Wounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class WoundTint {
    // Weight on alternating ribs, with a fractional last plate.
    static void ribs(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context) {
        if (context.matrixStack() == null || context.consumers() == null) return;
        float dt = context.tickCounter().getGameTimeDeltaPartialTick(false);
        for (var player : context.world().players()) {
            var view = Wounds.view(player);
            if (view.debt() <= 0
                    || player.isInvisible()
                    || player == context.camera().getEntity() && !context.camera().isDetached())
                continue;
            var pose = context.matrixStack();
            var at = player.getPosition(dt).subtract(context.camera().getPosition());
            pose.pushPose();
            pose.translate(at.x, at.y + player.getBbHeight() * .66, at.z);
            pose.mulPose(
                    com.mojang.math.Axis.YP.rotationDegrees(
                            -net.minecraft.util.Mth.rotLerp(
                                    dt, player.yBodyRotO, player.yBodyRot)));
            var out =
                    context.consumers().getBuffer(net.minecraft.client.renderer.RenderType.lines());
            for (int i = 0; i < 4 && i * 2 < view.debt(); i++) {
                float side = i % 2 == 0 ? 1 : -1;
                float size = Math.min(1, view.debt() / 2 - i);
                float y = .1f - (i / 2) * .18f;
                float drop = size * (.12f + .015f * (float) Math.sin((player.tickCount + dt) * .6));
                for (int j = 0; j < 5; j++) {
                    float x = side * (.13f + .023f * j);
                    out.addVertex(pose.last(), x, y, .17f)
                            .setColor(0xffe33827)
                            .setNormal(pose.last(), side, -1, 0);
                    out.addVertex(pose.last(), x + side * .08f, y - drop, .18f)
                            .setColor(0xff430719)
                            .setNormal(pose.last(), side, -1, 0);
                }
            }
            // Mirror the unpaid two-point pieces at the back edge of the ribs.
            // Both side cameras can read each payment, even with the axe raised.
            var plates =
                    context.consumers()
                            .getBuffer(net.minecraft.client.renderer.RenderType.debugQuads());
            for (int i = 0; i < 4 && i * 2 < view.debt(); i++) {
                float fraction = Math.min(1, view.debt() / 2 - i);
                float y = .113f - i * .135f;
                for (int side : new int[] {-1, 1}) {
                    float x = .244f * side;
                    float tip = -.19f - .16f * fraction;
                    plates.addVertex(pose.last().pose(), x, y, -.10f).setColor(0xffffde75);
                    plates.addVertex(pose.last().pose(), x, y - .09f, -.10f).setColor(0xffaa1720);
                    plates.addVertex(pose.last().pose(), x, y - .135f, tip).setColor(0xff951229);
                    plates.addVertex(pose.last().pose(), x, y - .065f, tip).setColor(0xffff4923);
                }
            }
            pose.popPose();
        }
    }

    static void draw(GuiGraphics g) {
        var game = Minecraft.getInstance();
        var player = game.player;
        if (player == null
                || game.options.hideGui
                || game.gameMode == null
                || !game.gameMode.canHurtPlayer()) return;
        var view = Wounds.view(player);
        if (view.debt() <= 0) return;
        float edge = player.getHealth();
        float start = Math.max(0, edge - view.debt());
        long left = view.due() - player.level().getGameTime();
        int alpha = (int) (148 + 56 * Math.cos(left * (left <= 6 ? 1.5 : .55)));
        int rows = (int) Math.ceil((player.getMaxHealth() + player.getAbsorptionAmount()) / 20);
        for (int i = (int) start; i < edge; i++) {
            int x = g.guiWidth() / 2 - 90 + (i % 20) * 4;
            int y = g.guiHeight() - 38 - (i / 20) * Math.max(3, 12 - rows);
            int from = Math.round(4 * Math.max(0, start - i));
            int to = Math.round(4 * Math.min(1, edge - i));
            if (from < to) g.fill(x + from, y + 1, x + to, y + 6, alpha << 24 | 0x330518);
        }
    }
}
