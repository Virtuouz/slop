package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an ember on an item knows. Times are those of the world, so nothing has to count them.
 *
 * @param fire the one it was taken from
 * @param name what that was called then, only to show it
 * @param ownerName whose it was, only to show it
 * @param owners whether the owner took it
 * @param round the {@link Guests#round} then, or {@link #NOBODY} if it invites nobody
 * @param since when it was taken
 * @param until when it goes out, or {@link #FOREVER}
 */
public record Ember(
        UUID fire,
        String name,
        String ownerName,
        boolean owners,
        int round,
        long since,
        long until) {
    private static final long FOREVER = -1;
    private static final int NOBODY = -1;

    private static final Codec<Ember> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    UUIDUtil.CODEC.fieldOf("fire").forGetter(Ember::fire),
                                    Codec.STRING.fieldOf("name").forGetter(Ember::name),
                                    Codec.STRING.fieldOf("owner_name").forGetter(Ember::ownerName),
                                    Codec.BOOL.fieldOf("owners").forGetter(Ember::owners),
                                    Codec.INT.fieldOf("round").forGetter(Ember::round),
                                    Codec.LONG.fieldOf("since").forGetter(Ember::since),
                                    Codec.LONG.fieldOf("until").forGetter(Ember::until))
                            .apply(i, Ember::new));

    public static final DataComponentType<Ember> TYPE =
            DataComponentType.<Ember>builder()
                    .persistent(CODEC)
                    .networkSynchronized(
                            StreamCodec.<RegistryFriendlyByteBuf, Ember>of(
                                    (out, ember) -> {
                                        out.writeUUID(ember.fire);
                                        out.writeUtf(ember.name);
                                        out.writeUtf(ember.ownerName);
                                        ByteBufCodecs.BOOL.encode(out, ember.owners);
                                        out.writeInt(ember.round);
                                        out.writeLong(ember.since);
                                        out.writeLong(ember.until);
                                    },
                                    in ->
                                            new Ember(
                                                    in.readUUID(),
                                                    in.readUtf(),
                                                    in.readUtf(),
                                                    in.readBoolean(),
                                                    in.readInt(),
                                                    in.readLong(),
                                                    in.readLong())))
                    .build();

    static Ember of(Fire fire, boolean owners, long now) {
        double minutes = SlopVigils.CONFIG.get().embers().minutes();
        return new Ember(
                fire.id(),
                fire.name(),
                fire.ownerName(),
                owners,
                owners && Guests.invited() ? fire.guests().round() : NOBODY,
                now,
                minutes <= 0 ? FOREVER : now + Math.max(1, Math.round(minutes * 1200)));
    }

    /** Whether whoever uses it becomes a guest of the fire, unless all were sent away since. */
    public boolean invites() {
        return round != NOBODY;
    }

    /** How much of its life is left, from 1 to 0. */
    public float glow(long now) {
        return until == FOREVER
                ? 1
                : Math.clamp((float) (until - now) / Math.max(1, until - since), 0, 1);
    }

    public boolean isCold(long now) {
        return until != FOREVER && now >= until;
    }

    /** In ticks, or less than 0 if it never goes out. */
    public long left(long now) {
        return until == FOREVER ? -1 : Math.max(0, until - now);
    }

    public Component title() {
        return Fire.title(name, ownerName);
    }
}
