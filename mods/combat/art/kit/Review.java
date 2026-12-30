package io.github.virtuouz.slop.combat.impl.clip;

import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import javax.imageio.ImageIO;

/** Pastes panels of several sheets into one overview. review.py decides the layout. */
public final class Review {
    private Review() {}

    public static void main(String[] args) throws IOException {
        var lines = Files.readAllLines(Path.of(args[0]));
        var size = lines.getFirst().split(" ");
        var image =
                new BufferedImage(
                        Integer.parseInt(size[0]),
                        Integer.parseInt(size[1]),
                        BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x0d131c));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        var sheets = new HashMap<String, BufferedImage>();
        for (var line : lines.subList(1, lines.size())) {
            // paste x y w h sx sy sw sh file, or text x y size words
            var part = line.split(" ", line.startsWith("text") ? 5 : 10);
            int x = Integer.parseInt(part[1]), y = Integer.parseInt(part[2]);
            if (part[0].equals("text")) {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Integer.parseInt(part[3])));
                g.setColor(new Color(0xe7ae60));
                g.drawString(part[4], x, y);
                continue;
            }
            var sheet = sheets.get(part[9]);
            if (sheet == null) sheets.put(part[9], sheet = ImageIO.read(Path.of(part[9]).toFile()));
            int w = Integer.parseInt(part[3]), h = Integer.parseInt(part[4]);
            int sx = Integer.parseInt(part[5]), sy = Integer.parseInt(part[6]);
            int sw = Integer.parseInt(part[7]), sh = Integer.parseInt(part[8]);
            g.drawImage(sheet, x, y, x + w, y + h, sx, sy, sx + sw, sy + sh, null);
        }
        g.dispose();
        ImageIO.write(image, "png", Path.of(args[1]).toFile());
    }
}
