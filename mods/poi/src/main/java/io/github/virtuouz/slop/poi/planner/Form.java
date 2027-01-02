package io.github.virtuouz.slop.poi.planner;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;

/**
 * The form of a room that isn't a plain box: how high it is open over each block of its floor. What
 * is not open is of the same blocks as its walls. The ways in, the stairs and the floor before them
 * always stay open, and every open part of the floor hangs together.
 */
final class Form {
    static final String BOX = "box";
    static final String ROUND = "round";
    static final String EIGHT_SIDED = "eight_sided";
    static final String CROSS = "cross";
    static final String NAVE = "nave";

    /** What stays free over the floor wherever one can walk. */
    private static final int HEADROOM = 3;

    /** Smaller rooms stay boxes: nothing would fit in them any more. */
    private static final int LEAST = 7;

    private final RoomSpace space;
    private final int width;
    private final int length;
    private final int height;
    private final int[][] open;

    private Form(RoomSpace space) {
        this.space = space;
        width = space.width;
        length = space.length;
        height = space.height;
        open = new int[width][length];
    }

    /**
     * Cuts the form into the space, so that no furniture goes where it is shut.
     *
     * @return how high it is open at each x and z, or null for a box
     */
    static int[][] cut(String name, RoomSpace space, Random random) {
        if (name.equals(BOX) || Math.min(space.width, space.length) < LEAST) {
            return null;
        }
        Form form = new Form(space);
        form.draw(name, random);
        form.keepWays();
        form.join();
        for (int x = 0; x < form.width; x++) {
            for (int z = 0; z < form.length; z++) {
                if (form.open[x][z] < form.height) {
                    space.shut(x, z, form.open[x][z]);
                }
            }
        }
        return form.open;
    }

    private void draw(String name, Random random) {
        double[][] rough = name.equals("cave") ? rough(random) : null;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < length; z++) {
                open[x][z] =
                        switch (name) {
                            case ROUND -> dome(away(x, z));
                            case EIGHT_SIDED -> eightSided(x, z);
                            case CROSS -> cross(x, z);
                            case NAVE -> nave(x, z);
                            default -> cave(away(x, z), rough[x][z]);
                        };
            }
        }
    }

    /** The square of how far it is from the middle, 1 at the middle of each wall. */
    private double away(int x, int z) {
        double i = (x + 0.5 - width / 2.0) / (width / 2.0);
        double j = (z + 0.5 - length / 2.0) / (length / 2.0);
        return i * i + j * j;
    }

    /** At least what one needs to walk, at most the height of the room. */
    private int high(double blocks) {
        return Math.max(Math.min(HEADROOM, height), Math.min(height, (int) Math.round(blocks)));
    }

    private int dome(double away) {
        if (away > 1.04) {
            return 0;
        }
        return height < 6 ? height : high(height * (0.45 + 0.55 * Math.sqrt(1.04 - away)));
    }

    private int eightSided(int x, int z) {
        int side = Math.min(x, width - 1 - x);
        int end = Math.min(z, length - 1 - z);
        int corner = Math.max(2, (int) Math.round(Math.min(width, length) * 0.29));
        int in = Math.min(Math.min(side, end), side + end - corner);
        if (in < 0) {
            return 0;
        }
        // The ceiling steps up from the walls.
        return height < 6 ? height : high(height - Math.max(0, 2 - in));
    }

    private int cross(int x, int z) {
        boolean side = Math.min(x, width - 1 - x) < width / 4;
        boolean end = Math.min(z, length - 1 - z) < length / 4;
        if (side && end) {
            return 0;
        }
        return side || end ? high(height < 6 ? height : height * 0.65) : height;
    }

    /** A high middle between two rows of pillars, with a low aisle on either side. */
    private int nave(int x, int z) {
        boolean along = length >= width;
        int across = along ? x : z;
        int wide = along ? width : length;
        int at = along ? z : x;
        int ends = along ? length : width;
        int aisle = Math.max(2, wide / 5);
        int in = Math.min(across, wide - 1 - across);
        if (in < aisle) {
            return high(height < 6 ? height - 1 : height * 0.5);
        }
        if (in > aisle) {
            return height;
        }
        int step = Math.min(at, ends - 1 - at);
        return step % 4 == 2 ? 0 : high(height < 6 ? height : height * 0.5 + 1);
    }

    private int cave(double away, double rough) {
        double in = 1.1 - away + 0.9 * (rough - 0.5);
        if (in <= 0.12) {
            return 0;
        }
        return high(height * Math.min(1, 0.4 + 0.75 * in));
    }

    /** Numbers from 0 to 1 that change slowly from block to block. */
    private double[][] rough(Random random) {
        int step = 3;
        double[][] corners = new double[width / step + 2][length / step + 2];
        for (double[] row : corners) {
            Arrays.setAll(row, i -> random.nextDouble());
        }
        double[][] rough = new double[width][length];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < length; z++) {
                double i = x % step / (double) step;
                double j = z % step / (double) step;
                double[] near = corners[x / step];
                double[] far = corners[x / step + 1];
                rough[x][z] =
                        (1 - i) * ((1 - j) * near[z / step] + j * near[z / step + 1])
                                + i * ((1 - j) * far[z / step] + j * far[z / step + 1]);
            }
        }
        return rough;
    }

    private void keepWays() {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < length; z++) {
                if (space.stairs(x, z)) {
                    open[x][z] = height;
                } else if (space.kept(x, z)) {
                    open[x][z] = Math.max(open[x][z], Math.min(height, HEADROOM + 1));
                }
            }
        }
    }

    /** Cuts a way to the middle from every way in that the form shut off, and fills lost nooks. */
    private void join() {
        int middleX = width / 2;
        int middleZ = length / 2;
        for (int[] way : space.ways) {
            int x = way[0];
            int z = way[1];
            boolean[][] reached = from(middleX, middleZ);
            while (!reached[x][z] && (x != middleX || z != middleZ)) {
                if (Math.abs(x - middleX) >= Math.abs(z - middleZ)) {
                    x += Integer.signum(middleX - x);
                } else {
                    z += Integer.signum(middleZ - z);
                }
                open[x][z] = Math.max(open[x][z], Math.min(height, HEADROOM));
            }
            open[x][z] = Math.max(open[x][z], Math.min(height, HEADROOM));
        }
        boolean[][] reached = from(middleX, middleZ);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < length; z++) {
                if (!reached[x][z] && !space.stairs(x, z) && !space.kept(x, z)) {
                    open[x][z] = 0;
                }
            }
        }
    }

    private boolean[][] from(int startX, int startZ) {
        boolean[][] reached = new boolean[width][length];
        open[startX][startZ] = Math.max(open[startX][startZ], Math.min(height, HEADROOM));
        Deque<int[]> next = new ArrayDeque<>();
        reached[startX][startZ] = true;
        next.add(new int[] {startX, startZ});
        while (!next.isEmpty()) {
            int[] at = next.remove();
            for (int side = 0; side < 4; side++) {
                int x = at[0] + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int z = at[1] + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (space.inside(x, z) && !reached[x][z] && open[x][z] > 0) {
                    reached[x][z] = true;
                    next.add(new int[] {x, z});
                }
            }
        }
        return reached;
    }
}
