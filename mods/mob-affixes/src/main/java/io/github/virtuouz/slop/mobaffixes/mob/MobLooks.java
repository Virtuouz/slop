package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * Tells players with this mod which tier look a mob has: once when they start to see it, and again
 * when something about it changes. The others see the normal mob.
 */
public final class MobLooks {
    /**
     * @param entity the mob's ID in this session
     * @param look such as {@code zombie_iron}
     * @param fuse a creeper's fuse in ticks, which the game doesn't tell players, or 0
     * @param marks what has happened to it that its model shows, such as a broken plate
     */
    public record Look(int entity, String look, int fuse, List<String> marks)
            implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(SlopMobAffixes.id("mob_look"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Look::entity,
                        ByteBufCodecs.STRING_UTF8,
                        Look::look,
                        ByteBufCodecs.VAR_INT,
                        Look::fuse,
                        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
                        Look::marks,
                        Look::new);

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    // Not saved: whatever sets a mark sets it again after loading.
    private static final AttachmentType<List<String>> MARKS =
            AttachmentRegistry.create(SlopMobAffixes.id("marks"));

    private MobLooks() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(Look.TYPE, Look.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof Mob mob) {
                send(mob, List.of(player));
            }
        });
    }

    /** Shows or hides what the look's settings list under this name. */
    public static void mark(Mob mob, String name, boolean on) {
        List<String> marks = new ArrayList<>(mob.getAttachedOrElse(MARKS, List.of()));
        if (on ? !marks.contains(name) && marks.add(name) : marks.remove(name)) {
            mob.setAttached(MARKS, List.copyOf(marks));
            send(mob, PlayerLookup.tracking(mob));
        }
    }

    public static boolean isMarked(Mob mob, String name) {
        return mob.getAttachedOrElse(MARKS, List.of()).contains(name);
    }

    /** Sends its look again, such as after a creeper's fuse changed. */
    public static void update(Mob mob) {
        send(mob, PlayerLookup.tracking(mob));
    }

    private static void send(Mob mob, Iterable<ServerPlayer> players) {
        Parts.NETWORK.enter();
        try {
            sendUnmeasured(mob, players);
        } finally {
            Parts.NETWORK.exit();
        }
    }

    private static void sendUnmeasured(Mob mob, Iterable<ServerPlayer> players) {
        String type = AffixedMobs.typeOf(mob).toString();
        LookNames.of(type, AffixedMobs.get(mob).tier())
                .ifPresent(name -> {
                    int fuse =
                            mob instanceof Creeper creeper
                                    ? ((CreeperAccessor) creeper).slop_mob_affixes$getFuse()
                                    : 0;
                    Look look =
                            new Look(
                                    mob.getId(),
                                    name,
                                    fuse,
                                    mob.getAttachedOrElse(MARKS, List.of()));
                    for (ServerPlayer player : players) {
                        if (ServerPlayNetworking.canSend(player, Look.TYPE)) {
                            ServerPlayNetworking.send(player, look);
                        }
                    }
                });
    }
}
