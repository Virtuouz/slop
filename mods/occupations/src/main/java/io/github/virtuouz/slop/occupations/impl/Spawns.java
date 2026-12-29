package io.github.virtuouz.slop.occupations.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;

/** Limits on random assignments only. */
public record Spawns(boolean miner, boolean flier, boolean brewer, boolean fireworker) {
    static final Spawns DEFAULT = new Spawns(true, true, true, true);
    static final Codec<Spawns> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("miner", Codec.BOOL, DEFAULT.miner)
                                            .forGetter(Spawns::miner),
                                    Settings.setting("flier", Codec.BOOL, DEFAULT.flier)
                                            .forGetter(Spawns::flier),
                                    Settings.setting("brewer", Codec.BOOL, DEFAULT.brewer)
                                            .forGetter(Spawns::brewer),
                                    Settings.setting("fireworker", Codec.BOOL, DEFAULT.fireworker)
                                            .forGetter(Spawns::fireworker))
                            .apply(i, Spawns::new));

    static final ResourceLocation MINER =
            ResourceLocation.fromNamespaceAndPath(SlopOccupations.MOD_ID, "miner");
    static final ResourceLocation FLIER =
            ResourceLocation.fromNamespaceAndPath(SlopOccupations.MOD_ID, "flier");
    private static final ResourceLocation BREWER =
            ResourceLocation.fromNamespaceAndPath(SlopOccupations.MOD_ID, "brewer");
    private static final ResourceLocation FIREWORKER =
            ResourceLocation.fromNamespaceAndPath(SlopOccupations.MOD_ID, "fireworker");

    boolean allows(ResourceLocation id, Mob mob) {
        if (id.equals(BREWER)) return brewer;
        if (!(mob.level() instanceof ServerLevel level)) return false;
        if (id.equals(MINER)) return miner && MiningSite.nearby(level, mob);
        if (id.equals(FLIER))
            return flier
                    && level.dimensionType().hasSkyLight()
                    && level.canSeeSky(mob.blockPosition())
                    && level.getHeight(
                                    Heightmap.Types.MOTION_BLOCKING,
                                    mob.getBlockX(),
                                    mob.getBlockZ())
                            <= mob.getBlockY();
        if (id.equals(FIREWORKER)) return fireworker && clearShot(level, mob);
        return true;
    }

    private static boolean clearShot(ServerLevel level, Mob mob) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int distance = 1; distance <= 7; distance++) {
                var pos = mob.blockPosition().above().relative(side, distance);
                if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                        || !level.isEmptyBlock(pos)) break;
                if (distance == 7) return true;
            }
        }
        return false;
    }
}
