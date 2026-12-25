package io.github.virtuouz.slop.bosses.sky;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Where a break is and what it looks like. In the sky it has a direction and is infinitely far, so
 * that every player sees it the same way; in the air it is a flat pane at a place in the world.
 *
 * @param center its middle in the world, for one in the air; empty for one in the sky
 * @param yaw in the sky the compass direction to it, as an entity's yaw (0 is south, 180 north); in
 *     the air the direction its front faces
 * @param elevation how high above the horizon, in degrees; unused in the air
 * @param size from its middle to the end of the longest cracks: degrees in the sky, blocks in the
 *     air. The hole is about half of it
 * @param seed the same seed makes the same cracks for everyone
 * @param color a plain color behind the hole instead of the night with stars, as 0xRRGGBB
 * @param layer what else is behind the hole, registered in the players' game with {@code
 *     SkyLayers}; only in the sky
 */
public record SkyPane(
        Optional<Vec3> center,
        float yaw,
        float elevation,
        float size,
        long seed,
        Optional<Integer> color,
        Optional<ResourceLocation> layer) {

    public static SkyPane inSky(float yaw, float elevation, float size, long seed) {
        return new SkyPane(
                Optional.empty(), yaw, elevation, size, seed, Optional.empty(), Optional.empty());
    }

    public static SkyPane inAir(Vec3 center, float yaw, float radius, long seed) {
        return new SkyPane(
                Optional.of(center), yaw, 0, radius, seed, Optional.empty(), Optional.empty());
    }

    void write(FriendlyByteBuf buf) {
        buf.writeOptional(center, (b, v) -> b.writeVec3(v));
        buf.writeFloat(yaw);
        buf.writeFloat(elevation);
        buf.writeFloat(size);
        buf.writeLong(seed);
        buf.writeOptional(color, (b, v) -> b.writeInt(v));
        buf.writeOptional(layer, (b, v) -> b.writeResourceLocation(v));
    }

    static SkyPane read(FriendlyByteBuf buf) {
        return new SkyPane(
                buf.readOptional(b -> b.readVec3()),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readLong(),
                buf.readOptional(b -> b.readInt()),
                buf.readOptional(b -> b.readResourceLocation()));
    }
}
