package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** A depth-tested contact plane and detached debris, resampled even for a late start. */
final class ContactPaint {
    private final BufferBuilder mesh;
    private final Matrix4f world;
    private final Matrix4f plane = new Matrix4f();
    private final WorldRenderContext context;
    private final Random random;
    private final long chipSeed;

    private ContactPaint(WorldRenderContext context, ContactCues.Cue cue) {
        this.context = context;
        random = new Random(cue.seed());
        chipSeed = cue.seed() ^ 0x676f6c64L;
        var offset = cue.at().subtract(context.camera().getPosition());
        world =
                new Matrix4f()
                        .translation((float) offset.x, (float) offset.y, (float) offset.z)
                        .scale((float) cue.scale());
        face(0, 0, 0);
        mesh =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private void face(double x, double y, double z) {
        plane.set(world)
                .translate((float) x, (float) y, (float) z)
                .rotate(context.camera().rotation());
    }

    static void draw(WorldRenderContext context, ContactCues.Cue cue, double age) {
        ContactPaint paint = new ContactPaint(context, cue);
        double angle = Math.toRadians(-cue.degrees());
        switch (cue.kind()) {
            case CUT -> {
                paint.cut(age, angle, false);
                paint.chips(age);
            }
            case FLARE -> paint.cut(age, angle, true);
            case PIN -> paint.pins(age, angle);
            case CHIP -> paint.chips(age);
            case PUFF, WARM -> paint.puff(age, cue.kind() == ContactCues.Kind.WARM);
            case LOOT -> paint.loot(age, angle);
        }
        var data = paint.mesh.build();
        if (data == null) return;
        var matrices = RenderSystem.getModelViewStack();
        matrices.pushMatrix().set(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(data);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            matrices.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private void cut(double age, double angle, boolean small) {
        if (age >= 7) return;
        if (small) plane.scale(age < 1 ? .68f : .84f);
        if (!small) pins(age, angle);
        if (age < 3) {
            glow(Math.PI / 2, .34, .25, 0xc2ff2713);
            for (int i = 0; i < 12; i++) {
                double a = i * 2.4 + random.nextDouble() * .4;
                lance(a, .02, .11 + random.nextDouble() * .14, .04, 0xadff3120);
            }
            if (small) lance(Math.PI / 2, -.34, .28, .019, 0xffff4b31);
        }
        // A short glint holds until the two-frame peak, then tears into separate ends.
        double peak = Math.clamp(age - 2, 0, 1);
        double half = small ? .36 : .32 + .63 * peak;
        double gap = Math.max(0, age - 4) * .25;
        double width = .049 * Math.min(1, (7 - age) / 2.5);
        if (!small && age >= 1 && age < 3) width *= .64;
        if (gap == 0) {
            glow(angle, half * 1.35, width * 6, 0x99ff6217);
            glow(angle, half * 1.15, width * 3, 0x99ffbb49);
            lance(angle, -half, half, width, 0xffffab1a);
            lance(angle, -half * .81, half * .81, width * .84, 0xfffffff4);
            lance(angle, -.17, .17, width, 0xffffffff);
        } else {
            for (int sign : new int[] {-1, 1}) {
                double a = angle + (sign < 0 ? Math.PI : 0);
                lance(a, gap, half, width, 0xffffad21);
                lance(a, gap, half * .9, width * .75, 0xffffffe8);
            }
        }
        if (small || age < 3 || age >= 5) {
            lance(angle, -half - .24, -half - .08, width * .36, 0xffffdf80);
        }
        if (age >= 5) lance(angle, half + .04, half + .29, width * .28, 0xffffdf80);
    }

    /** Feather to transparent around the cut without brightening the rest of the frame. */
    private void glow(double angle, double length, double width, int color) {
        double x = Math.cos(angle), y = Math.sin(angle);
        double lastX = x * length, lastY = y * length;
        for (int i = 1; i <= 20; i++) {
            double a = i * Math.PI / 10;
            double u = length * Math.cos(a), v = width * Math.sin(a);
            double nextX = x * u - y * v, nextY = y * u + x * v;
            vertex(0, 0, color);
            vertex(lastX, lastY, color & 0xffffff);
            vertex(nextX, nextY, color & 0xffffff);
            vertex(0, 0, color);
            lastX = nextX;
            lastY = nextY;
        }
    }

    private void pins(double age, double angle) {
        if (age >= 6) return;
        for (int i = 0; i < 6; i++) {
            double a = angle + i * 1.047 + random.nextDouble() * .55;
            double start = .07 + age * (.07 + random.nextDouble() * .065);
            double end = start + .09 + random.nextDouble() * .24;
            double w = .014 * Math.min(1, (6 - age) / 2);
            lance(a, start, end, w * 2.4, 0x44ff3022);
            lance(a, start, end, w, 0xffff5753);
            lance(a, start, start + .08, w * .55, 0xffffd0b9);
        }
    }

    private void lance(double angle, double start, double end, double width, int color) {
        double x = Math.cos(angle), y = Math.sin(angle), mid = (start + end) * .5;
        vertex(x * start, y * start, color);
        vertex(x * mid - y * width, y * mid + x * width, color);
        vertex(x * end, y * end, color);
        vertex(x * mid + y * width, y * mid - x * width, color);
    }

    private void chips(double age) {
        // A separate stream keeps the paths stable as layers of the flash expire.
        random.setSeed(chipSeed);
        for (int i = 0; i < 6; i++) {
            double x = random.nextDouble(-.084, .084) * age;
            double y = random.nextDouble(.07, .25) * age - .014 * age * age;
            double z = random.nextDouble(-.06, .06) * age;
            double size = random.nextDouble(.04, .12);
            if (age >= random.nextInt(14, 25)) continue;
            face(x, y, z);
            box(0, 0, size, size, 0xda90121c);
            box(0, size * .3, size, size * .3, 0xbac22e2a);
        }
    }

    private void puff(double age, boolean warm) {
        for (int i = 0; i < 30; i++) {
            double spread = .52 + .018 * age;
            double x = random.nextDouble(-1, 1) * spread;
            double y = random.nextDouble(.08, 1.3) + age * random.nextDouble(.018, .043);
            double z = random.nextDouble(-1, 1) * spread;
            double cell = random.nextDouble(.035, .12);
            double life = (!warm && i == 0) ? 76 : random.nextInt(14, 37);
            if (age >= life) continue;
            face(x, y, z);
            int step = (int) (age / life * 4);
            int tint = warm ? 0xeaffc5b7 : 0xeadeefff;
            int light = warm ? 0xffffe2db : 0xffffffff;
            int span = step < 2 ? 5 : step == 2 ? 3 : 1;
            box(0, 0, span * cell, cell, tint);
            box(0, 0, cell, span * cell, light);
            if (step == 0) box(0, 0, 3 * cell, 3 * cell, light);
        }
    }

    private void loot(double age, double angle) {
        double phase = age * .12 + random.nextDouble() * Math.PI * 2;
        plane.set(world)
                .translate(0, (float) (.24 + .055 * Math.sin(phase)), 0)
                .rotateY((float) (phase + angle))
                .rotateZ(.52f);
        for (int side = 0; side < 2; side++) {
            plane.rotateY((float) Math.PI / 2);
            double width = side == 0 ? .18 : .05;
            box(0, 0, width, .26, 0xff522a18);
            box(0, .02, width * .82, .18, 0xffa75629);
            box(0, .075, width * .6, .05, 0xffd78a43);
        }
    }

    private void box(double x, double y, double w, double h, int color) {
        vertex(x - w / 2, y - h / 2, color);
        vertex(x + w / 2, y - h / 2, color);
        vertex(x + w / 2, y + h / 2, color);
        vertex(x - w / 2, y + h / 2, color);
    }

    private void vertex(double x, double y, int color) {
        mesh.addVertex(plane, (float) x, (float) y, 0).setColor(color);
    }
}
