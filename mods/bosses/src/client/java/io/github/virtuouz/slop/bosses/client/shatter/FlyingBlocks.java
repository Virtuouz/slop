package io.github.virtuouz.slop.bosses.client.shatter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Single blocks that come loose from what falls, and those that come back to the ground. They are
 * only drawn: no entities, so nothing of them can land, be saved or be left behind.
 */
final class FlyingBlocks {
    private static final int MOST = 600;
    private static final int RISE_TICKS = 24;
    private static final double GRAVITY = 0.032;

    private static final class Flying {
        final BlockState state;
        final Vec3 from;
        final Vec3 speed;
        final Axis axis;
        final float turn;
        final float size;
        final int life;
        final boolean rising;
        final int light;
        int age;

        /**
         * @param with the speed of what it comes loose from, or null if it comes back to its place
         */
        Flying(ClientLevel level, BlockPos pos, Vec3 at, BlockState state, @Nullable Vec3 with) {
            Random random = new Random(pos.asLong() * 31 + 7);
            this.state = state;
            rising = with == null;
            // Mostly single blocks, and here and there a boulder.
            size =
                    random.nextInt(5) == 0
                            ? 1.7F + random.nextFloat()
                            : 0.55F + 0.6F * random.nextFloat();
            axis = List.of(Axis.XP, Axis.YP, Axis.ZP, Axis.XN, Axis.ZN).get(random.nextInt(5));
            turn = 2 + 7 * random.nextFloat();
            light = LevelRenderer.getLightColor(level, pos.above());
            if (rising) {
                life = RISE_TICKS;
                from =
                        at.add(
                                (random.nextDouble() - 0.5) * 12,
                                -26 - 14 * random.nextDouble(),
                                (random.nextDouble() - 0.5) * 12);
                speed = at.subtract(from);
            } else {
                life = 60 + random.nextInt(30);
                from = at;
                // The heavy ones hardly leave the ground.
                double up = (0.1 + 0.3 * random.nextDouble()) / Math.max(1, size);
                speed =
                        with.add(
                                (random.nextDouble() - 0.5) * 0.3,
                                up,
                                (random.nextDouble() - 0.5) * 0.3);
            }
        }

        Vec3 at(double t) {
            if (rising) {
                double left = 1 - Math.min(1, t / life);
                return from.add(speed.scale(1 - left * left * left));
            }
            return from.add(speed.x * t, speed.y * t - GRAVITY / 2 * t * t, speed.z * t);
        }

        float size(double t) {
            // It gets smaller at the end of its way instead of vanishing.
            double left = rising ? Math.min(1, t / 6) : Math.min(1, (life - t) / 14);
            return (float) (size * Math.max(0, left));
        }
    }

    private static final List<Flying> BLOCKS = new ArrayList<>();
    private static ClientLevel in;

    private FlyingBlocks() {}

    static void clear() {
        BLOCKS.clear();
        in = null;
    }

    /** One of how many is there, by the player's particle setting. */
    static int each() {
        ParticleStatus wanted = Minecraft.getInstance().options.particles().get();
        return wanted == ParticleStatus.ALL ? 1 : wanted == ParticleStatus.DECREASED ? 2 : 4;
    }

    static void add(BreakMessages.Pieces message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        List<BreakMessages.Piece> pieces = message.pieces();
        for (int i = 0; i < pieces.size(); i += each()) {
            BreakMessages.Piece piece = pieces.get(i);
            Vec3 at = Vec3.atCenterOf(piece.pos());
            add(level, piece.pos(), at, piece.state(), null);
        }
    }

    /** One that breaks off from something that falls. */
    static void loose(ClientLevel level, Vec3 at, BlockState state, Vec3 with) {
        add(level, BlockPos.containing(at), at, state, with);
    }

    private static void add(
            ClientLevel level, BlockPos pos, Vec3 at, BlockState state, @Nullable Vec3 with) {
        if (in != level) {
            BLOCKS.clear();
            in = level;
        }
        if (BLOCKS.size() < MOST / each() && state.getRenderShape() == RenderShape.MODEL) {
            BLOCKS.add(new Flying(level, pos, at, state, with));
        }
    }

    static void tick(Minecraft game) {
        if (in != game.level) {
            clear();
            return;
        }
        BLOCKS.removeIf(block -> ++block.age >= block.life);
    }

    static void render(WorldRenderContext context) {
        if (BLOCKS.isEmpty() || in != context.world() || context.consumers() == null) {
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.camera().getPosition();
        PoseStack pose = context.matrixStack();
        var blocks = Minecraft.getInstance().getBlockRenderer();
        for (Flying block : BLOCKS) {
            double t = block.age + partial;
            Vec3 at = block.at(t).subtract(camera);
            float size = block.size(t);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            // Those that come back have stopped turning when they arrive.
            float turned =
                    block.rising ? (float) (block.life - t) * block.turn : (float) t * block.turn;
            pose.mulPose(block.axis.rotationDegrees(turned));
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(
                    block.state, pose, context.consumers(), block.light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
