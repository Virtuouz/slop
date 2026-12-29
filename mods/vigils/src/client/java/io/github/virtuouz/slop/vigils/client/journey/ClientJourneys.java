package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.vigils.client.fire.FlamePicture;
import io.github.virtuouz.slop.vigils.client.screen.ObolScreen;
import io.github.virtuouz.slop.vigils.client.screen.VigilScreen;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The journeys that this player's game shows. */
public final class ClientJourneys {
    private static final Map<UUID, Showing> ALL = new HashMap<>();
    // Those who have left, as they may come out in sight before the last of their ash is gone.
    private static final List<Showing> LEFT = new ArrayList<>();
    private static int ticks;

    private ClientJourneys() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                JourneyMessage.TYPE, (message, context) -> hear(message));
        ClientTickEvents.END_CLIENT_TICK.register(ClientJourneys::tick);
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(ClientJourneys::clear));
        WorldRenderEvents.AFTER_ENTITIES.register(ClientJourneys::around);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (type, renderer, helper, context) -> {
                    if (renderer instanceof PlayerRenderer players) {
                        helper.register(new JourneyLayer(players));
                    }
                });
    }

    /** The time in ticks. It stands still while the game is paused. */
    static double now() {
        return ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    public static @Nullable Showing of(Entity entity) {
        // Most of the time nobody travels.
        return ALL.isEmpty() ? null : ALL.get(entity.getUUID());
    }

    private static boolean isOwn(UUID who) {
        Player self = Minecraft.getInstance().player;
        return self != null && self.getUUID().equals(who);
    }

    private static void hear(JourneyMessage message) {
        Minecraft game = Minecraft.getInstance();
        ClientLevel level = game.level;
        if (level == null) {
            return;
        }
        boolean own = isOwn(message.who());
        if (own
                && message.stage() == Stage.GOES
                && (game.screen instanceof VigilScreen || game.screen instanceof ObolScreen)) {
            game.setScreen(null);
        }
        if (own && message.stage() == Stage.LEFT) {
            // They are at the other end already, and hear so next.
            return;
        }
        Showing before = ALL.get(message.who());
        if (before != null && before.level == level && message.stage() != Stage.CAME) {
            before.hear(message);
            if (message.stage() == Stage.LEFT) {
                ALL.remove(message.who());
                LEFT.add(before);
            }
            return;
        }
        if (message.stage() == Stage.STOPPED || message.stage() == Stage.DONE) {
            return;
        }
        if (before != null) {
            before.picture.close(before);
        }
        Player player = level.getPlayerByUUID(message.who());
        Vec3 look = message.focus().subtract(message.at());
        float yaw =
                player == null
                        ? (float) Math.toDegrees(Math.atan2(-look.x, look.z))
                        : player.yBodyRot;
        Showing now = new Showing(message, level, yaw);
        if (message.stage() == Stage.LEFT) {
            LEFT.add(now);
        } else {
            ALL.put(message.who(), now);
        }
    }

    private static void tick(Minecraft game) {
        if (game.isPaused()) {
            return;
        }
        ticks++;
        LEFT.removeIf(now -> {
            boolean over = now.level != game.level || now.isOver();
            if (over) {
                now.picture.close(now);
            }
            return over;
        });
        ALL.entrySet()
                .removeIf(entry -> {
                    Showing now = entry.getValue();
                    if (now.stage() == Stage.CAME
                            && isOwn(entry.getKey())
                            && game.screen instanceof ReceivingLevelScreen) {
                        now.waitHere();
                    }
                    Player player =
                            game.level == null ? null : game.level.getPlayerByUUID(entry.getKey());
                    if (player != null) {
                        now.yaw = player.yBodyRot;
                    }
                    boolean lost = now.goes() && player == null;
                    if (now.level != game.level || lost || now.isOver()) {
                        now.picture.close(now);
                        return true;
                    }
                    return false;
                });
    }

    private static void clear() {
        shown().forEach(now -> now.picture.close(now));
        ALL.clear();
        LEFT.clear();
    }

    private static List<Showing> shown() {
        if (ALL.isEmpty() && LEFT.isEmpty()) {
            return List.of();
        }
        List<Showing> all = new ArrayList<>(LEFT);
        all.addAll(ALL.values());
        return all;
    }

    /** How much stronger the fire here burns, as somebody goes into it or comes out. */
    public static float flare(BlockPos fire) {
        float flare = 0;
        for (Showing now : shown()) {
            if (BlockPos.containing(now.focus()).equals(fire)) {
                flare = Math.max(flare, now.picture.flare(now));
            }
        }
        return flare;
    }

    private static @Nullable Showing own() {
        Minecraft game = Minecraft.getInstance();
        return game.player == null || !game.options.getCameraType().isFirstPerson()
                ? null
                : of(game.player);
    }

    /** Lays over the view what belongs there. */
    public static void veil(GuiGraphics graphics) {
        Showing own = own();
        if (own != null) {
            own.picture.veil(own, graphics);
        }
    }

    private static void around(WorldRenderContext context) {
        MultiBufferSource buffers = context.consumers();
        PoseStack stack = context.matrixStack();
        List<Showing> all = shown();
        if (all.isEmpty() || buffers == null || stack == null) {
            return;
        }
        Vec3 eye = context.camera().getPosition();
        Vector3f right = new Vector3f(context.camera().getLeftVector()).negate();
        Vector3f up = new Vector3f(context.camera().getUpVector());
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(FlamePicture.get()));
        Showing own = own();
        stack.pushPose();
        stack.translate(-eye.x, -eye.y, -eye.z);
        for (Showing now : all) {
            if (now.level == context.world() && now.at().distanceToSqr(eye) < 64 * 64) {
                stack.pushPose();
                stack.translate(now.at().x, now.at().y, now.at().z);
                int light =
                        LevelRenderer.getLightColor(
                                context.world(), BlockPos.containing(now.at().add(0, 1, 0)));
                now.picture.around(now, stack, out, right, up, now == own, light);
                stack.popPose();
            }
        }
        // After all of the others, as each buffer ends the one before.
        for (Showing now : all) {
            if (now.level == context.world() && now.at().distanceToSqr(eye) < 64 * 64) {
                stack.pushPose();
                stack.translate(now.at().x, now.at().y, now.at().z);
                now.picture.surface(now, stack, buffers, eye);
                stack.popPose();
            }
        }
        stack.popPose();
    }
}
