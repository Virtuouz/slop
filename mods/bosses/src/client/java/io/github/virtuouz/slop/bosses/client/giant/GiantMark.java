package io.github.virtuouz.slop.bosses.client.giant;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantReach;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Where her hand, or both, will come down, on the ground: her shadow with a golden border. It isn't
 * drawn by hand but asked of the same rule that hits, so that it never lies.
 */
final class GiantMark implements AutoCloseable {
    /** Ground farther above or below the island's middle than this isn't marked. */
    static final double DEEP = 16;

    /** Where the fist ends in the north. */
    static final float FIST_FROM = -84;

    private static final int WEST = -112;
    private static final int NORTH = -112;
    private static final int SIZE = 224;
    // The shock around the fist is only a warning, the shadow is death.
    private static final int SHOCK = 1;
    private static final int UNDER = 2;

    private final GiantMotion motion;
    @Nullable private VertexBuffer shadow;
    @Nullable private VertexBuffer light;

    private GiantMark(GiantMotion motion) {
        this.motion = motion;
    }

    static void render(WorldRenderContext context, Collection<ClientGiant> giants) {
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        for (ClientGiant giant : giants) {
            float age = giant.motion.age() + giant.ahead(partialTick);
            float until = giant.motion.warnsUntil();
            if (until <= 0 || age >= until) {
                if (giant.mark != null) {
                    giant.mark.close();
                    giant.mark = null;
                }
                continue;
            }
            if (giant.mark == null) {
                giant.mark = new GiantMark(giant.motion);
                giant.mark.build(giant);
            }
            giant.mark.draw(giant, context.camera().getPosition(), age, until);
        }
    }

