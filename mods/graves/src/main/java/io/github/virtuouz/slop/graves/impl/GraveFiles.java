package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.graves.SlopGraves;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * A file for each grave, in {@code data/slop_graves} of the world. Written at once and never in
 * place: a crash leaves the old file or the new one, and a broken one costs no other grave.
 */
final class GraveFiles {
    private static final String END = ".dat";

    private final Path folder;
    private final DynamicOps<Tag> ops;

    GraveFiles(MinecraftServer server) {
        folder = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("slop_graves");
        ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    DynamicOps<Tag> ops() {
        return ops;
    }

    private Path file(UUID id) {
        return folder.resolve(id + END);
    }

    List<GraveRecord> load() {
        List<GraveRecord> all = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return all;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + END)) {
            for (Path file : files) {
                try {
                    all.add(
                            GraveRecord.load(
                                    NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()), ops));
                } catch (IOException | RuntimeException e) {
                    SlopGraves.LOGGER.error(
                            "The grave in {} can't be read and is left as is", file, e);
                }
            }
        } catch (IOException e) {
            SlopGraves.LOGGER.error("The graves in {} can't be read", folder, e);
        }
        return all;
    }

    /** Whether it is on disk now. If not, the old file is still there. */
    boolean write(GraveRecord grave) {
        Path file = file(grave.id());
        Path fresh = folder.resolve(grave.id() + ".new");
        try {
            Files.createDirectories(folder);
            NbtIo.writeCompressed(grave.save(ops), fresh);
            Files.move(
                    fresh,
                    file,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            SlopGraves.LOGGER.error("The grave {} can't be saved", grave.id(), e);
            return false;
        }
        if (grave.isBlank()) {
            // Should this fail, the file that stays holds nothing.
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                SlopGraves.LOGGER.warn("The file of an empty grave stays: {}", file, e);
            }
        }
        return true;
    }

    /** Puts a grave aside whose death never happened, for operators to look at. */
    boolean putAside(UUID id) {
        try {
            Path aside = folder.resolve("undone");
            Files.createDirectories(aside);
            Files.move(file(id), aside.resolve(id + END), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            SlopGraves.LOGGER.error("The grave {} can't be put aside", id, e);
            return false;
        }
    }
}
