package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Which broken parts a chunk still lacks. Saved with the chunk, so it is always as true as its
 * blocks.
 */
final class BreakMarks {
    private static final ResourceLocation NAME = SlopBosses.id("lacks_part");
    private static AttachmentType<List<UUID>> lacks;

    private BreakMarks() {}

    static void register() {
        lacks = AttachmentRegistry.createPersistent(NAME, UUIDUtil.CODEC.listOf());
    }

    static boolean has(LevelChunk chunk, UUID part) {
        List<UUID> found = chunk.getAttached(lacks);
        return found != null && found.contains(part);
    }

    /** The same of a chunk as it is on the disk. */
    static boolean has(CompoundTag saved, UUID part) {
        Tag found = saved.getCompound(AttachmentTarget.NBT_ATTACHMENT_KEY).get(NAME.toString());
        return found != null
                && UUIDUtil.CODEC
                        .listOf()
                        .parse(NbtOps.INSTANCE, found)
                        .result()
                        .orElse(List.of())
                        .contains(part);
    }

    static void set(LevelChunk chunk, UUID part, boolean on) {
        List<UUID> now = new ArrayList<>(chunk.getAttachedOrElse(lacks, List.of()));
        now.remove(part);
        if (on) {
            now.add(part);
        }
        chunk.setAttached(lacks, now.isEmpty() ? null : List.copyOf(now));
        chunk.setUnsaved(true);
    }
}
