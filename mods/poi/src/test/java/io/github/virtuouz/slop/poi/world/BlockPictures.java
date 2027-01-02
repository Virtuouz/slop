package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.world.outside.Surveyor;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Draws what the builder makes of a plan, from outside and cut open at each floor, in the colors of
 * the game's maps. Not what a player sees: there is no texture and no light.
 */
public final class BlockPictures {
    private static final int SCALE = 12;
    private static final int HEAD = 24;
    private static final Color SKY = new Color(0xC9D3DA);

    private BlockPictures() {}

    /** The blocks of a place on flat ground. */
    static final class Drawn implements Canvas {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();

        @Override
        public int minX() {
            return -64;
        }

        @Override
        public int maxX() {
            return 255;
        }

        @Override
        public int minZ() {
            return -64;
        }

        @Override
        public int maxZ() {
            return 255;
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            blocks.put(new BlockPos(x, y, z), state);
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            set(x, y, z, Blocks.CHEST.defaultBlockState());
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {
            set(x, y, z, Blocks.EMERALD_BLOCK.defaultBlockState());
        }
    }

    /**
     * @param site whose entrance looks at the viewer, to the lower left
     */
    public static void write(Path file, String title, Recipe recipe, Plan plan, Site site)
            throws IOException {
        Drawn drawn = draw(place(recipe, plan, site));
        Facing front = site.entrance();
        if (drawn.blocks.values().stream().allMatch(BlockState::isAir)) {
            throw new IllegalStateException(title + " has no blocks");
        }
        List<BufferedImage> views = new ArrayList<>();
        views.add(view(drawn, front, 0, Integer.MAX_VALUE, title + ", map colors without light"));
        TreeSet<Integer> floors = new TreeSet<>(Comparator.reverseOrder());
        for (Room room : plan.rooms()) {
            floors.add(room.box().from().y());
        }
        for (int floor : floors) {
            views.add(view(drawn, front, floor - 1, floor + 2, "cut open, feet at y " + floor));
        }
        int wide = views.stream().mapToInt(BufferedImage::getWidth).max().orElseThrow();
        int high = views.stream().mapToInt(BufferedImage::getHeight).sum();
        BufferedImage all = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = all.createGraphics();
        graphics.setColor(SKY);
        graphics.fillRect(0, 0, wide, high);
        int y = 0;
        for (BufferedImage view : views) {
            graphics.drawImage(view, 0, y, null);
            y += view.getHeight();
        }
        graphics.dispose();
        Files.createDirectories(file.toAbsolutePath().getParent());
        ImageIO.write(all, "png", file.toFile());
    }

    /** As {@code /slop_poi place} would have it on a meadow. */
    static SavedPlace place(Recipe recipe, Plan plan, Site site) {
        return new SavedPlace(
                BlockPos.ZERO,
                plan,
                recipe.styles().get(plan.theme().style()),
                recipe.histories().get(plan.theme().history()),
                Optional.of(Surveyor.survey(MEADOW, recipe, site, plan, (x, z) -> true)));
    }

    static Drawn draw(SavedPlace place) {
        Drawn drawn = new Drawn();
        PoiWorld.BUILDER.build(Prepared.of(place), drawn);
        return drawn;
    }

    private static final Surveyor.Land MEADOW =
            new Surveyor.Land() {
                @Override
                public BlockState at(int x, int y, int z) {
                    return (y > 0 ? Blocks.AIR : Blocks.GRASS_BLOCK).defaultBlockState();
                }

                @Override
                public int bottom() {
                    return -64;
                }

                @Override
                public int top() {
                    return 256;
                }

                @Override
                public int sea() {
                    return -32;
                }
            };

    private record Cube(int x, int y, int z, BlockState state) {
        int nearness() {
            return x + z;
        }
    }

    private static BufferedImage view(Drawn drawn, Facing front, int from, int to, String title) {
        List<Cube> cubes = new ArrayList<>();
        int left = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        int top = Integer.MAX_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (Map.Entry<BlockPos, BlockState> entry : drawn.blocks.entrySet()) {
            BlockPos at = entry.getKey();
            if (entry.getValue().isAir() || at.getY() < from || at.getY() > to) {
                continue;
            }
            // The front becomes south, which looks to the lower left.
            int x = at.getX();
            int z = at.getZ();
            Cube cube =
                    switch (front) {
                        case SOUTH -> new Cube(x, at.getY(), z, entry.getValue());
                        case NORTH -> new Cube(-x, at.getY(), -z, entry.getValue());
                        case EAST -> new Cube(-z, at.getY(), x, entry.getValue());
                        case WEST -> new Cube(z, at.getY(), -x, entry.getValue());
                    };
            cubes.add(cube);
            left = Math.min(left, u(cube.x, cube.z));
            right = Math.max(right, u(cube.x, cube.z));
            top = Math.min(top, v(cube.x, cube.y, cube.z));
            bottom = Math.max(bottom, v(cube.x, cube.y, cube.z));
        }
        cubes.sort(Comparator.comparingInt(Cube::nearness).thenComparingInt(Cube::y));
        BufferedImage image =
                new BufferedImage(
                        Math.max(420, right - left + 4 * SCALE),
                        bottom - top + 5 * SCALE + HEAD,
                        BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(SKY);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.setColor(Color.DARK_GRAY);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        graphics.drawString(title, 6, 16);
        for (Cube cube : cubes) {
            draw(
                    graphics,
                    cube,
                    u(cube.x, cube.z) - left + 2 * SCALE,
                    v(cube.x, cube.y, cube.z) - top + 2 * SCALE + HEAD);
        }
        graphics.dispose();
        return image;
    }

    private static int u(int x, int z) {
        return (x - z) * SCALE;
    }

    private static int v(int x, int y, int z) {
        return (x + z) * SCALE / 2 - y * SCALE;
    }

    /** A box as high and wide as the block's shape, so that slabs, fences and candles show. */
    private static void draw(Graphics2D graphics, Cube cube, int u, int v) {
        VoxelShape shape = cube.state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) {
            return;
        }
        AABB box = shape.bounds();
        double wide = Math.max(box.getXsize(), box.getZsize());
        int w = Math.max(2, (int) Math.round(SCALE * wide));
        int base = v + SCALE - (int) Math.round(box.minY * SCALE);
        int roof = v + SCALE - (int) Math.round(box.maxY * SCALE);
        int in = (SCALE - w) / 2;
        int color = cube.state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
        Color lit = new Color(color == 0 ? 0xE8E2D0 : color);
        int[] across = {u, u + w, u, u - w};
        graphics.setColor(lit);
        graphics.fillPolygon(
                across,
                new int[] {roof + in, roof + in + w / 2, roof + in + w, roof + in + w / 2},
                4);
        graphics.setColor(shade(lit, 0.82));
        graphics.fillPolygon(
                new int[] {u - w, u, u, u - w},
                new int[] {roof + in + w / 2, roof + in + w, base + in + w, base + in + w / 2},
                4);
        graphics.setColor(shade(lit, 0.62));
        graphics.fillPolygon(
                new int[] {u + w, u, u, u + w},
                new int[] {roof + in + w / 2, roof + in + w, base + in + w, base + in + w / 2},
                4);
    }

    private static Color shade(Color color, double by) {
        return new Color(
                (int) (color.getRed() * by),
                (int) (color.getGreen() * by),
                (int) (color.getBlue() * by));
    }
}
