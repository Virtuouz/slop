package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Inspect the same interpolated joints as the film stand, without a game or camera. */
final class PlantReport {
    private PlantReport() {}

    public static void main(String[] args) throws IOException {
        String prefix = "figure stage ";
        var line =
                Files.readAllLines(Path.of(args[0])).stream()
                        .map(String::strip)
                        .filter(s -> s.contains(" " + prefix))
                        .skip(Integer.parseInt(args[1]))
                        .findFirst()
                        .orElseThrow();
        var clip =
                FigureClip.read(
                        line.substring(line.indexOf(prefix) + prefix.length(), line.indexOf(';')));
        float end = Float.parseFloat(args[2]);
        float floor = Float.parseFloat(args[3]);
        var proposals = FootPlant.detect(clip::raw, clip.space(), floor, end, 1f / 3, .08f, .13f);
        System.out.println(new Gson().toJson(proposals));
        if (clip.plants() != null) report(clip.plants(), clip.space(), clip::raw, clip::step);
    }

    static void report(
            List<FootPlant> spans,
            FootPlant.Space space,
            FootPlant.Motion raw,
            FootPlant.Motion planted) {
        float before = 0, after = 0;
        for (var span : spans) {
            float a = span.slide(raw, space, 1f / 6);
            float b = span.slide(planted, space, 1f / 6);
            var target =
                    span.at() == null
                            ? raw.sample(span.foot(), span.from()).sole()
                            : space.model(span.at());
            float error =
                    target.distance(planted.sample(span.foot(), span.from()).sole())
                            * space.pixel();
            before = Math.max(before, a);
            after = Math.max(after, b);
            System.out.printf(
                    Locale.ROOT,
                    "%s %.3f–%.3f %.6f -> %.6f, landing error %.6f%n",
                    span.foot(),
                    span.from(),
                    span.to(),
                    a,
                    b,
                    error);
        }
        System.out.printf(Locale.ROOT, "Worst slide in blocks %.6f -> %.6f%n", before, after);
    }
}
