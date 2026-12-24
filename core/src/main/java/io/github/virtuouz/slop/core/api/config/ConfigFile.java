package io.github.virtuouz.slop.core.api.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.SlopCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * One JSON settings file in the config folder, described by a codec.
 *
 * <p>Missing settings use their defaults. A file that can't be read is left alone, and the last
 * good values stay in use.
 */
public final class ConfigFile<T> {
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, ConfigFile<?>> ALL = new ConcurrentSkipListMap<>();
    private static final String VERSION = "config_version";

    /**
     * What to do with a file from an older version of a mod. A file holds every setting, so one
     * whose default changed would otherwise keep its old value next to the new ones.
     *
     * <p>The file's {@code config_version}, which the codec must write, tells how old it is. A file
     * with a lower number, or none, is first copied to {@code <name>.old}.
     *
     * @param version the current number
     * @param reset the top level settings that go back to their defaults
     */
    public record Upgrade(int version, Set<String> reset) {
        /** Changes an older file's settings. Returns false if the file isn't older. */
        private boolean apply(JsonElement json) {
            if (!json.isJsonObject()) {
                return false;
            }
            JsonObject file = json.getAsJsonObject();
            JsonElement found = file.get(VERSION);
            // Anything but a number is left for the codec to refuse.
            if (found != null
                    && !(found.isJsonPrimitive()
                            && found.getAsJsonPrimitive().isNumber()
                            && found.getAsInt() < version)) {
                return false;
            }
            reset.forEach(file::remove);
            file.addProperty(VERSION, version);
            return true;
        }
    }

    private final String modId;
    private final Path path;
    private final Codec<T> codec;
    private final T defaults;
    private final Optional<Upgrade> upgrade;
    private volatile T value;
    private volatile boolean unreadable;

    /** Not registered, so {@code /slop reload} won't see it. Use {@link #register} in mods. */
    public ConfigFile(String modId, Path path, Codec<T> codec, T defaults) {
        this(modId, path, codec, defaults, Optional.empty());
    }

    /** Like the one above, for a file that older versions of the mod wrote differently. */
    public ConfigFile(String modId, Path path, Codec<T> codec, T defaults, Upgrade upgrade) {
        this(modId, path, codec, defaults, Optional.of(upgrade));
    }

    private ConfigFile(
            String modId, Path path, Codec<T> codec, T defaults, Optional<Upgrade> upgrade) {
        this.modId = modId;
        this.path = path;
        this.codec = codec;
        this.defaults = defaults;
        this.upgrade = upgrade;
        this.value = defaults;
    }

    /** Creates and loads {@code config/<modId>.json}, writing the defaults if it is missing. */
    public static <T> ConfigFile<T> register(String modId, Codec<T> codec, T defaults) {
        return register(modId, codec, defaults, Optional.empty());
    }

    /** Like the one above, for a file that older versions of the mod wrote differently. */
    public static <T> ConfigFile<T> register(
            String modId, Codec<T> codec, T defaults, Upgrade upgrade) {
        return register(modId, codec, defaults, Optional.of(upgrade));
    }

    private static <T> ConfigFile<T> register(
            String modId, Codec<T> codec, T defaults, Optional<Upgrade> upgrade) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(modId + ".json");
        ConfigFile<T> file = new ConfigFile<>(modId, path, codec, defaults, upgrade);
        if (ALL.putIfAbsent(modId, file) != null) {
            throw new IllegalStateException("Config already registered for " + modId);
        }
        file.load();
        return file;
    }

    public static Collection<ConfigFile<?>> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    public String modId() {
        return modId;
    }

    /** The current values. Read this each time instead of keeping a copy, so reloads apply. */
    public T get() {
        return value;
    }

    /** Reads the file again. Returns false, and keeps the current values, if it can't be read. */
    public boolean load() {
        if (Files.notExists(path)) {
            unreadable = false;
            return save(defaults);
        }
        JsonElement json;
        boolean changed;
        boolean older;
        try {
            json = JsonParser.parseString(Files.readString(path));
            older = upgrade.isPresent() && upgrade.get().apply(json);
            T read = codec.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new);
            changed = addMissing(json, encode(read)) || older;
            value = read;
            unreadable = false;
        } catch (IOException | RuntimeException e) {
            unreadable = true;
            SlopCore.LOGGER.error("Could not read {}, keeping the current values", path, e);
            return false;
        }
        if (changed) {
            try {
                if (older) {
                    // Nothing is written unless the old file is safe.
                    Path kept = keepOld();
                    write(json);
                    SlopCore.LOGGER.warn(
                            "Upgraded {}. These settings are back to their defaults: {}. The old"
                                    + " file was kept as {}",
                            path,
                            String.join(", ", upgrade.get().reset()),
                            kept.getFileName());
                } else {
                    write(json);
                }
            } catch (IOException e) {
                // The values were read and are in use, so this isn't a failed load.
                SlopCore.LOGGER.warn("Could not add new settings to {}", path, e);
                // A later save then keeps a copy of the file that couldn't be upgraded.
                unreadable = older;
            }
        }
        return true;
    }

    /** Copies the file to {@code <name>.old}, without ever replacing an earlier copy. */
    private Path keepOld() throws IOException {
        byte[] current = Files.readAllBytes(path);
        for (int number = 1; ; number++) {
            String suffix = number == 1 ? ".old" : ".old." + number;
            Path copy = path.resolveSibling(path.getFileName() + suffix);
            if (Files.notExists(copy)) {
                return Files.copy(path, copy);
            }
            if (Arrays.equals(Files.readAllBytes(copy), current)) {
                return copy;
            }
        }
    }

    /**
     * Applies and writes new values. Returns false if they could not be written. A file that
     * couldn't be read is first copied to {@code <name>.bak}, so mistakes can still be fixed by
     * hand.
     */
    public boolean save(T newValue) {
        value = newValue;
        try {
            if (unreadable && Files.exists(path)) {
                Path backup = path.resolveSibling(path.getFileName() + ".bak");
                Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            write(encode(newValue));
            unreadable = false;
            return true;
        } catch (IOException | JsonParseException e) {
            SlopCore.LOGGER.error("Could not write {}", path, e);
            return false;
        }
    }

    private JsonElement encode(T toEncode) {
        return codec.encodeStart(JsonOps.INSTANCE, toEncode).getOrThrow(JsonParseException::new);
    }

    private void write(JsonElement json) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(json) + "\n");
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Adds settings that a mod update introduced, and keeps everything already in the file. */
    private static boolean addMissing(JsonElement file, JsonElement complete) {
        if (!file.isJsonObject() || !complete.isJsonObject()) {
            return false;
        }
        boolean changed = false;
        for (Map.Entry<String, JsonElement> entry : complete.getAsJsonObject().entrySet()) {
            JsonElement existing = file.getAsJsonObject().get(entry.getKey());
            if (existing == null) {
                file.getAsJsonObject().add(entry.getKey(), entry.getValue());
                changed = true;
            } else {
                changed |= addMissing(existing, entry.getValue());
            }
        }
        return changed;
    }
}
