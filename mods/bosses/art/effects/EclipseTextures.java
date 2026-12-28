import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints the pictures of Morwenna's halo. Each goes round a ring from left to right, with the
 * ring's inner edge at the top. Run from the repository root:
 * java mods/bosses/art/effects/EclipseTextures.java mods/bosses/src/main/resources/assets/slop_bosses/textures/effect
 */
public class EclipseTextures {
    static final Random CHANCE = new Random(605);

    public static void main(String[] args) throws Exception {
        File to = new File(args[0]);
        ImageIO.write(shadow(), "png", new File(to, "eclipse_shadow.png"));
        ImageIO.write(rim(false), "png", new File(to, "eclipse_rim.png"));
        ImageIO.write(rim(true), "png", new File(to, "eclipse_arc.png"));
        ImageIO.write(glow(), "png", new File(to, "eclipse_glow.png"));
        ImageIO.write(thorns(), "png", new File(to, "eclipse_thorns.png"));
    }

    static int argb(float a, int rgb, float bright) {
        int r = Math.min(255, Math.round((rgb >> 16 & 255) * bright));
        int g = Math.min(255, Math.round((rgb >> 8 & 255) * bright));
        int b = Math.min(255, Math.round((rgb & 255) * bright));
        return Math.round(Math.clamp(a, 0, 1) * 255) << 24 | r << 16 | g << 8 | b;
    }

    static int mix(int a, int b, float k) {
        int c = 0;
        for (int i = 0; i < 24; i += 8) {
            c |= Math.round((a >> i & 255) + ((b >> i & 255) - (a >> i & 255)) * k) << i;
        }
        return c;
    }

    /** The edge of the black disc: nothing at the inside, black against the rim. */
    static BufferedImage shadow() {
        BufferedImage image = new BufferedImage(32, 12, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 32; x++) {
            for (int y = 0; y < 12; y++) {
                float t = y / 11F;
                // In steps, as painted by hand, and each column a little different.
                float a = (float) Math.pow(t, 1.7) + (CHANCE.nextFloat() - 0.5F) * 0.14F * (1 - t);
                a = Math.round(a * 5) / 5F;
                image.setRGB(x, y, argb(a * 0.97F, 0x070304, 1));
            }
        }
        return image;
    }

    /** The bright line where the sun shows past the disc; dimmer and thinner for the outer arcs. */
    static BufferedImage rim(boolean arc) {
        int[] rows =
                arc
                        ? new int[] {0x8a2a0a, 0xffc66a, 0xf07a22, 0x8a2408}
                        : new int[] {0x8a1e08, 0xffe2a0, 0xfff7e0, 0xffcf70, 0xf2681e, 0xa5280a};
        BufferedImage image = new BufferedImage(32, rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 32; x++) {
            float bright = 0.9F + 0.2F * CHANCE.nextFloat();
            boolean bead = !arc && CHANCE.nextInt(11) == 0;
            for (int y = 0; y < rows.length; y++) {
                boolean outside = y == 0 || y == rows.length - 1;
                float a = outside ? (bead ? 1 : 0.55F + 0.35F * CHANCE.nextFloat()) : 1;
                int color = bead && !outside ? mix(rows[y], 0xffffff, 0.5F) : rows[y];
                image.setRGB(x, y, argb(a, color, bright));
            }
        }
        return image;
    }

    /** Light around the rim: strongest on it, far reaching outward, with streaks. */
    static BufferedImage glow() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 32; x++) {
            float streak = 0.75F + 0.5F * CHANCE.nextFloat();
            float reach = 0.7F + 0.6F * CHANCE.nextFloat();
            for (int y = 0; y < 32; y++) {
                float t = (y + 0.5F) / 32;
                float from = t - 0.31F;
                float light =
                        from < 0
                                ? (float) Math.exp(from * 16)
                                : (float) Math.exp(-from * 6.5F / reach) * streak;
                // Nothing at either edge, or the band would show.
                light *= Math.min(1, Math.min(t, 1 - t) * 8);
                light = Math.round(light * 12) / 12F;
                image.setRGB(x, y, argb(1, mix(0xb02a08, 0xffa040, Math.min(1, light * 1.2F)), light));
            }
        }
        return image;
    }

    /** Two thorns of light a tile, a long one and a short one. */
    static BufferedImage thorns() {
        BufferedImage image = new BufferedImage(32, 24, BufferedImage.TYPE_INT_ARGB);
        thorn(image, 8, 24);
        thorn(image, 24, 15);
        return image;
    }

    static void thorn(BufferedImage image, int x, int length) {
        for (int y = 0; y < length; y++) {
            float t = y / (float) (length - 1);
            int color = mix(0xfff3d0, 0xf0621c, Math.min(1, t * 1.3F));
            int half = t < 0.2F ? 1 : 0;
            for (int dx = -half - 1; dx <= half + 1; dx++) {
                boolean core = Math.abs(dx) <= half;
                if (core) {
                    image.setRGB(x + dx, y, argb(1, color, 1));
                } else if (t < 0.7F) {
                    image.setRGB(x + dx, y, argb(0.45F * (1 - t), 0xd0440f, 1));
                }
            }
        }
    }
}
