package io.github.virtuouz.slop.core.api.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.SlopCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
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

    private final String modId;
    private final Path path;
    private final Codec<T> codec;
    private volatile T value;

    /** Not registered, so {@code /slop reload} won't see it. Use {@link #register} in mods. */
    public ConfigFile(String modId, Path path, Codec<T> codec, T defaults) {
        this.modId = modId;
        this.path = path;
        this.codec = codec;
        this.value = defaults;
    }

    /** Creates and loads {@code config/<modId>.json}, writing the defaults if it is missing. */
    public static <T> ConfigFile<T> register(String modId, Codec<T> codec, T defaults) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(modId + ".json");
        ConfigFile<T> file = new ConfigFile<>(modId, path, codec, defaults);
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
            return save(value);
        }
        try {
            JsonElement json = JsonParser.parseString(Files.readString(path));
            value = codec.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new);
            if (addMissing(json, encode(value))) {
                write(json);
            }
            return true;
        } catch (IOException | JsonParseException e) {
            SlopCore.LOGGER.error("Could not read {}, keeping the current values", path, e);
            return false;
        }
    }

    /** Applies and writes new values. Returns false if they could not be written. */
    public boolean save(T newValue) {
        value = newValue;
        try {
            write(encode(newValue));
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
