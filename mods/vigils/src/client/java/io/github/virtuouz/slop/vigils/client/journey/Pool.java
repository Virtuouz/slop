package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.vigils.client.Drawing;
import io.github.virtuouz.slop.vigils.client.Noise;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Black water on the ground. It is one picture, painted anew while it is seen: rings that run
 * outward, and what the eye meets if its look is thrown back by the water. That is where the
 * ferryman stands, though nobody is there.
 */
final class Pool implements AutoCloseable {
    /** How far it reaches at its widest, in pixels of the game. */
    static final int REACH = 16;

    // Across the picture, in pixels of the game. Each is two by two, for the ferryman's sake.
    private static final int ACROSS = 40;
    private static final int FINE = 2;
    private static final int SIZE = ACROSS * FINE;
    // How far beyond the middle he stands, and how large he is.
    private static final float BEYOND = 15;
    private static final float TALL = 0.86F;
    // How high his hood is, in his own pixels.
    private static final float HEAD = 46;
    // From further away nobody can tell what is in the water.
    private static final double SEES = 24;
    private static final float ABOVE = 0.015F;

    private static final int DEEP = 0x07090F;
    private static final int DARK = 0x0E121C;
    private static final int RING = 0x3D4B66;
    private static final int RIM = 0x5C6A86;
    private static final int RIM_DARK = 0x262E3E;
    private static final int WARM = 0x3A1D12;

    private static final AtomicInteger COUNT = new AtomicInteger();

    /**
     * What it looks like now.
     *
     * @param open how much of it is there, from 0 to 1
     * @param near how close the ferryman has come, from 0 to 1
     * @param wild how much a blow stirs it, from 0 to 1
     * @param yaw where the ferryman stands, seen from the middle, in degrees
     * @param bright how light it is there, from 0 to 1
     */
    record Look(float open, float near, float wild, float yaw, float bright) {}

    private final DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
    private final ResourceLocation id =
            Minecraft.getInstance()
                    .getTextureManager()
                    .register("slop_vigils_pool_" + COUNT.incrementAndGet(), texture);
    private double painted = -1;

    /**
     * Draws it.
     *
     * @param at where the traveler stands
     * @param eye where it is seen from
     * @param stack where at is the middle
     */
    void draw(
            Level level, Vec3 at, Vec3 eye, Look look, PoseStack stack, MultiBufferSource buffers) {
        if (look.open <= 0) {
            return;
        }
        // Its pixels lie where those of the blocks do.
        double x = Math.floor(at.x * 16) / 16;
        double z = Math.floor(at.z * 16) / 16;
        double y = surface(level, at.x, at.y, at.z);
        if (Double.isNaN(y)) {
            return;
        }
        double now = Math.floor(ClientJourneys.now() * 2) / 2;
        if (now != painted) {
            painted = now;
            paint(level, new Vec3(x, y, z), at.y, eye, look, now / 20);
            texture.upload();
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCullZOffset(id));
        float half = ACROSS / 32F;
        float left = (float) (x - at.x) - half;
        float front = (float) (z - at.z) - half;
        float high = (float) (y - at.y) + ABOVE;
        for (int i = 0; i < 4; i++) {
            int u = i >> 1;
            int v = i == 1 || i == 2 ? 1 : 0;
            Drawing.corner(
                    out,
                    stack.last(),
                    left + u * half * 2,
                    high,
                    front + v * half * 2,
                    -1,
                    u,
                    v,
                    Drawing.BRIGHT);
        }
    }

