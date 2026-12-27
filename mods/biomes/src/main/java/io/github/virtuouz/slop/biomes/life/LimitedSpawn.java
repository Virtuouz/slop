package io.github.virtuouz.slop.biomes.life;

import io.github.virtuouz.slop.biomes.data.Life;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.phys.AABB;

/** A limit follows the entry, so it never affects structure lists or spawners. */
public final class LimitedSpawn extends SpawnerData {
    private final int limit;

    private LimitedSpawn(EntityType<?> type, Life.Mob mob, int limit) {
        super(type, mob.weight(), mob.group().min(), mob.group().max());
        this.limit = limit;
    }

    public static SpawnerData entry(EntityType<?> type, Life.Mob mob) {
        return mob.limit().isPresent()
                ? new LimitedSpawn(type, mob, mob.limit().get())
                : new SpawnerData(type, mob.weight(), mob.group().min(), mob.group().max());
    }

    public boolean allows(int present) {
        return present < limit;
    }

    public boolean allows(ServerLevel level, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        AABB box =
                new AABB(
                        chunk.getMinBlockX(),
                        level.getMinBuildHeight(),
                        chunk.getMinBlockZ(),
                        chunk.getMaxBlockX() + 1,
                        level.getMaxBuildHeight(),
                        chunk.getMaxBlockZ() + 1);
        List<Entity> present = new ArrayList<>();
        level.getEntities(
                type,
                box,
                entity -> entity.isAlive() && chunk.equals(entity.chunkPosition()),
                present,
                limit);
        return allows(present.size());
    }
}
