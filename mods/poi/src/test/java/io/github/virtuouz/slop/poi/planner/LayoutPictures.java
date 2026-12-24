package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Draws the text of {@link LayoutText} as a picture, the floors side by side. */
final class LayoutPictures {
    private static final int BLOCK = 9;

    private LayoutPictures() {}

    static void write(Path file, String title, Plan plan) {
        List<List<String>> floors = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String line : LayoutText.draw(plan).split("\n")) {
            if (line.startsWith("floor ")) {
                names.add(line);
                floors.add(new ArrayList<>());
            } else {
                floors.get(floors.size() - 1).add(line);
            }
        }
        // All floors share one corner, but each dropped its empty lines.
        int wide = floors.stream().flatMap(List::stream).mapToInt(String::length).max().orElse(1);
        int indent =
                floors.stream()
                        .flatMap(List::stream)
                        .mapToInt(line -> line.length() - line.stripLeading().length())
                        .min()
                        .orElse(0);
        wide -= indent;
        int deep = floors.stream().mapToInt(List::size).max().orElse(1);
        int across = Math.min(floors.size(), Math.max(1, 1400 / ((wide + 2) * BLOCK)));
        int down = (floors.size() + across - 1) / across;
        int cellWide = Math.max((wide + 2) * BLOCK, 120);
        int cellDeep = deep * BLOCK + 30;
        BufferedImage image =
                new BufferedImage(
                        Math.max(across * cellWide, 500),
                        down * cellDeep + 24,
                        BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(245, 242, 235));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        g.drawString(title, 6, 17);
        for (int f = 0; f < floors.size(); f++) {
            int left = f % across * cellWide + BLOCK;
            int top = f / across * cellDeep + 24;
            g.setColor(Color.BLACK);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.drawString(names.get(f), left, top + 14);
            List<String> lines = floors.get(f);
            for (int z = 0; z < lines.size(); z++) {
                String line = lines.get(z);
                for (int x = indent; x < line.length(); x++) {
                    block(g, left + (x - indent) * BLOCK, top + 20 + z * BLOCK, line.charAt(x));
                }
            }
        }
        g.dispose();
        try {
            Files.createDirectories(file.getParent());
            ImageIO.write(image, "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void block(Graphics2D g, int x, int y, char symbol) {
        Color color =
                switch (symbol) {
                    case ' ' -> null;
                    case '#' -> new Color(70, 66, 62);
                    case '+' -> new Color(196, 140, 70);
                    case 'L' -> new Color(200, 50, 40);
                    case '?' -> new Color(150, 60, 170);
                    case '!' -> new Color(40, 110, 200);
                    case ':' -> new Color(178, 170, 150);
                    case 'E' -> new Color(40, 170, 70);
                    case 'S' -> new Color(235, 190, 40);
                    case '@' -> new Color(240, 140, 20);
                    case 'H' -> new Color(120, 90, 40);
                    default -> Color.getHSBColor((symbol * 0.137f) % 1, 0.22f, 0.93f);
                };
        if (color == null) {
            return;
        }
        g.setColor(color);
        g.fillRect(x, y, BLOCK, BLOCK);
        if (color.getRed() > 200 && color.getGreen() > 195 && Character.isLetterOrDigit(symbol)) {
            g.setColor(new Color(0, 0, 0, 90));
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
            g.drawString(String.valueOf(symbol), x + 2, y + 8);
        }
    }
}
