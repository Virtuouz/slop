package io.github.virtuouz.slop.testbed;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Hand Loom's launch settings to the film supervisor without putting the classpath in argv. */
public final class DuelLauncher {
    private DuelLauncher() {}

    public static void main(String[] args) throws Exception {
        var launch = new ArrayList<String>();
        launch.add(System.getProperty("java.home") + "/bin/java");
        for (String arg : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (arg.startsWith("-Dfabric.") || arg.startsWith("-Djava.library.path="))
                launch.add(arg);
        }
        Path path = Path.of("duel-classpath.txt").toAbsolutePath();
        Files.writeString(
                path,
                "-cp \"" + System.getProperty("java.class.path").replace("\\", "\\\\") + "\"");
        launch.add("@" + path);
        var command =
                new ArrayList<>(
                        List.of(
                                "python3",
                                System.getProperty("slop.duel.script"),
                                System.getProperty("slop.shots").strip()));
        command.addAll(launch);
        command.add("--");
        command.addAll(List.of(args));
        var process = new ProcessBuilder(command).inheritIO().start();
        if (process.waitFor() != 0) throw new IllegalStateException("Duel failed, see film/duel");
    }
}
