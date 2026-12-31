package io.github.virtuouz.slop.testbed;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.Nullable;

/** Client meshes only. Sample the exposed paving anew, even when seeking backwards. */
record PavingStand(BlockPos origin, Paving patch, double offset, boolean dressed) {
    @Nullable private static PavingStand current;

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (current != null) current.draw(context, current.offset + Film.pavingTime());
        });
    }

    static boolean run(String line) {
        if (!line.startsWith("paving ")) return false;
        if (line.equals("paving off")) {
            current = null;
            return true;
        }
        String[] p = line.split(" +");
        if (p.length != 7 || !(p[6].equals("clean") || p[6].equals("dressed"))) {
            throw new IllegalArgumentException(line);
        }
        current =
                new PavingStand(
                        new BlockPos(
                                Integer.parseInt(p[1]),
                                Integer.parseInt(p[2]),
                                Integer.parseInt(p[3])),
                        new Paving(Long.parseLong(p[4])),
                        Double.parseDouble(p[5]),
                        p[6].equals("dressed"));
        return true;
    }

    void draw(WorldRenderContext context, double age) {
        var level = context.world();
        var stack = context.matrixStack();
        var eye = context.camera().getPosition();
        var renderer = Minecraft.getInstance().getBlockRenderer();
        for (var stone : patch.stones(age, dressed)) {
            var at = origin.offset(stone.column(), 0, stone.row());
            if (level.getBlockState(at).isAir()) at = at.below();
            var state = level.getBlockState(at);
            boolean half =
                    state.getBlock() instanceof SlabBlock
                            && state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
            if ((!half && !state.isSolidRender(level, at))
                    || state.hasBlockEntity()
                    || !state.getFluidState().isEmpty()
                    || !level.getBlockState(at.above()).isAir()) continue;
            double height = half && stone.size() == 1 ? (stone.y() + .5) * .5 : stone.y() + .5;
            stack.pushPose();
            stack.translate(
                    origin.getX() + .5 - eye.x + stone.x(),
                    at.getY() + (half ? 0 : .5) - eye.y + height,
                    origin.getZ() + .5 - eye.z + stone.z());
            stack.mulPose(Axis.YP.rotation((float) Math.atan2(stone.x(), stone.z())));
            stack.mulPose(Axis.XP.rotation((float) stone.tilt()));
            stack.mulPose(Axis.YP.rotation((float) -Math.atan2(stone.x(), stone.z())));
            stack.scale(stone.size(), stone.size(), stone.size());
            stack.translate(-.5, half ? 0 : -.5, -.5);
            renderer.renderSingleBlock(
                    state,
                    stack,
                    context.consumers(),
                    LevelRenderer.getLightColor(level, at.above()),
                    OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
        if (!dressed) return;
        for (var cloud : patch.dust(age)) {
            if (cloud.alpha() == 0) continue;
            stack.pushPose();
            stack.translate(
                    origin.getX() + .5 - eye.x + cloud.x(),
                    origin.getY() - eye.y + cloud.y(),
                    origin.getZ() + .5 - eye.z + cloud.z());
            stack.mulPose(context.camera().rotation());
            var matrix = stack.last().pose();
            var out = context.consumers().getBuffer(RenderType.debugQuads());
            float r = cloud.radius();
            int color = cloud.alpha() << 24 | 0x85598e;
            out.addVertex(matrix, -r, -r, 0).setColor(color);
            out.addVertex(matrix, r, -r, 0).setColor(color);
            out.addVertex(matrix, r, r, 0).setColor(color);
            out.addVertex(matrix, -r, r, 0).setColor(color);
            stack.popPose();
        }
    }
}
