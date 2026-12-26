package io.github.virtuouz.slop.bosses.client.shatter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Blocks that move together, drawn in one go: a piece of a tower or of the ground. They are drawn
 * as if there were nothing else in the world, so what was hidden inside shows where it broke.
 */
record BlockMesh(ClientLevel level, Map<BlockPos, BlockState> blocks)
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

    /** Whether any of its sides can be seen. Most blocks of a big piece can't. */
    private boolean shows(BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!getBlockState(beside).isSolidRender(this, beside)) {
                return true;
            }
        }
        return false;
    }

    /** Relative to a place. Null if there is nothing to draw. */
    @Nullable
    private MeshData build(ByteBufferBuilder memory, Vec3 origin) {
            BufferBuilder builder =
                    new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            PoseStack pose = new PoseStack();
            RandomSource random = RandomSource.create();
            var renderer = Minecraft.getInstance().getBlockRenderer();
            blocks.forEach((pos, state) -> {
                if (state.getRenderShape() == RenderShape.MODEL && shows(pos)) {
                    pose.pushPose();
                    pose.translate(
                            pos.getX() - origin.x, pos.getY() - origin.y, pos.getZ() - origin.z);
                    renderer.renderBatched(state, pos, this, pose, builder, true, random);
                    pose.popPose();
                }
            });
            return builder.build();
    }

    /** What the graphics card gets of it. All but the building belongs to the drawing thread. */
    static final class Model {
        private final ByteBufferBuilder memory = new ByteBufferBuilder(1 << 16);
        private final CompletableFuture<MeshData> building;
        @Nullable private VertexBuffer buffer;
        private boolean uploaded;

        /**
         * @param origin the place to which it is relative
         * @param now whether it is needed at once, instead of a little later without any wait
         */
        Model(BlockMesh blocks, Vec3 origin, boolean now) {
            building =
                    CompletableFuture.supplyAsync(
                            () -> blocks.build(memory, origin),
                            now ? Runnable::run : Util.backgroundExecutor());
        }

        /** Null if there is nothing to draw, or not yet. */
        @Nullable
        private VertexBuffer buffer() {
            if (!uploaded && building.isDone()) {
                uploaded = true;
                try (memory;
                        MeshData mesh = building.join()) {
                    if (mesh != null) {
                        buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                        buffer.bind();
                        buffer.upload(mesh);
                    }
                }
            }
            return buffer;
        }

        void close() {
            if (buffer != null) {
                buffer.close();
            } else if (!uploaded) {
                // It may still be in the making.
                building.whenComplete((mesh, e) -> {
                    if (mesh != null) {
                        mesh.close();
                    }
                    memory.close();
                });
            }
        }
    }

    /** Many of them, one after the other. */
    static final class Drawing {
        private final RenderType layer = RenderType.cutout();
        private final Matrix4f view;
        private final ShaderInstance shader;

        Drawing(WorldRenderContext context) {
            view = context.positionMatrix();
            layer.setupRenderState();
            shader = RenderSystem.getShader();
            shader.setDefaultUniforms(
                    VertexFormat.Mode.QUADS,
                    view,
                    context.projectionMatrix(),
                    Minecraft.getInstance().getWindow());
            shader.apply();
        }

        /**
         * @param at where its origin was, seen from the camera
         * @param place how it has moved and turned since
         */
        void draw(Model model, Vec3 at, Matrix4f place) {
            VertexBuffer buffer = model.buffer();
            if (buffer == null) {
                return;
            }
            // Only this changes from one to the next.
            shader.MODEL_VIEW_MATRIX.set(
                    new Matrix4f(view)
                            .translate((float) at.x, (float) at.y, (float) at.z)
                            .mul(place));
            shader.MODEL_VIEW_MATRIX.upload();
            buffer.bind();
            buffer.draw();
        }

        void end() {
            shader.clear();
            VertexBuffer.unbind();
            layer.clearRenderState();
        }
    }
}
