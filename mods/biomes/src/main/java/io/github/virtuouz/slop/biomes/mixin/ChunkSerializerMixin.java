package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.growth.BareLand;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkType;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chunks that are half made keep their {@link BareLand}. The game ignores what it doesn't know. */
@Mixin(ChunkSerializer.class)
abstract class ChunkSerializerMixin {
    @Inject(method = "write", at = @At("RETURN"))
    private static void slopBiomes$saveLand(
            ServerLevel level, ChunkAccess chunk, CallbackInfoReturnable<CompoundTag> saved) {
        BareLand land = BareLand.of(chunk);
        if (land != null && chunk.getPersistedStatus().getChunkType() == ChunkType.PROTOCHUNK) {
            saved.getReturnValue().putByteArray(BareLand.TAG, land.save());
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private static void slopBiomes$loadLand(
            ServerLevel level,
            PoiManager pois,
            RegionStorageInfo info,
            ChunkPos pos,
            CompoundTag saved,
            CallbackInfoReturnable<ProtoChunk> read) {
        if (saved.contains(BareLand.TAG, Tag.TAG_BYTE_ARRAY)
                && read.getReturnValue() instanceof BareLand.Carrier carrier) {
            carrier.slopBiomes$bareLand(BareLand.load(saved.getByteArray(BareLand.TAG)));
        }
    }
}
