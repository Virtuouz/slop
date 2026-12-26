package io.github.virtuouz.slop.bosses.shatter;

import com.mojang.datafixers.DSL.TypeReference;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

/** Reads what another version of the game, or of this mod, has written. */
final class Upgrade {
    private static final int FORMAT = 1;

    private Upgrade() {}

    static void stamp(CompoundTag file) {
        file.putInt("format", FORMAT);
        NbtUtils.addCurrentDataVersion(file);
    }

    /**
     * @throws IllegalStateException if it is newer than anything known here
     */
    static int version(CompoundTag file) {
        int format = file.getInt("format");
        int version = NbtUtils.getDataVersion(file, 0);
        if (format != FORMAT || version <= 0 || version > now()) {
            throw new IllegalStateException(
                    "written in format " + format + " by version " + version + " of the game");
        }
        return version;
    }

    static CompoundTag state(CompoundTag tag, int from) {
        return fix(References.BLOCK_STATE, tag, from);
    }

    static CompoundTag blockEntity(CompoundTag tag, int from) {
        return tag.isEmpty() ? tag : fix(References.BLOCK_ENTITY, tag, from);
    }

    static CompoundTag entity(CompoundTag tag, int from) {
        return fix(References.ENTITY, tag, from);
    }

    /** Whether the game has a block of that name. It would quietly read air for any other. */
    static boolean known(CompoundTag state) {
        ResourceLocation name = ResourceLocation.tryParse(state.getString("Name"));
        return name != null && BuiltInRegistries.BLOCK.containsKey(name);
    }

    private static int now() {
        return SharedConstants.getCurrentVersion().getDataVersion().getVersion();
    }

    private static CompoundTag fix(TypeReference type, CompoundTag tag, int from) {
        if (from == now()) {
            return tag;
        }
        Tag fixed =
                DataFixers.getDataFixer()
                        .update(type, new Dynamic<Tag>(NbtOps.INSTANCE, tag), from, now())
                        .getValue();
        return (CompoundTag) fixed;
    }
}
