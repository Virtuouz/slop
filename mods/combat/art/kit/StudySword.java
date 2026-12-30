package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** One original straight sword for the preview and the disposable film pack. */
final class StudySword {
    // Distances from the grip as fractions of calibrated length.
    record Part(float start, float end, float width, float thickness, int paint) {}

    static final List<Part> PARTS =
            List.of(
                    new Part(-.20f, -.12f, .14f, .11f, 1),
                    new Part(-.12f, .18f, .08f, .07f, 0),
                    new Part(.16f, .225f, .43f, .09f, 1),
                    new Part(.225f, .32f, .19f, .065f, 2),
                    new Part(.32f, .89f, .15f, .056f, 2),
                    new Part(.89f, .95f, .105f, .05f, 2),
                    new Part(.95f, 1, .055f, .045f, 2));
    static final int[] PAINT = {0x865746, 0xe7ae60, 0xb1ecff};

    private StudySword() {}

    static void write(Path assets, float length) throws IOException {
        var texture = assets.resolve("sketch/textures/item/study.png");
        Files.createDirectories(texture.getParent());
        var swatch = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) swatch.setRGB(x, y, PAINT[x / 6]);
        ImageIO.write(swatch, "png", texture.toFile());

        // ItemGrip's default socket is 22% along the model diagonal.
        double grip = .22 * 16;
        double span = .78 * 16 * Math.sqrt(2);
        double scale = length / (span * .9375 / 16);
        var elements = new ArrayList<Object>();
        for (var part : PARTS) {
            double w = span * part.width / 2, d = span * part.thickness / 2;
            var faces = new HashMap<String, Object>();
            int u = 1 + part.paint * 6;
            for (var side : List.of("north", "south", "east", "west", "up", "down"))
                faces.put(side, Map.of("texture", "#particle", "uv", List.of(u, 1, u + 1, 2)));
            elements.add(
                    Map.of(
                            "from",
                            List.of(grip + span * part.start, grip - w, 8 - d),
                            "to",
                            List.of(grip + span * part.end, grip + w, 8 + d),
                            "rotation",
                            Map.of("origin", List.of(grip, grip, 8), "axis", "z", "angle", 45),
                            "faces",
                            faces));
        }
        var display = new HashMap<String, Object>();
        for (var view : List.of("thirdperson", "firstperson"))
            for (var arm : List.of("righthand", "lefthand"))
                display.put(view + "_" + arm, Map.of("scale", List.of(scale, scale, scale)));
        var model = assets.resolve("minecraft/models/item/iron_sword.json");
        Files.createDirectories(model.getParent());
        Files.writeString(
                model,
                new Gson()
                        .toJson(
                                Map.of(
                                        "display",
                                        display,
                                        "textures",
                                        Map.of("particle", "sketch:item/study"),
                                        "elements",
                                        elements)));
    }
}
