package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Thousands of plans have to be testable without the game. */
class NoMinecraftTest {
    /**
     * The game's classes, and the rest of the mod, which may use them: a way in through another
     * package counts too.
     */
    private static final Pattern FORBIDDEN =
            Pattern.compile(
                    "net[/.]minecraft|net[/.]fabricmc"
                            + "|io[/.]github[/.]virtuouz[/.]slop[/.](?!poi[/.]planner[/.])");

    @Test
    void theCompiledPlannerNamesNoMinecraftClass() throws IOException, URISyntaxException {
        Path classes =
                Path.of(Planner.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                        .resolve("io/github/virtuouz/slop/poi/planner");
        List<String> found = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                checked++;
                // Class names are plain text in a class file.
                String content = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                if (FORBIDDEN.matcher(content).find()) {
                    found.add(classes.relativize(file).toString());
                }
            }
        }
        assertTrue(checked > 20, "Only " + checked + " classes found in " + classes);
        assertEquals(List.of(), found);
    }
}
