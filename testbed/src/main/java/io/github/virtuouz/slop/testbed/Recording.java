package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Record at capture time. An archived tree can supply its revision explicitly. */
public final class Recording {
    private Recording() {}

    private static String commit() {
        String supplied = System.getProperty("slop.filmCommit", "");
        if (!supplied.isBlank()) return supplied;
        try {
            var git = new ProcessBuilder("git", "rev-parse", "HEAD").start();
            String id =
                    new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            if (git.waitFor() == 0 && !id.isEmpty()) return id;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new IllegalStateException("Supply -PfilmCommit outside Git", e);
        }
        throw new IllegalStateException("Supply -PfilmCommit outside Git");
    }

    private static final String REVISION = commit();

    public static JsonObject start(String source, String camera, double rate, int samples) {
        var info = new JsonObject();
        info.addProperty("commit", REVISION);
        info.addProperty("source", source);
        info.addProperty("camera", camera);
        info.addProperty("tick_rate", rate);
        info.addProperty("frame_rate", rate * samples);
        info.addProperty("frames_per_tick", samples);
        return info;
    }
}
