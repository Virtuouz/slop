package io.github.virtuouz.slop.bosses.client.giant;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantMessages;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantPush;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;

/** The giants this player sees: usually none or one. The server says how they move. */
public final class ClientGiants {
    private static final Map<UUID, ClientGiant> GIANTS = new LinkedHashMap<>();

    private ClientGiants() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                GiantMessages.Moves.TYPE,
                (message, context) -> {
                    var level = Minecraft.getInstance().level;
                    ClientGiant giant = GIANTS.get(message.giant());
                    if (giant != null
                            && giant.level == level
                            && giant.middle.equals(message.middle())) {
                        giant.take(message.motion());
                    } else if (level != null) {
                        GIANTS.put(message.giant(), new ClientGiant(level, message));
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                GiantMessages.Beat.TYPE,
                (message, context) -> {
                    ClientGiant giant = GIANTS.get(message.giant());
                    if (giant != null) {
                        giant.beat(message);
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                GiantMessages.Hit.TYPE,
                (message, context) -> {
                    ClientGiant giant = GIANTS.get(message.giant());
                    if (giant != null) {
                        giant.motion = giant.motion.hit();
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                GiantMessages.Gone.TYPE,
                (message, context) -> {
                    ClientGiant giant = GIANTS.remove(message.giant());
                    if (giant != null) {
                        giant.dropMark();
                    }
                });
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(ClientGiants::clear));
        ClientTickEvents.END_CLIENT_TICK.register(ClientGiants::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (!GIANTS.isEmpty()) {
                GiantRenderer.render(context, GIANTS.values());
            }
        });
        WorldRenderEvents.LAST.register(context -> {
            if (!GIANTS.isEmpty()) {
                GiantMark.render(context, GIANTS.values());
            }
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return SlopBosses.id("giant_mesh");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager resources) {
                                GiantRenderer.load(resources);
                            }
                        });
    }

    private static void clear() {
        GIANTS.values().forEach(ClientGiant::dropMark);
        GIANTS.clear();
    }

    private static void tick(Minecraft game) {
        if (GIANTS.isEmpty() || game.isPaused() || game.player == null) {
            return;
        }
        if (GIANTS.values().stream().anyMatch(giant -> giant.level != game.level)) {
            clear();
        }
        for (ClientGiant giant : GIANTS.values()) {
            GiantMotion before = giant.motion;
            giant.tick();
            GiantVoice.tick(game, giant, before, giant.motion);
            if (giant.motion.move() == GiantMove.RISE && game.level.getGameTime() % 4 == 0) {
                // The ground trembles while she comes up.
                Shake.start(0.22F, 8);
            }
            push(game.player, giant);
        }
    }

    /** This game says where its player is, so it is also this game that moves them out of her. */
    private static void push(LocalPlayer player, ClientGiant giant) {
        if (!GiantPush.pushes(giant.motion) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        Entity moved = player.getRootVehicle();
        if (moved != player && !moved.isControlledByLocalInstance()) {
            return;
        }
        double across = moved.position().subtract(giant.middle).horizontalDistance();
        if (across < 160) {
            GiantPush.push(new GiantBody(GiantMoves.at(giant.motion, 0)), giant.middle, moved);
        }
    }
}
