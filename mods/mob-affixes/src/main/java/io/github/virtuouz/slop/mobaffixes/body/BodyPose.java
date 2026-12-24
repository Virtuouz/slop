package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * How a body lies, for players who have this mod. The server says it, so the model bends the same
 * way for all of them.
 *
 * @param entity the mob's ID in this session
 * @param sink how far the model is drawn under the feet
 * @param drop how far its bone {@code lift} is lowered
 * @param path points along its back from front to rear, seen from its position
 * @param parts the entity IDs of its parts, which the player's game can't tell from other
 *     interaction entities
 */
public record BodyPose(int entity, float sink, float drop, List<Vec3> path, List<Integer> parts)
        implements CustomPacketPayload {
    public static final Type<BodyPose> TYPE = new Type<>(SlopMobAffixes.id("body_pose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BodyPose> CODEC =
            CustomPacketPayload.codec(BodyPose::write, BodyPose::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(entity);
        buffer.writeFloat(sink);
        buffer.writeFloat(drop);
        buffer.writeCollection(path, (to, point) -> to.writeVector3f(point.toVector3f()));
        buffer.writeCollection(parts, (to, part) -> to.writeVarInt(part));
    }

    private static BodyPose read(RegistryFriendlyByteBuf buffer) {
        return new BodyPose(
                buffer.readVarInt(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readCollection(ArrayList::new, from -> new Vec3(from.readVector3f())),
                buffer.readCollection(ArrayList::new, from -> from.readVarInt()));
    }

    @Override
    public Type<BodyPose> type() {
        return TYPE;
    }
}
