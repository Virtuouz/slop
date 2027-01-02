import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Plot world heights and speed from review.py with a shared time axis. */
class Chart {
    public static void main(String[] args) throws IOException {
        var lines = Files.readAllLines(Path.of(args[0]));
        var rows = lines.stream().skip(1)
                .map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray())
                .toList();
        var image = new BufferedImage(1240, 922, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x111C28));
        g.fillRect(0, 0, 1240, 922);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 25));
        g.drawString("Main attack    /    world motion", 75, 43);
        int[] colors = {0xFFC45C, 0x61E5CE, 0xAFA8FF, 0x61E5CE, 0xFFC45C};
        String[] labels = {"Drum height    (blocks)", "Hip height    (blocks)", "Drum speed    (blocks/s)",
                "Hip speed    (blocks/s)", "Chest speed    (blocks/s)"};
        double[] steps = {1, .25, 6, 2, 2};
        double duration = rows.getLast()[0];
        for (int j = 0; j < 5; j++) {
            int bottom = 231 + 202 * Math.min(j, 3);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            for (int i = 0; j != 4 && i <= 4; i++) {
                int y = bottom - i * 34;
                g.setColor(new Color(0x304357));
                g.drawLine(76, y, 1196, y);
                g.setColor(new Color(0xBCCDD8));
                g.drawString(Double.toString(i * steps[j]), 28, y + 5);
            }
            for (int i = 0; j != 4 && i <= duration; i++) {
                int x = 76 + (int) (1120 * i / duration);
                g.setColor(new Color(0x304357));
                g.drawLine(x, bottom - 136, x, bottom);
                if (j == 3) {
                    g.setColor(Color.WHITE);
                    g.drawString(i + " s", x, bottom + 28);
                    g.drawString(i * 20 + " t", x, bottom + 54);
                }
            }
            g.setColor(new Color(colors[j]));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            g.drawString(labels[j], j == 4 ? 320 : 76, bottom - 151);
            g.setStroke(new BasicStroke(3));
            int x = 76;
            int y = bottom;
            for (double[] row : rows) {
                int nextX = 76 + (int) Math.round(1120 * row[0] / duration);
                int nextY = bottom - (int) Math.round(row[j + 2] * 34 / steps[j]);
                if (row[0] > 0) {
                    g.drawLine(x, y, nextX, nextY);
                }
                x = nextX;
                y = nextY;
            }
            g.setStroke(new BasicStroke(1));
        }
        g.dispose();
        ImageIO.write(image, "png", Path.of(args[1]).toFile());
    }
}
