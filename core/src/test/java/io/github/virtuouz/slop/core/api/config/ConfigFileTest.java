package io.github.virtuouz.slop.core.api.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.CoreConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
    @TempDir Path dir;
    private Path path;
    private ConfigFile<CoreConfig> config;

    @BeforeEach
    void setUp() {
        path = dir.resolve("test.json");
        config = new ConfigFile<>("test", path, CoreConfig.CODEC, CoreConfig.DEFAULT);
    }

    @Test
    void writesDefaultsWhenMissing() throws IOException {
        assertTrue(config.load());
        assertTrue(Files.readString(path).contains("\"debug_logging\": false"));
        assertEquals(CoreConfig.DEFAULT, config.get());
    }

    @Test
    void savedValuesSurviveReload() {
        assertTrue(config.save(new CoreConfig(true, true, 2)));
        assertTrue(config.load());
        assertTrue(config.get().debugLogging());
    }

    @Test
    void missingSettingsAreAddedToTheFile() throws IOException {
        Files.writeString(path, "{\"other\": 1}");
        assertTrue(config.load());
        assertEquals(CoreConfig.DEFAULT, config.get());
        assertTrue(Files.readString(path).contains("\"debug_logging\": false"));
        assertTrue(Files.readString(path).contains("\"other\": 1"));
    }

    @Test
    void brokenFileKeepsValuesAndIsNotOverwritten() throws IOException {
        config.save(new CoreConfig(true, true, 2));
        for (String broken :
                new String[] {"{ oops", "{\"debug_logging\": \"maybe\"}", "", "null", "[]"}) {
            Files.writeString(path, broken);
            assertFalse(config.load());
            assertTrue(config.get().debugLogging());
            assertEquals(broken, Files.readString(path));
        }
    }

    @Test
    void deletedFileIsRecreatedWithDefaults() {
        config.save(new CoreConfig(true, true, 2));
        assertTrue(path.toFile().delete());
        assertTrue(config.load());
        assertEquals(CoreConfig.DEFAULT, config.get());
    }

    @Test
    void savingOverBrokenFileKeepsBackup() throws IOException {
        Files.writeString(path, "{ oops");
        assertFalse(config.load());
        assertTrue(config.save(new CoreConfig(true, true, 2)));
        assertEquals("{ oops", Files.readString(dir.resolve("test.json.bak")));
        assertTrue(config.load());
        assertTrue(config.get().debugLogging());
    }

    @Test
    void newerFilesAreNotUpgraded() throws IOException {
        var upgraded =
                new ConfigFile<>(
                        "test",
                        path,
                        CoreConfig.CODEC,
                        CoreConfig.DEFAULT,
                        new ConfigFile.Upgrade(2, Set.of("debug_logging")));
        Files.writeString(path, "{\"config_version\": 3, \"debug_logging\": true}");
        assertTrue(upgraded.load());
        assertTrue(upgraded.get().debugLogging());
        assertFalse(Files.exists(dir.resolve("test.json.old")));
    }
}
