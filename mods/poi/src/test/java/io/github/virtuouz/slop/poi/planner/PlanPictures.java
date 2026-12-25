package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Zone;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/** A plan's room map and floor plans as pictures, the rooms in the colors of their zones. */
final class PlanPictures {
    /** As {@link LayoutText} names the spots. */
    private static final String SPOTS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDFGIJKMNOPQRTUVWXYZ";

    private static final Color PAPER = new Color(246, 243, 236);
    private static final Color INK = new Color(40, 36, 34);
    private static final Font TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 16);
    private static final Font TEXT = new Font(Font.SANS_SERIF, Font.PLAIN, 13);

    private PlanPictures() {}

    static Color color(Zone zone) {
        return switch (zone) {
            case ENTRANCE -> new Color(150, 214, 140);
            case PUBLIC -> new Color(244, 214, 110);
            case PRIVATE -> new Color(146, 190, 236);
            case CORE -> new Color(228, 142, 184);
        };
    }

    private static String shortName(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    /** Columns by the steps from the entrance, the main route along the top. */
    static void map(Path file, String title, Plan plan) {
        RoomMap map = plan.map();
        List<SpotFacts> facts = MapFacts.of(map);
        int[] x = new int[facts.size()];
        int[] y = new int[facts.size()];
        List<Integer> rows = new ArrayList<>();
        List<Integer> order = new ArrayList<>(map.route());
        facts.forEach(fact -> {
            if (!order.contains(fact.spot())) {
                order.add(fact.spot());
            }
        });
        for (int spot : order) {
            int column = facts.get(spot).roomsFromEntrance();
            while (rows.size() <= column) {
                rows.add(map.route().isEmpty() ? 0 : 1);
            }
            int row = map.route().contains(spot) ? 0 : rows.get(column);
            if (!map.route().contains(spot)) {
                rows.set(column, row + 1);
            }
            x[spot] = 90 + column * 150;
            y[spot] = 120 + row * 90;
        }
        int width = Math.max(900, rows.size() * 150 + 40);
        int height = 130 + rows.stream().mapToInt(Integer::intValue).max().orElse(1) * 90;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(image, title);
        legend(g, 40);
        g.drawString("lines: thick main route, red locked, dashed hidden, blue shortcut", 340, 52);
        for (RoomMap.Connection way : map.connections()) {
            boolean route =
                    map.route().contains(way.from())
                            && map.route().contains(way.to())
                            && Math.abs(
                                            map.route().indexOf(way.from())
                                                    - map.route().indexOf(way.to()))
                                    == 1;
            float thick = route ? 6 : 2;
            Stroke stroke =
                    way.mark() == RoomMap.Mark.SECRET
                            ? new BasicStroke(
                                    thick,
                                    BasicStroke.CAP_BUTT,
                                    BasicStroke.JOIN_MITER,
                                    10,
                                    new float[] {7, 6},
                                    0)
                            : new BasicStroke(thick);
            g.setStroke(stroke);
            g.setColor(
                    switch (way.mark()) {
                        case LOCKED -> new Color(200, 50, 40);
                        case SHORTCUT -> new Color(40, 110, 200);
                        default -> new Color(110, 104, 96);
                    });
            g.drawLine(x[way.from()], y[way.from()], x[way.to()], y[way.to()]);
        }
        g.setStroke(new BasicStroke(1.5f));
        for (SpotFacts fact : facts) {
            int spot = fact.spot();
            g.setColor(color(fact.zone()));
            g.fillRoundRect(x[spot] - 62, y[spot] - 24, 124, 48, 16, 16);
            g.setColor(INK);
            g.drawRoundRect(x[spot] - 62, y[spot] - 24, 124, 48, 16, 16);
            center(
                    g,
                    map.spots().get(spot).room().map(PlanPictures::shortName).orElse("-"),
                    x[spot],
                    y[spot] - 3);
            center(
                    g,
                    spot + String.format(Locale.ROOT, "  depth %.2f", fact.depth()),
                    x[spot],
                    y[spot] + 15);
        }
        write(file, image, g);
    }

    /** The floors side by side, then which letter is which room. */
    static void floors(Path file, String title, Plan plan) {
        int block = 10;
        List<List<String>> floors = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String line : LayoutText.draw(plan).split("\n")) {
            if (line.startsWith("floor ")) {
                names.add(line);
                floors.add(new ArrayList<>());
            } else if (!floors.isEmpty()) {
                floors.get(floors.size() - 1).add(line);
            }
        }
        // All floors share one corner, but each dropped its empty lines.
        int indent =
                floors.stream()
                        .flatMap(List::stream)
                        .mapToInt(line -> line.length() - line.stripLeading().length())
                        .min()
                        .orElse(0);
        int wide =
                floors.stream().flatMap(List::stream).mapToInt(String::length).max().orElse(1)
                        - indent;
        int deep = floors.stream().mapToInt(List::size).max().orElse(1);
        int cellWide = Math.max((wide + 2) * block, 150);
        int cellDeep = deep * block + 30;
        int across = Math.max(1, Math.min(floors.size(), 1100 / cellWide));
        int down = (floors.size() + across - 1) / across;
        List<SpotFacts> facts = MapFacts.of(plan.map());
        int listTop = 70 + down * cellDeep;
        BufferedImage image =
                new BufferedImage(
                        Math.max(across * cellWide, 660),
                        listTop + ((facts.size() + 1) / 2) * 20 + 60,
                        BufferedImage.TYPE_INT_RGB);
        Graphics2D g = graphics(image, title);
        legend(g, 40);
        for (int f = 0; f < floors.size(); f++) {
            int left = f % across * cellWide + block;
            int top = f / across * cellDeep + 70;
            g.setColor(INK);
            g.setFont(TEXT);
            g.drawString(names.get(f), left, top + 14);
            List<String> lines = floors.get(f);
            for (int z = 0; z < lines.size(); z++) {
                String line = lines.get(z);
                for (int col = indent; col < line.length(); col++) {
                    char symbol = line.charAt(col);
                    Color color = color(symbol, facts);
                    if (color != null) {
                        g.setColor(color);
                        g.fillRect(
                                left + (col - indent) * block, top + 20 + z * block, block, block);
                    }
                }
            }
            label(g, lines, indent, left, top + 20, block);
        }
        g.setFont(TEXT);
        for (SpotFacts fact : facts) {
            int column = fact.spot() % 2;
            int left = 12 + column * 320;
            int top = listTop + fact.spot() / 2 * 20;
            g.setColor(color(fact.zone()));
            g.fillRect(left, top, 14, 14);
            g.setColor(INK);
            g.drawString(
                    SPOTS.charAt(fact.spot() % SPOTS.length())
                            + "  "
                            + plan.map()
                                    .spots()
                                    .get(fact.spot())
                                    .room()
                                    .map(PlanPictures::shortName)
                                    .orElse("-")
                            + " ("
                            + fact.zone().name().toLowerCase(Locale.ROOT)
                            + ")",
                    left + 20,
                    top + 12);
        }
        int foot = listTop + ((facts.size() + 1) / 2) * 20 + 22;
        g.drawString("Doors: brown, red locked, purple hidden, blue shortcut.", 12, foot);
        g.drawString(
                "Green E: way in. S, @, H: stairs, spiral, ladder. North is up.", 12, foot + 20);
        write(file, image, g);
    }

    /** Each room's letter once, in the middle of it, and the letters of stairs and the way in. */
    private static void label(
            Graphics2D g, List<String> lines, int indent, int left, int top, int block) {
        g.setColor(INK);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        java.util.Map<Character, int[]> sums = new java.util.TreeMap<>();
        for (int z = 0; z < lines.size(); z++) {
            for (int x = indent; x < lines.get(z).length(); x++) {
                char symbol = lines.get(z).charAt(x);
                if (SPOTS.indexOf(symbol) >= 0 || "S@HE".indexOf(symbol) >= 0) {
                    int[] sum = sums.computeIfAbsent(symbol, s -> new int[3]);
                    sum[0] += x - indent;
                    sum[1] += z;
                    sum[2]++;
                }
            }
        }
        sums.forEach((symbol, sum) ->
                center(
                        g,
                        String.valueOf(symbol),
                        left + sum[0] * block / sum[2] + block / 2,
                        top + sum[1] * block / sum[2] + block));
    }

    private static Color color(char symbol, List<SpotFacts> facts) {
        return switch (symbol) {
            case ' ' -> null;
            case '#' -> new Color(78, 72, 68);
            case '+' -> new Color(176, 122, 60);
            case 'L' -> new Color(200, 50, 40);
            case '?' -> new Color(150, 60, 170);
            case '!' -> new Color(40, 110, 200);
            case ':' -> new Color(190, 182, 164);
            case 'E' -> new Color(30, 140, 60);
            case 'S', '@', 'H' -> new Color(255, 160, 50);
            // A letter beyond the spots there are can't come up; white would show it.
            default -> {
                int spot = SPOTS.indexOf(symbol);
                yield spot < 0 || spot >= facts.size()
                        ? Color.WHITE
                        : color(facts.get(spot).zone());
            }
        };
    }

    private static Graphics2D graphics(BufferedImage image, String title) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(PAPER);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setColor(INK);
        g.setFont(TITLE);
        g.drawString(title, 12, 24);
        g.setFont(TEXT);
        return g;
    }

    private static void legend(Graphics2D g, int top) {
        int left = 12;
        g.setFont(TEXT);
        for (Zone zone : Zone.values()) {
            g.setColor(color(zone));
            g.fillRect(left, top, 14, 14);
            g.setColor(INK);
            g.drawString(zone.name().toLowerCase(Locale.ROOT), left + 19, top + 12);
            left += 80;
        }
    }

    private static void center(Graphics2D g, String text, int x, int y) {
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, x - metrics.stringWidth(text) / 2, y);
    }

    private static void write(Path file, BufferedImage image, Graphics2D g) {
        g.dispose();
        try {
            Files.createDirectories(file.getParent());
            ImageIO.write(image, "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