    /** How high the ground is that is seen there, or NaN if it isn't where somebody stands. */
    private static double surface(Level level, double x, double feet, double z) {
        BlockPos pos = BlockPos.containing(x, feet + 0.01, z);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SnowLayerBlock)) {
            // Snow is higher than what one stands on in it.
            pos = BlockPos.containing(x, feet - 0.01, z);
            state = level.getBlockState(pos);
        }
        VoxelShape shape = state.getShape(level, pos);
        double top = shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y);
        return Math.abs(top - feet) < 0.51 ? top : Double.NaN;
    }

    private void paint(Level level, Vec3 middle, double feet, Vec3 eye, Look look, double time) {
        NativeImage image = texture.getPixels();
        boolean[] ground = ground(level, middle, feet);
        int left = (int) Math.floor(middle.x - ACROSS / 32.0);
        int front = (int) Math.floor(middle.z - ACROSS / 32.0);
        float ex = (float) (eye.x - middle.x) * 16;
        float ey = (float) (eye.y - middle.y) * 16;
        float ez = (float) (eye.z - middle.z) * 16;
        boolean mirrors = ey > 0.5F && eye.distanceToSqr(middle) < SEES * SEES;
        // His own directions: along is away from the traveler.
        float along = (float) Math.toRadians(look.yaw);
        float ax = (float) -Math.sin(along);
        float az = (float) Math.cos(along);
        float aside = (1 - look.near) * 3;
        float open = REACH * look.open;
        // Seen from low down his head would lie beyond the edge of the water, so he stoops.
        float standsX = ax * BEYOND + az * aside;
        float standsZ = az * BEYOND - ax * aside;
        float toX = ex - standsX;
        float toZ = ez - standsZ;
        float off = Math.max(0.01F, (float) Math.sqrt(toX * toX + toZ * toZ));
        float back = -(standsX * toX + standsZ * toZ) / off;
        float room =
                back
                        + (float)
                                Math.sqrt(
                                        Math.max(
                                                0,
                                                REACH * REACH
                                                        - standsX * standsX
                                                        - standsZ * standsZ
                                                        + back * back));
        float fits = Math.min(1, (room - 2) * ey / (off * HEAD * TALL));
        float wide = TALL * Math.max(0.6F, (float) Math.sqrt(Math.max(0, fits)));
        float tall = TALL * Math.max(0.3F, fits);
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                int px = column / FINE;
                int pz = row / FINE;
                float x = px - ACROSS / 2F + 0.5F;
                float z = pz - ACROSS / 2F + 0.5F;
                float far = (float) Math.sqrt(x * x + z * z);
                float edge = open + (Noise.smooth(x * 0.3 + 9, z * 0.3) - 0.5F) * 3.4F * look.open;
                int block =
                        ((int) Math.floor(middle.x + x / 16) - left) * 5
                                + (int) Math.floor(middle.z + z / 16)
                                - front;
                if (far > edge || !ground[block]) {
                    image.setPixelRGBA(column, row, 0);
                    continue;
                }
                int color = water(x, z, far, edge, look, time);
                if (mirrors && edge - far >= 1.1F) {
                    float fx = (column + 0.5F) / FINE - ACROSS / 2F;
                    float fz = (row + 0.5F) / FINE - ACROSS / 2F;
                    float swell =
                            (0.02F + look.wild * 0.12F) * (float) Math.sin(far * 1.05 - time * 6);
                    float dx = fx - ex + swell * ey;
                    float dz = fz - ez;
                    // Thrown back by the water, and turned to how he stands.
                    float wx = fx - ax * BEYOND - az * aside;
                    float wz = fz - az * BEYOND + ax * aside;
                    int seen =
                            Ferryman.get()
                                    .look(
                                            (wx * az - wz * ax) / wide,
                                            0,
                                            (wx * ax + wz * az) / wide,
                                            (dx * az - dz * ax) / wide,
                                            ey / tall,
                                            (dx * ax + dz * az) / wide);
                    if (seen >= 0) {
                        boolean shines = seen >> 24 != 0;
                        float strong = shines ? 0.8F + 0.5F * look.near : 1.1F + 1.5F * look.near;
                        color = brighter(seen, strong, shines ? 1 : 0.55F + 0.45F * look.bright);
                    }
                }
                image.setPixelRGBA(column, row, Noise.abgr(color, 255));
            }
        }
    }

    /** Which of the five by five blocks below it are as high as the one in the middle. */
    private static boolean[] ground(Level level, Vec3 middle, double feet) {
        boolean[] all = new boolean[25];
        int left = (int) Math.floor(middle.x - ACROSS / 32.0);
        int front = (int) Math.floor(middle.z - ACROSS / 32.0);
        for (int i = 0; i < 25; i++) {
            double top = surface(level, left + i / 5 + 0.5, feet, front + i % 5 + 0.5);
            all[i] = Math.abs(top - middle.y) < 0.02;
        }
        return all;
    }

    private static int water(float x, float z, float far, float edge, Look look, double time) {
        if (edge - far < 1.1F) {
            boolean light = Noise.smooth(x * 0.6 + time, z * 0.6) > 0.45F;
            return brighter(light ? RIM : RIM_DARK, 1, 0.45F + 0.55F * look.bright);
        }
        if (look.near > 0.1F
                && Noise.smooth(x * 0.55 + time * 1.7, z * 0.28 - time * 2.6)
                        > 0.86F - look.near * 0.08F) {
            return WARM;
        }
        double ring = Math.sin(far * 1.05 - time * 6);
        if (ring > 0.86 - look.wild * 0.4 && far > 4) {
            return brighter(RING, 1, 0.4F + 0.6F * look.bright);
        }
        return Noise.smooth(x * 0.3 - time * 0.6, z * 0.3 + time * 0.4) > 0.66F ? DARK : DEEP;
    }

    private static int brighter(int color, float by, float light) {
        int red = Math.min(255, Math.round((color >> 16 & 255) * by * light));
        int green = Math.min(255, Math.round((color >> 8 & 255) * by * light));
        int blue = Math.min(255, Math.round((color & 255) * by * light));
        return red << 16 | green << 8 | blue;
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
