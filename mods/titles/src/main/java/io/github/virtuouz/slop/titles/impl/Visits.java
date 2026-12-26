package io.github.virtuouz.slop.titles.impl;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a player has seen in which world, for the cards of a first time. Kept in the player's own
 * game, so that it works on any server.
 */
public final class Visits {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_titles");
    private static final int MOST_WORLDS = 200;

    private final Path file;
    private final Map<String, Set<String>> worlds = new LinkedHashMap<>();

    public Visits(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) {
                Map<String, LinkedHashSet<String>> found =
                        new Gson()
                                .fromJson(
                                        Files.readString(file),
                                        new TypeToken<
                                                LinkedHashMap<
                                                        String,
                                                        LinkedHashSet<String>>>() {}.getType());
                if (found != null) {
                    worlds.putAll(found);
                }
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Could not read {}, so every place is new again", file, e);
        }
    }

    public boolean knows(String world, String thing) {
        return worlds.getOrDefault(world, Set.of()).contains(thing);
    }

    public void add(String world, String thing) {
        // The world visited last goes to the end, and the oldest are forgotten.
        Set<String> seen = worlds.remove(world);
        if (seen == null) {
            seen = new LinkedHashSet<>();
        }
        worlds.put(world, seen);
        if (seen.add(thing)) {
            while (worlds.size() > MOST_WORLDS) {
                worlds.remove(worlds.keySet().iterator().next());
            }
            save();
        }
    }

    public void forget(String world) {
        if (worlds.remove(world) != null) {
            save();
        }
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new Gson().toJson(worlds));
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file, e);
        }
    }
}
