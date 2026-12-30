import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import javax.imageio.ImageIO;

/** Labels fan out from their exact time. Run through timeline.py. */
class Timeline {
    record Mark(double time, String view, String color, String text) {}

    static Color ink(String color) {
        return new Color(switch (color) {
            case "node" -> 0xa6caff;
            case "input" -> 0xf6d278;
            case "danger" -> 0xff9584;
            case "hit" -> 0x62debe;
            default -> 0xc4ccd8;
        });
    }

    static void label(Graphics2D g, String text, int x, int y, int size, String color) {
        g.setColor(ink(color));
        g.setFont(new Font("SansSerif", Font.BOLD, size));
        g.drawString(text, x, y);
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        var input = new Scanner(System.in);
        List<Mark> marks = new ArrayList<>();
        while (input.hasNextDouble()) {
            marks.add(new Mark(input.nextDouble(), input.next(), input.next(), input.nextLine().trim()));
        }
        double span = Math.max(0.5, Math.ceil(marks.getLast().time * 4) / 4);
        var out = new BufferedImage(1600, 680, BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x101926));
        g.fillRect(0, 0, 1600, 680);
        label(g, args[1], 36, 52, 30, "");
        label(g, "Input", 850, 48, 18, "input");
        label(g, "Move", 960, 48, 18, "node");
        label(g, "Contact / damage", 1070, 48, 18, "hit");
        label(g, "Guard / refusal", 1320, 48, 18, "danger");
        double step = span <= 2 ? .25 : span <= 6 ? .5 : Math.ceil(span / 10);
        for (double time = 0; time <= span; time += step) {
            int x = 150 + (int) (1270 * time / span);
            g.setColor(new Color(0x232f41));
            g.drawLine(x, 92, x, 595);
            label(g, "%.2f".formatted(time), x - 14, 625, 16, "");
        }
        label(g, "Elapsed seconds from first event   /   shared process clock", 150, 660, 16, "");
        for (String view : List.of("owner", "server")) {
            boolean owner = view.equals("owner");
            int y = owner ? 320 : 367;
            label(g, owner ? "CLIENT" : "SERVER", 35, y + 6, 19, "");
            g.setColor(new Color(0x53627a));
            g.drawLine(150, y, 1540, y);
            int[] right = new int[9];
            List<Runnable> labels = new ArrayList<>();
            for (var mark : marks) {
                if (!mark.view.equals(view)) continue;
                int x = 150 + (int) (1270 * mark.time / span);
                g.setFont(new Font("SansSerif", Font.BOLD, 16));
                int width = g.getFontMetrics().stringWidth(mark.text);
                int left = Math.min(x + 7, 1570 - width);
                int lane = 0;
                while (lane < right.length && right[lane] > left) lane++;
                if (lane == right.length) throw new IllegalArgumentException("Too many simultaneous labels");
                right[lane] = left + width + 16;
                int at = y + (owner ? -1 : 1) * (29 + lane * 24);
                g.setColor(ink(mark.color).darker());
                g.drawLine(x, y, x, at);
                g.setColor(ink(mark.color));
                g.fillOval(x - 4, y - 4, 9, 9);
                labels.add(() -> {
                    g.setColor(new Color(0x101926));
                    g.fillRect(left - 2, at - 10, width + 4, 20);
                    label(g, mark.text, left, at + 5, 16, mark.color);
                });
            }
            labels.forEach(Runnable::run);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args[0]));
    }
}
