import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;
import java.util.Scanner;
import javax.imageio.ImageIO;

/** Top-down projection of the two sampled edges. Run through contact_rows.py. */
class CombatOverlay {
    private static final Color OWNER = new Color(0x62e2cd);
    private static final Color REMOTE = new Color(0xffb763);
    private static final Color INK = new Color(0xf0f4fb);
    private static final Color MUTED = new Color(0xabbacd);

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        Scanner input = new Scanner(System.in);
        BufferedImage out = new BufferedImage(1024, 480, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x101927));
        g.fillRect(0, 0, 1024, 480);
        label(g, input.nextLine(), 36, 46, 22, INK);
        label(g, input.nextLine(), 36, 79, 16, MUTED);
        double[][] edges = new double[2][6];
        for (int i = 0; i < 2; i++) {
            int y = 145 + 128 * i;
            Color color = i == 0 ? OWNER : REMOTE;
            label(g, input.nextLine(), 36, y, 20, color);
            label(g, input.nextLine(), 36, y + 32, 17, INK);
            for (int k = 0; k < 6; k++) edges[i][k] = input.nextDouble();
            input.nextLine();
            double[] p = edges[i];
            String tip = "tip  %+.3f  %+.3f  %+.3f".formatted(p[3], p[4], p[5]);
            label(g, tip, 36, y + 60, 17, MUTED);
        }
        double[] a = edges[0];
        double[] b = edges[1];
        double gap = Math.hypot(Math.hypot(a[3] - b[3], a[4] - b[4]), a[5] - b[5]);
        label(g, "Tip separation   %.3f blocks".formatted(gap), 36, 430, 22, INK);
        plot(g, edges);
        g.dispose();
        ImageIO.write(out, "png", new File(args[0]));
    }

    private static void plot(Graphics2D g, double[][] edges) {
        g.setColor(new Color(0x29374a));
        for (int i = -4; i <= 4; i++) {
            g.drawLine(766 + i * 40, 110, 766 + i * 40, 430);
            g.drawLine(606, 270 + i * 40, 926, 270 + i * 40);
        }
        // Both edges share the owner's starting point as the origin.
        double[] origin = edges[0];
        double span = 0;
        for (double[] p : edges) {
            for (int j : new int[] {0, 2, 3, 5}) {
                span = Math.max(span, Math.abs(p[j] - origin[j % 3]));
            }
        }
        double scale = 145 / Math.max(span, .01);
        for (int i = 1; i >= 0; i--) {
            double[] p = edges[i];
            int x = 766 + (int) Math.round((p[3] - origin[0]) * scale);
            int y = 270 - (int) Math.round((p[5] - origin[2]) * scale);
            g.setColor(i == 0 ? OWNER : REMOTE);
            g.setStroke(new BasicStroke(i == 0 ? 4 : 9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(
                    766 + (int) Math.round((p[0] - origin[0]) * scale),
                    270 - (int) Math.round((p[2] - origin[2]) * scale),
                    x, y);
            g.fillOval(x - 7, y - 7, 14, 14);
        }
        label(g, "XZ   +Z up   %.3f blocks/grid".formatted(40 / scale), 606, 459, 15, MUTED);
    }

    private static void label(Graphics2D g, String text, int x, int y, int size, Color color) {
        g.setColor(color);
        g.setFont(new Font(Font.MONOSPACED, size >= 20 ? Font.BOLD : Font.PLAIN, size));
        g.drawString(text, x, y);
    }
}
