package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class SetDetails {
    private SetDetails() {}

    static void draw(WorldRenderContext context) {
        FilmSet set = FilmSet.current();
        if ((set != FilmSet.ARENA && set != FilmSet.CAVE)
                || set.centre == null
                || context.matrixStack() == null
                || context.consumers() == null) {
            return;
        }
        Vec3 offset = Vec3.atBottomCenterOf(set.centre).subtract(context.camera().getPosition());
        Matrix4f view =
                new Matrix4f(context.matrixStack().last().pose())
                        .translate((float) offset.x, (float) offset.y, (float) offset.z);
        if (set == FilmSet.ARENA) {
            VertexConsumer out = context.consumers().getBuffer(RenderType.debugQuads());
            // The rim shines through the haze. The radial ribs still occlude it.
            for (int i = 0; i < 112; i++) {
                Matrix4f panel = new Matrix4f(view).rotateY((float) (i * Math.PI / 56));
                int tint = i % 4 == 0 ? 0xCF95DB : 0xEBCDF6;
                out.addVertex(panel, -.95F, .025F, 34).setColor(0xC0000000 | tint);
                out.addVertex(panel, -1.08F, .025F, 38).setColor(0xD0D56FDE);
                out.addVertex(panel, 1.08F, .025F, 38).setColor(0xD0D56FDE);
                out.addVertex(panel, .95F, .025F, 34).setColor(0xC0000000 | tint);
            }
            // A stepped seal, flush enough for an actor to cross without a jump.
            for (int i = 0; i < 8; i++) {
                float a = (float) (i * Math.PI / 4);
                Matrix4f face = new Matrix4f(view).rotateY(a);
                strip(out, face, 0, .98F, .012F, 0x100B24);
                strip(out, face, .91F, .95F, .015F, 0x483664);
                strip(out, face, .68F, .71F, .016F, 0x948AD4);
                strip(out, face, .25F, .29F, .017F, 0xAAA1F3);
                strip(out, face, 0, .19F, .018F, 0x7876BB);
                for (int side = -1; side <= 1; side += 2) {
                    Matrix4f arm = new Matrix4f(face).translate(0, .02F, .41F).rotateY(side * .58F);
                    strip(out, arm, 0, .33F, 0, 0x888BD1);
                }
            }
        } else {
            double ticks =
                    context.world().getGameTime()
                            - set.start
                            + context.tickCounter().getGameTimeDeltaPartialTick(false);
            VertexConsumer out = context.consumers().getBuffer(RenderType.lightning());
            for (int i = 0; i < 90; i++) {
                double phase = (ticks + i * 23) % 97 / 97;
                float x = (float) (Math.sin(i * 3.71) * (3 + i % 10) + phase * .5);
                float z = (float) (Math.cos(i * 3.71) * (3 + i % 10));
                float y = (float) (phase * 2 + Math.max(0, i % 10 - 2) * .25);
                Matrix4f spark =
                        new Matrix4f(view).translate(x, y, z).rotate(context.camera().rotation());
                int color = (int) (185 * Math.sin(phase * Math.PI)) << 24 | 0xFF5714;
                out.addVertex(spark, -.015F, 0, 0).setColor(color);
                out.addVertex(spark, 0, -.02F, 0).setColor(color);
                out.addVertex(spark, .015F, 0, 0).setColor(color);
                out.addVertex(spark, 0, .04F, 0).setColor(color);
            }
        }
    }

    private static void strip(
            VertexConsumer out, Matrix4f view, float from, float to, float y, int color) {
        float a = from * .415F;
        float b = to * .415F;
        out.addVertex(view, -a, y, from).setColor(color | 0xFF000000);
        out.addVertex(view, -b, y, to).setColor(color | 0xFF000000);
        out.addVertex(view, b, y, to).setColor(color | 0xFF000000);
        out.addVertex(view, a, y, from).setColor(color | 0xFF000000);
    }
}
