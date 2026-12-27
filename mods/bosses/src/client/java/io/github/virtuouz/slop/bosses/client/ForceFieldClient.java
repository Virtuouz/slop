package io.github.virtuouz.slop.bosses.client;

import io.github.virtuouz.slop.bosses.field.FieldMessages;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.Grip;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The player's own game moves them with the force fields the server has announced. */
public final class ForceFieldClient {
    /** Should the word that a field has ended get lost, it goes this long after its time. */
    private static final int OVERDUE = 100;

    private static final Map<Integer, Known> FIELDS = new LinkedHashMap<>();
    private static LocalPlayer player;

    private static final class Known {
        FieldMotion.Placed placed;
        final ResourceKey<Level> dimension;
        final Grip grip = new Grip();
        int ticksLeft;

        Known(FieldMessages.Start start) {
            placed = new FieldMotion.Placed(start.field(), start.center(), start.strength());
            dimension = start.dimension();
            ticksLeft = start.ticksLeft();
        }
    }

    private ForceFieldClient() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                FieldMessages.Start.TYPE,
                (message, context) -> FIELDS.put(message.id(), new Known(message)));
        ClientPlayNetworking.registerGlobalReceiver(
                FieldMessages.End.TYPE, (message, context) -> FIELDS.remove(message.id()));
        ClientPlayNetworking.registerGlobalReceiver(
                FieldMessages.Held.TYPE,
                (message, context) -> {
                    Known field = FIELDS.get(message.id());
                    if (field != null) {
                        field.grip.set(message.held(), message.freeTicks());
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                FieldMessages.Strength.TYPE,
                (message, context) -> {
                    Known field = FIELDS.get(message.id());
                    if (field != null) {
                        field.placed = field.placed.withStrength(message.strength());
                    }
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> FIELDS.clear());
        ClientTickEvents.END_CLIENT_TICK.register(Scenes.BEFORE, ForceFieldClient::tick);
    }

    private static void tick(Minecraft client) {
        if (client.player != player) {
            // Joined, died or changed dimension: nothing holds the new one yet.
            player = client.player;
            FIELDS.values().forEach(field -> field.grip.set(false, 0));
        }
        if (client.isPaused()) {
            return;
        }
        FIELDS.values()
                .forEach(field -> {
                    field.ticksLeft--;
                    field.grip.tick();
                });
        FIELDS.values().removeIf(field -> field.ticksLeft < -OVERDUE);
    }

    /** What the player's own movement of this tick becomes. */
    public static Vec3 move(LocalPlayer player, Vec3 movement) {
        if (FIELDS.isEmpty()) {
            return movement;
        }
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            FIELDS.values().forEach(field -> field.grip.drop());
            return movement;
        }
        FieldMotion.Pull pull = FieldMotion.Pull.NONE;
        for (Known field : FIELDS.values()) {
            if (field.dimension == player.level().dimension()
                    && field.placed.type().affects(player.getType())) {
                pull =
                        pull.and(
                                FieldMotion.pull(
                                        player.level(),
                                        player.getBoundingBox(),
                                        field.placed,
                                        field.grip));
            }
        }
        if (pull.holds() && player.isFallFlying()) {
            player.stopFallFlying();
        }
        if (pull.turn() != 0 && ClientSettings.get().viewTurning()) {
            player.setYRot(player.getYRot() + pull.turn());
        }
        return FieldMotion.move(player, movement, pull);
    }
}
