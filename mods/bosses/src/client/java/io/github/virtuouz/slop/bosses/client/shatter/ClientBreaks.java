package io.github.virtuouz.slop.bosses.client.shatter;

import com.google.gson.JsonParseException;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.beam.Mesh;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages;
import io.github.virtuouz.slop.bosses.shatter.BreakShape;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;

/** Ground that will break away, marked for this player, and the blocks that fly as it does. */
public final class ClientBreaks {
    private static final Map<UUID, CrackedGround> GROUNDS = new LinkedHashMap<>();

    private ClientBreaks() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                BreakMessages.Warning.TYPE, (message, context) -> warned(message));
        ClientPlayNetworking.registerGlobalReceiver(
                BreakMessages.Over.TYPE,
                (message, context) -> {
                    CrackedGround over = GROUNDS.remove(message.part());
                    if (over != null) {
                        over.over();
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                BreakMessages.Pieces.TYPE, (message, context) -> FlyingBlocks.add(message));
        ClientPlayNetworking.registerGlobalReceiver(
                BreakMessages.Topple.TYPE, (message, context) -> FallingTowers.add(message));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            GROUNDS.values().forEach(CrackedGround::close);
            GROUNDS.clear();
            FallingGround.clear();
            FlyingBlocks.clear();
            FallingTowers.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(ClientBreaks::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(FlyingBlocks::render);
        WorldRenderEvents.AFTER_ENTITIES.register(FallingTowers::render);
        WorldRenderEvents.AFTER_ENTITIES.register(FallingGround::render);
        WorldRenderEvents.LAST.register(ClientBreaks::render);
    }

    private static void warned(BreakMessages.Warning message) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        CrackedGround known = GROUNDS.get(message.part());
        if (known != null) {
            known.set(message.age(), message.struck());
            return;
        }
        try {
            BreakShape shape = BreakShape.parse(message.id(), message.shape());
            GROUNDS.put(message.part(), new CrackedGround(level, shape, message));
        } catch (JsonParseException e) {
            SlopBosses.LOGGER.error("Can't mark the ground of {}", message.id(), e);
        }
    }

    private static void tick(Minecraft game) {
        if (game.isPaused() || game.player == null) {
            return;
        }
        GROUNDS.values()
                .removeIf(ground -> {
                    boolean left = ground.level != game.level;
                    if (left) {
                        ground.close();
                    }
                    return left;
                });
        GROUNDS.values().forEach(ground -> ground.tick(game.player.position()));
        FlyingBlocks.tick(game);
        FallingTowers.tick(game);
        FallingGround.tick(game);
    }

    private static void render(WorldRenderContext context) {
        if (GROUNDS.isEmpty()) {
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Mesh mesh = new Mesh(context.camera().getPosition(), context.gameRenderer().getDepthFar());
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        view.mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        boolean soft = Minecraft.getInstance().options.hideLightningFlash().get();
        for (CrackedGround ground : GROUNDS.values()) {
            if (ground.level == context.world()) {
                ground.draw(mesh, partial, soft);
            }
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
