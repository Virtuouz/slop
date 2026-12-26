package io.github.virtuouz.slop.bosses.shatter;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The files that keep what stood where a part has broken away: a folder for each, beside the
 * dimension's other data. The game saves its chunks when it likes, so these have to be safely on
 * the disk before the first block goes. A file is there whole or not at all.
 */
record Vault(Path folder) {
    /**
     * The ground, written while players are still being warned. As long as it is there, it counts.
     */
    static final String LAND = "land.dat";

    /** What was in and on it at the moment of the blow: block entities and entities. */
    static final String THINGS = "things.dat";

    /**
     * What has changed since: mined between the blow and the wave, or destroyed once it was back.
     */
    static final String CHANGES = "changes.dat";

    private static Path root(ServerLevel level) {
        return DimensionType.getStorageFolder(
                        level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT))
                .resolve("data")
                .resolve("slop_bosses_broken");
    }

    static Vault of(ServerLevel level, ResourceLocation shape) {
        String name = shape.getNamespace() + "." + shape.getPath().replace('/', '.');
        return new Vault(root(level).resolve(name));
    }

    static List<Vault> all(ServerLevel level) throws IOException {
        Path root = root(level);
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> folders = Files.list(root)) {
            return folders.filter(Files::isDirectory).map(Vault::new).toList();
        }
    }

    boolean holds(String file) {
        return Files.exists(folder.resolve(file));
    }

    CompoundTag read(String file) throws IOException {
        return NbtIo.readCompressed(folder.resolve(file), NbtAccounter.unlimitedHeap());
    }

    /** Returns once it is on the disk, also if the power fails right after. */
    void write(String file, CompoundTag tag) throws IOException {
        Files.createDirectories(folder);
        Path unfinished = folder.resolve(file + ".tmp");
        try (FileOutputStream raw = new FileOutputStream(unfinished.toFile())) {
            // Closing the packed stream closes the file, and it has to be synced before that.
            NbtIo.writeCompressed(
                    tag,
                    new BufferedOutputStream(raw) {
                        @Override
                        public void close() throws IOException {
                            flush();
                            raw.getFD().sync();
                            super.close();
                        }
                    });
        }
        Files.move(
                unfinished,
                folder.resolve(file),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING);
        sync(folder);
        sync(folder.getParent());
    }

    /**
     * So that the names in it are safe too. Windows does that by itself, and refuses to be asked.
     */
    private static void sync(Path folder) {
        try (FileChannel open = FileChannel.open(folder, StandardOpenOption.READ)) {
            open.force(true);
        } catch (IOException e) {
            // Nothing is lost by it but this extra care.
        }
    }

    /**
     * Keeps what couldn't be put back, for somebody to look at. Nothing here reads or deletes it.
     */
    void aside(CompoundTag tag) throws IOException {
        Upgrade.stamp(tag);
        String name = folder.getFileName() + "-" + UUID.randomUUID() + ".dat";
        new Vault(folder.getParent().resolveSibling("slop_bosses_kept")).write(name, tag);
    }

    /** Copies all of it to where nothing reads or deletes it. Returns that place. */
    Path backup() throws IOException {
        Path to =
                folder.getParent()
                        .resolveSibling("slop_bosses_kept")
                        .resolve(folder.getFileName() + "-" + UUID.randomUUID());
        Files.createDirectories(to);
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                Path copy = Files.copy(file, to.resolve(file.getFileName()));
                try (FileChannel open = FileChannel.open(copy, StandardOpenOption.WRITE)) {
                    open.force(true);
                }
            }
        }
        sync(to);
        return to;
    }

    /** The ground first: without it the rest means nothing. */
    void delete() throws IOException {
        Files.deleteIfExists(folder.resolve(LAND));
        if (Files.isDirectory(folder)) {
            try (Stream<Path> left = Files.list(folder)) {
                for (Path file : left.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(folder);
        }
    }
}
