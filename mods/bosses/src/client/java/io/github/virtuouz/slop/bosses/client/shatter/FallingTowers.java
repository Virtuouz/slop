package io.github.virtuouz.slop.bosses.client.shatter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages;
import io.github.virtuouz.slop.bosses.shatter.Tower;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Towers that topple and sink into the void after the ground around them, and snap in two on their
 * way. Only drawn, each half in one go: their blocks are gone already.
 */
final class FallingTowers {
    private static final int LIFE = 170;
    // It stands for a moment, trembling.
    private static final double STANDS = 10;
    private static final double SNAPS = 42;
    // It turns about the height at which the ground was.
    private static final int FOOT = 56;

    /** The blocks of one half, as if there were nothing else in the world. */
    private record Half(ClientLevel level, Map<BlockPos, BlockState> blocks)
            implements BlockAndTintGetter {
        @Override
        public float getShade(Direction side, boolean shaded) {
            return level.getShade(side, shaded);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver color) {
            return level.getBlockTint(pos, color);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }

        /** Relative to the tower's foot. Null if there is nothing to draw. */
        VertexBuffer build(Vec3 foot) {
            try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 18)) {
                BufferBuilder builder =
                        new BufferBuilder(
                                memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                PoseStack pose = new PoseStack();
                RandomSource random = RandomSource.create();
                var renderer = Minecraft.getInstance().getBlockRenderer();
                blocks.forEach((pos, state) -> {
                    if (state.getRenderShape() == RenderShape.MODEL) {
                        pose.pushPose();
                        pose.translate(
                                pos.getX() - foot.x, pos.getY() - foot.y, pos.getZ() - foot.z);
                        renderer.renderBatched(state, pos, this, pose, builder, true, random);
                        pose.popPose();
                    }
                });
                MeshData mesh = builder.build();
                if (mesh == null) {
                    return null;
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(mesh);
                VertexBuffer.unbind();
                return buffer;
            }
        }
    }

    private static final class Falling {
        final ClientLevel level;
        final Vec3 foot;
        final int cut;
        final Vector3f axis;
        final Vec3 way;
        final VertexBuffer lower;
        final VertexBuffer upper;
        int age;

        Falling(ClientLevel level, Tower tower, Vec3 from) {
            this.level = level;
            foot = new Vec3(tower.x() + 0.5, FOOT, tower.z() + 0.5);
            Vec3 out = new Vec3(foot.x - from.x, 0, foot.z - from.z);
            way = out.lengthSqr() < 1 ? new Vec3(1, 0, 0) : out.normalize();
            axis = new Vector3f((float) way.z, 0, (float) -way.x);
            cut = FOOT + (tower.height() - FOOT) / 2;
            Map<BlockPos, BlockState> below = new HashMap<>();
            Map<BlockPos, BlockState> above = new HashMap<>();
            int reach = tower.reach();
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            tower.x() - reach,
                            level.getMinBuildHeight(),
                            tower.z() - reach,
                            tower.x() + reach,
                            tower.top(),
                            tower.z() + reach)) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && tower.has(pos.getX(), pos.getY(), pos.getZ())) {
                    // A jagged break.
                    int jag = Math.floorMod(pos.getX() * 7 + pos.getZ() * 13, 4);
                    (pos.getY() < cut + jag ? below : above).put(pos.immutable(), state);
                }
            }
            lower = new Half(level, below).build(foot);
            upper = new Half(level, above).build(foot);
        }

        boolean isEmpty() {
            return lower == null && upper == null;
        }

        private Matrix4f place(double t, boolean top) {
            double falling = Math.max(0, t - STANDS);
            double tremble = Math.max(0, 1 - Math.abs(t - STANDS) / STANDS) * 0.05;
            Matrix4f place = new Matrix4f();
            place.translate(
                    (float) (way.x * falling * 0.05 + Math.sin(t * 2.9) * tremble),
                    (float) (-0.0062 * falling * falling),
                    (float) (way.z * falling * 0.05 + Math.cos(t * 3.7) * tremble));
            place.rotate((float) Math.min(2.2, 0.00016 * falling * falling), axis);
            if (top && t > SNAPS) {
                double since = t - SNAPS;
                float at = cut - FOOT;
                place.translate(0, at + (float) (0.0012 * since * since), 0);
                place.rotate((float) (0.00022 * since * since), axis);
                place.translate(0, -at, 0);
            }
            return place;
        }

        void tick() {
            age++;
            if (age < 4 || age > 100 || age % 2 != 0) {
                return;
            }
            // Dust along it, and most of it where it breaks.
            boolean snaps = age >= SNAPS && age < SNAPS + 8;
            for (int i = 0; i < (snaps ? 24 : 4); i++) {
                double up = snaps ? cut - FOOT : level.random.nextDouble() * (cut - FOOT) * 2;
                Vector3f at =
                        place(age, false)
                                .transformPosition(
                                        new Vector3f(
                                                (float) (level.random.nextGaussian() * 2),
                                                (float) up,
                                                (float) (level.random.nextGaussian() * 2)));
                level.addParticle(
                        new BlockParticleOption(
                                ParticleTypes.BLOCK, Blocks.OBSIDIAN.defaultBlockState()),
                        true,
                        foot.x + at.x,
                        foot.y + at.y,
                        foot.z + at.z,
                        0,
                        0.1,
                        0);
            }
        }

        void close() {
            if (lower != null) {
                lower.close();
            }
            if (upper != null) {
                upper.close();
            }
        }
    }

    private static final List<Falling> TOWERS = new ArrayList<>();

    private FallingTowers() {}

    static void clear() {
        TOWERS.forEach(Falling::close);
        TOWERS.clear();
    }

    static void add(BreakMessages.Topple message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Falling falling = new Falling(level, message.tower(), message.from());
        // Too far away to be known here.
        if (!falling.isEmpty()) {
            TOWERS.add(falling);
        }
    }

    static void tick(Minecraft game) {
        TOWERS.removeIf(tower -> {
            tower.tick();
            boolean over = tower.age >= LIFE || tower.level != game.level;
            if (over) {
                tower.close();
            }
            return over;
        });
    }

    static void render(WorldRenderContext context) {
        if (TOWERS.isEmpty()) {
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.camera().getPosition();
        RenderType layer = RenderType.cutout();
        layer.setupRenderState();
        for (Falling tower : TOWERS) {
            if (tower.level != context.world()) {
                continue;
            }
            Vec3 at = tower.foot.subtract(camera);
            draw(context, tower.lower, at, tower.place(tower.age + partial, false));
            draw(context, tower.upper, at, tower.place(tower.age + partial, true));
        }
        VertexBuffer.unbind();
        layer.clearRenderState();
    }

    private static void draw(
            WorldRenderContext context, VertexBuffer buffer, Vec3 at, Matrix4f place) {
        if (buffer == null) {
            return;
        }
        Matrix4f view =
                new Matrix4f(context.positionMatrix())
                        .translate((float) at.x, (float) at.y, (float) at.z)
                        .mul(place);
        buffer.bind();
        buffer.drawWithShader(view, context.projectionMatrix(), RenderSystem.getShader());
    }
}
