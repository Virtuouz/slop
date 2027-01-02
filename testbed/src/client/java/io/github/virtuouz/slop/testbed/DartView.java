package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.client.AbilityKeys;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class DartView implements ClientModInitializer {
    private static final Map<Integer, DartFrame> frames = new HashMap<>();

    public static boolean is(ItemStack stack) {
        return DartTrial.ENABLED && stack.is(DartTrial.item);
    }

    static DartFrame of(LivingEntity player) {
        return frames.get(player.getId());
    }

    // Keep packet intervals by shot age. A burst can deliver two before a render.
    private static final Map<Integer, DartFrame[]> intervals = new HashMap<>();

    static DartFrame interval(DartFrame frame, int age) {
        var history = intervals.get(frame.actor());
        return history == null || history[age] == null ? frame : history[age];
    }

    private static boolean pressed;
    private static int last, pending;

    static boolean requested(LivingEntity actor) {
        return pending > 0 && actor == Minecraft.getInstance().player;
    }

    private static int buttons(Minecraft game) {
        var o = game.options;
        return (o.keyDown.isDown() ? DartHook.BACK : 0)
                | (o.keyLeft.isDown() ? DartHook.LEFT : 0)
                | (o.keyRight.isDown() ? DartHook.RIGHT : 0)
                | (o.keyJump.isDown() ? DartHook.JUMP : 0);
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(StanceRenderer::tick);
        io.github.virtuouz.slop.combat.client.pose.MovePoses.guardPose = StanceRenderer::trialGuard;
        if (!DartTrial.ENABLED) return;
        WorldRenderEvents.AFTER_ENTITIES.register(RopeTrial::draw);
        ClientEntityEvents.ENTITY_UNLOAD.register((actor, level) -> {
            frames.remove(actor.getId());
            intervals.remove(actor.getId());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, game) -> {
            frames.clear();
            intervals.clear();
        });
        ClientPlayNetworking.registerGlobalReceiver(
                DartFrame.TYPE,
                (frame, context) -> {
                    var old = frames.put(frame.actor(), frame);
                    if (frame.blow() == 0
                            || old == null
                            || old.blow() != frame.blow()
                            || old.clip() != frame.clip()
                            || frame.age() < old.age()) intervals.remove(frame.actor());
                    if (frame.blow() != 0 && frame.blow() != DartFrame.HOOK && frame.age() <= 8)
                        intervals
                                        .computeIfAbsent(frame.actor(), id -> new DartFrame[9])[
                                        frame.age()] =
                                frame;
                    Duel.event("dart", frame);
                    if (!Duel.SIDE.isEmpty() && frame.blow() == DartFrame.HOOK) {
                        var actor = context.player().level().getEntity(frame.actor());
                        if (actor != null) Duel.event("rider", actor.position());
                    }
                });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            var stack = player.getItemInHand(hand);
            if (level.isClientSide
                    && hand == InteractionHand.MAIN_HAND
                    && is(stack)
                    && player.getOffhandItem().isEmpty()
                    && !pressed
                    && ClientPlayNetworking.canSend(DartTrial.Use.TYPE)) {
                pressed = true;
                // Send early taps too, while the first anchor frame is in flight.
                pending = 6;
                last = buttons(Minecraft.getInstance());
                ClientPlayNetworking.send(new DartTrial.Use(true, last));
            }
            return InteractionResultHolder.pass(stack);
        });
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (!game.options.keyUse.isDown()) pressed = false;
            if (pending > 0) pending--;
            if (game.player == null || !is(game.player.getMainHandItem())) return;
            var state = of(game.player);
            if (pending == 0 && (state == null || state.blow() != DartFrame.HOOK)) return;
            int now = buttons(game);
            if (now != last) ClientPlayNetworking.send(new DartTrial.Use(false, now));
            last = now;
        });
        ClientPreAttackCallback.EVENT.register((game, player, clicks) -> {
            if (!is(player.getMainHandItem())) return false;
            if (clicks > 0 && ClientPlayNetworking.canSend(DartTrial.Attack.TYPE))
                ClientPlayNetworking.send(new DartTrial.Attack());
            return true;
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            var game = Minecraft.getInstance();
            if (game.options.hideGui || game.player == null || !is(game.player.getMainHandItem()))
                return;
            var state = of(game.player);
            var text =
                    AbilityKeys.label(1)
                            .append(state != null && state.extended() ? "LONG" : "SHORT");
            graphics.drawCenteredString(
                    game.font,
                    text,
                    graphics.guiWidth() / 2,
                    graphics.guiHeight() - 66,
                    0xffefbe77);
        });
    }
}