    private void draw(ClientGiant giant, Vec3 camera, float age, float until) {
        if (shadow == null || light == null) {
            return;
        }
        float shown = Math.clamp(age / 5, 0, 1) * Math.clamp((until - age) / 4, 0, 1);
        float near = Math.clamp(age / until, 0, 1);
        // It beats faster in the held breath before the blow.
        float held = Math.clamp((age - motion.begins(1)) / 6, 0, 1);
        float beat = 0.5F + 0.5F * (float) Math.sin(age * (held > 0 ? 0.75F : 0.3F));
        Vec3 to = giant.middle.subtract(camera);
        Matrix4f view =
                new Matrix4f(RenderSystem.getModelViewMatrix())
                        .translate((float) to.x, (float) to.y, (float) to.z);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, shown * (0.8F + 0.2F * near));
            show(shadow, view);
            RenderSystem.blendFunc(770, 1);
            RenderSystem.setShaderColor(1, 1, 1, shown * (0.55F + 0.45F * beat * (0.4F + held)));
            show(light, view);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
    }

    private static void show(VertexBuffer buffer, Matrix4f view) {
        buffer.bind();
        buffer.drawWithShader(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
    }

    // What is marked

    private void build(ClientGiant giant) {
        byte[] kind = new byte[SIZE * SIZE];
        float[] height = new float[SIZE * SIZE];
        List<GiantBody> bodies = new ArrayList<>();
        boolean slam = motion.move().slams();
        if (slam) {
            bodies.add(at(motion.warnsUntil()));
        } else {
            for (float t = motion.begins(GiantMove.SWEEP.part("sweep"));
                    t < motion.warnsUntil();
                    t++) {
                bodies.add(at(t));
            }
        }
        List<List<GiantReach.Length>> arms =
                List.of(GiantReach.arm(bodies.getFirst(), 0), GiantReach.arm(bodies.getFirst(), 1));
        for (int i = 0; i < SIZE; i++) {
            int side = i >= SIZE / 2 ? 0 : 1;
            if (!motion.strikes(side)) {
                continue;
            }
            for (int k = 0; k < SIZE; k++) {
                double x = WEST + i + 0.5;
                double z = NORTH + k + 0.5;
                Vec3 ground = GiantVoice.ground(giant, x, z);
                if (ground == null) {
                    continue;
                }
                double y = ground.y - giant.middle.y;
                height[k * SIZE + i] = (float) y;
                AABB one = new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
                kind[k * SIZE + i] =
                        slam
                                ? slam(arms.get(side), one, giant.shock)
                                : rakes(bodies, one) ? (byte) UNDER : 0;
            }
        }
        shadow = mesh(kind, height, false);
        light = mesh(kind, height, true);
    }

    private GiantBody at(float age) {
        return new GiantBody(GiantMoves.at(motion.later(age - motion.age()), 0));
    }

    private boolean rakes(List<GiantBody> bodies, AABB one) {
        for (GiantBody body : bodies) {
            if (GiantReach.rakes(body, motion.side(), one)) {
                return true;
            }
        }
        return false;
    }

    private static byte slam(List<GiantReach.Length> arm, AABB one, double shock) {
        if (GiantReach.crushes(arm, one)) {
            return UNDER;
        }
        return GiantReach.shakes(arm, one, shock) ? (byte) SHOCK : 0;
    }

    // How it is drawn

    @Nullable
    private static VertexBuffer mesh(byte[] kind, float[] height, boolean light) {
        BufferBuilder to =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int k = 1; k < SIZE - 1; k++) {
            for (int i = 1; i < SIZE - 1; i++) {
                int here = kind[k * SIZE + i];
                if (here == 0) {
                    continue;
                }
                float x = WEST + i;
                float z = NORTH + k;
                float y = height[k * SIZE + i] + 0.03F;
                if (light) {
                    shine(to, here, i, k, x, y, z);
                    borders(to, kind, height, i, k, x, y, z);
                } else {
                    fill(to, kind, height, i, k, x, y, z);
                }
            }
        }
        MeshData data = to.build();
        return data == null ? null : GiantMesh.upload(data);
    }

    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    /** Her own night sky, in clouds of a few blocks: dark enough to be told by brightness alone. */
    private static int night(int i, int k) {
        double cloud =
                Math.sin(i * 0.31 + Math.sin(k * 0.17) * 1.9)
                        + Math.sin(k * 0.27 - i * 0.12 + Math.sin(i * 0.21) * 1.4);
        // In steps, as everything of her is painted.
        int step = Math.clamp((int) Math.floor((cloud + 2) * 1.5), 0, 5);
        return 0xEC000000 | (8 + step * 6) << 16 | (4 + step * 3) << 8 | 26 + step * 13;
    }

    /** A few stars in the night. */
    private static void shine(BufferBuilder to, int here, int i, int k, float x, float y, float z) {
        int chance = Math.floorMod((i * 73856093) ^ (k * 19349663), 997);
        if (here == UNDER && chance < 60) {
            float half = chance < 14 ? 0.2F : 0.11F;
            float at = 0.25F + chance % 7 / 14F;
            int color = chance % 3 == 0 ? 0xFFFFE29A : 0xFFE6EEFF;
            flat(to, x + at - half, z + at - half, x + at + half, z + at + half, y + 0.02F, color);
        }
    }

    private static void fill(
            BufferBuilder to,
            byte[] kind,
            float[] height,
            int i,
            int k,
            float x,
            float y,
            float z) {
        // The shock comes in slanting bands of a violet that covers, as one that only shines turns
        // the green ground gray.
        boolean under = kind[k * SIZE + i] == UNDER;
        int color = under ? night(i, k) : Math.floorMod(i + k, 6) < 2 ? 0x9A7A35FF : 0x40702CFF;
        flat(to, x, z, x + 1, z + 1, y, color);
        for (int[] side : SIDES) {
            // Down the steps of the ground, too.
            int beside = (k + side[1]) * SIZE + i + side[0];
            float drop = y - 0.03F - height[beside];
            if (kind[beside] != 0 && drop > 0 && drop < 5) {
                wall(to, x, z, side, 1.02F, y - drop, y, color, color);
            }
        }
    }

    private static void borders(
            BufferBuilder to,
            byte[] kind,
            float[] height,
            int i,
            int k,
            float x,
            float y,
            float z) {
        int here = kind[k * SIZE + i];
        for (int[] side : SIDES) {
            int beside = kind[(k + side[1]) * SIZE + i + side[0]];
            if (beside >= here) {
                continue;
            }
            float wide = here == UNDER ? 0.42F : 0.16F;
            int gold = here == UNDER ? 0xFFFFC85A : 0x90B48CFF;
            float x0 = side[0] > 0 ? x + 1 - wide : x;
            float x1 = side[0] < 0 ? x + wide : x + 1;
            float z0 = side[1] > 0 ? z + 1 - wide : z;
            float z1 = side[1] < 0 ? z + wide : z + 1;
            flat(to, x0, z0, x1, z1, y + 0.01F, gold);
            if (here == UNDER) {
                // A curtain, to be seen over the steps of the ground. It ends below a player's
                // eyes.
                wall(to, x, z, side, 1, y, y + 1.4F, 0x80FFC85A, 0x00FFC85A);
            }
        }
    }

    private static void flat(
            BufferBuilder to, float x0, float z0, float x1, float z1, float y, int color) {
        to.addVertex(x0, y, z0).setColor(color);
        to.addVertex(x0, y, z1).setColor(color);
        to.addVertex(x1, y, z1).setColor(color);
        to.addVertex(x1, y, z0).setColor(color);
    }

    private static void wall(
            BufferBuilder to,
            float x,
            float z,
            int[] side,
            float out,
            float low,
            float high,
            int below,
            int above) {
        float x0 = side[0] > 0 ? x + out : side[0] < 0 ? x + 1 - out : x;
        float z0 = side[1] > 0 ? z + out : side[1] < 0 ? z + 1 - out : z;
        float x1 = side[0] == 0 ? x0 + 1 : x0;
        float z1 = side[0] == 0 ? z0 : z0 + 1;
        to.addVertex(x0, low, z0).setColor(below);
        to.addVertex(x1, low, z1).setColor(below);
        to.addVertex(x1, high, z1).setColor(above);
        to.addVertex(x0, high, z0).setColor(above);
    }

    @Override
    public void close() {
        if (shadow != null) {
            shadow.close();
        }
        if (light != null) {
            light.close();
        }
        shadow = null;
        light = null;
    }
}
