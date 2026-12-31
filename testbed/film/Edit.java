import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;

/** Compose indexed stage exposures in display RGB. See README.md for the layer order. */
class Edit {
    private final Path root;
    private int width;
    private int height;
    private final Map<String, String> firstSource = new HashMap<>();
    private final Map<String, Integer> firstOutput = new HashMap<>();

    Edit(Path root) {
        this.root = root;
    }

    private int[] read(String name) throws IOException {
        if (name.equals("-")) {
            return null;
        }
        BufferedImage image = ImageIO.read(root.resolve(name).toFile());
        if (image == null) {
            throw new IOException("Unreadable image " + name);
        }
        if (width == 0) {
            width = image.getWidth();
            height = image.getHeight();
        }
        if (image.getWidth() != width || image.getHeight() != height) {
            throw new IOException("Wrong canvas size for " + name);
        }
        return image.getRGB(0, 0, width, height, null, 0, width);
    }

    private static int mix(int a, int b, int weight, int scale) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >>> shift) & 255;
            int y = (b >>> shift) & 255;
            rgb |= ((x * (scale - weight) + y * weight + scale / 2) / scale) << shift;
        }
        return rgb;
    }

    private static int over(int base, int layer) {
        return mix(base, layer, layer >>> 24, 255);
    }

    static int compose(int a, int b, int weight, int matte, int glow, int type) {
        return over(over(over(mix(a, b, weight, 1000), matte), glow), type);
    }

    private static int pixel(int[] layer, int i) {
        return layer == null ? 0 : layer[i];
    }

    private static String fingerprint(int[] pixels) {
        CRC32 crc = new CRC32();
        for (int p : pixels) {
            crc.update(p >>> 16);
            crc.update(p >>> 8);
            crc.update(p);
        }
        return HexFormat.of().toHexDigits((int) crc.getValue());
    }

    private String duplicate(String path, int[] pixels) {
        if (pixels == null) {
            return "-";
        }
        String first = firstSource.putIfAbsent(fingerprint(pixels), path);
        return first == null ? "-" : first.equals(path) ? "reuse" : first;
    }

    void export(Path list, Path out) throws IOException {
        Files.createDirectory(out);
        try (PrintWriter log = new PrintWriter(Files.newBufferedWriter(out.resolve("index.tsv")))) {
            log.println("frame\ta\tb\tb1000\tmatte\tglow\ttype\taRepeat\tbRepeat\trgbCRC32\tprior");
            int previous = -1;
            for (String line : Files.readAllLines(list)) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] row = line.split("\t", -1);
                if (row.length != 7 || row[1].equals("-")) {
                    throw new IOException("Expected seven columns including take A: " + line);
                }
                int frame = Integer.parseInt(row[0]);
                int weight = Integer.parseInt(row[3]);
                if (frame < 0 || (previous >= 0 && frame != previous + 1)
                        || weight < 0 || weight > 1000 || (weight != 0 && row[2].equals("-"))) {
                    throw new IOException("Bad sequence or exposure: " + line);
                }
                previous = frame;
                int[] a = read(row[1]);
                int[] b = read(row[2]);
                int[] matte = read(row[4]);
                int[] glow = read(row[5]);
                int[] type = read(row[6]);
                String repeatA = duplicate(row[1], a);
                String repeatB = duplicate(row[2], b);
                for (int i = 0; i < a.length; i++) {
                    a[i] = compose(a[i], pixel(b, i), weight, pixel(matte, i),
                            pixel(glow, i), pixel(type, i));
                }
                BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                image.setRGB(0, 0, width, height, a, 0, width);
                Path file = out.resolve(String.format(Locale.ROOT, "%05d.png", frame));
                ImageIO.write(image, "png", file.toFile());
                String crc = fingerprint(a);
                Integer prior = firstOutput.putIfAbsent(crc, frame);
                log.println(line + "\t" + repeatA + "\t" + repeatB + "\t" + crc + "\t"
                        + (prior == null ? "-" : prior));
                if (log.checkError()) {
                    throw new IOException("Could not write index");
                }
            }
            if (previous < 0) {
                throw new IOException("Empty edit");
            }
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("java Edit.java recipe.tsv new-directory");
        }
        Path list = Path.of(args[0]).toAbsolutePath();
        new Edit(list.getParent()).export(list, Path.of(args[1]));
    }
}
