package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Support;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import org.joml.Vector3d;

/** Sample the packed tracks with the game's interpolation. motion.py lays out the chart. */
public final class MotionSheet {
    private MotionSheet() {}

    private static void sample(Path dir, String hand, double reach, double from, double to)
            throws IOException {
        var path = Preview.read(dir, "path/cut", BladePath.CODEC).tracks().get(hand);
        var support = Preview.read(dir, "support/cut", Support.CODEC);
        var rows = new ArrayList<double[]>();
        for (double t = from; t <= to; t += .125) {
            var root = support.art().root().at(t).place();
            var hips = support.pelvis().at(t).place().add(root);
            var grip = path.at(t);
            var q = grip.turn();
            var head = q.transform(new Vector3d(0, 0, reach)).add(grip.place()).add(root);
            rows.add(
                    new double[] {
                        t, head.x, head.y, head.z, hips.x, hips.y, hips.z, root.x, root.y, root.z,
                        q.x, q.y, q.z, q.w
                    });
        }
        Files.writeString(dir.resolve("motion.json"), new Gson().toJson(rows));
    }

    private record Mark(int color, float size, String text, double[] points) {}

    public static void main(String[] args) throws IOException {
        if (args.length == 5) {
            sample(
                    Path.of(args[0]),
                    args[1],
                    Double.parseDouble(args[2]),
                    Double.parseDouble(args[3]),
                    Double.parseDouble(args[4]));
            return;
        }
        var image = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x101925));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (var mark : new Gson().fromJson(Files.readString(Path.of(args[0])), Mark[].class)) {
            g.setColor(new Color(mark.color));
            var p = mark.points;
            if (mark.text != null) {
                g.setFont(
                        new Font(
                                Font.SANS_SERIF,
                                mark.size >= 15 ? Font.BOLD : Font.PLAIN,
                                (int) mark.size));
                g.drawString(mark.text, (float) p[0], (float) p[1]);
            } else {
                var line = new Path2D.Double();
                line.moveTo(p[0], p[1]);
                for (int i = 2; i < p.length; i += 2) line.lineTo(p[i], p[i + 1]);
                g.setStroke(
                        new BasicStroke(mark.size, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(line);
            }
        }
        g.dispose();
        ImageIO.write(image, "png", Path.of(args[1]).toFile());
    }
}
