package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.BurstPlan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Tumbling fragments or flat puffs. Nothing enters the game's particle queue. */
final class BurstLayer implements FxLayer {
    private final BurstPlan plan;
    private boolean launched;
    private Vec3 origin;
    private BurstPlan.Piece[] pieces;
    private ResourceLocation texture;
    private TextureAtlasSprite sprite;
    private int tint = 0xffffff;
    private int light;

    BurstLayer(BurstPlan plan) {
        this.plan = plan;
    }

    // A moving holder must not drag a throw along or hide it when crossing a gap.
    @Override
    public boolean projectsGround() {
        return true;
    }

    private void launch(FxDraw d) {
        Minecraft game = Minecraft.getInstance();
        Frame frame = d.ground ? Ground.drop(d.world, d.at) : d.at;
        launched = true;
        if (frame == null) return;
        origin = frame.at();
        // Translucent billboard depth can expose the bed through a second translucent surface.
        // Let the game's own water pass composite spray against the fluid instead.
        if (plan.texture().equals("splash")) {
            var drops =
                    plan.launch((long) d.number * 32 + d.layer, frame.turn(), d.in.get("strength"));
            for (int i = 0; i < plan.pieces(d.level); i++) {
                var v = drops[i].velocity();
                d.world.addParticle(
                        net.minecraft.core.particles.ParticleTypes.SPLASH,
                        origin.x,
                        origin.y + .04,
                        origin.z,
                        v.x,
                        v.y,
                        v.z);
            }
            return;
        }
        light = LevelRenderer.getLightColor(d.world, BlockPos.containing(origin));
        if (plan.texture().equals("surface")) {
            BlockPos floor = BlockPos.containing(origin.x, origin.y - .01, origin.z);
            BlockState state =
                    d.surface == null || d.surface.isAir()
                            ? d.world.getBlockState(floor)
                            : d.surface;
            if (state.isAir()) return;
            sprite = game.getBlockRenderer().getBlockModel(state).getParticleIcon();
            texture = sprite.atlasLocation();
            tint = game.getBlockColors().getColor(state, d.world, floor, 0);
        } else {
            texture =
                    ResourceLocation.parse(plan.texture())
                            .withPath(path -> "textures/" + path + ".png");
        }
        pieces = plan.launch((long) d.number * 32 + d.layer, frame.turn(), d.in.get("strength"));
    }

    @Override
    public void draw(FxDraw d) {
        float age = d.in.get("age");
        int count = Math.min(plan.pieces(d.level), (BurstPlan.LIMIT >> d.level) - d.burstPieces);
        if (count <= 0
                || age >= plan.lifetime()
                || (origin == null ? d.at.at() : origin).distanceToSqr(d.eye) > 32 * 32) return;
        if (!launched) launch(d);
        if (pieces == null) return;
        d.burstPieces += count;
        float alpha = plan.alpha().at(d.in) * d.alpha * Math.min(1, (plan.lifetime() - age) / 4);
        float size = Math.clamp(plan.size().at(d.in), 0, 4);
        if (!(alpha > 0 && size > 0)) return;
        int color = plan.color().colorAt(d.in);
        int red = channel(color, 16), green = channel(color, 8), blue = channel(color, 0);
        int opacity = Math.clamp((int) (255 * alpha), 0, 255);
        VertexConsumer out = d.buffers.getBuffer(RenderType.entityTranslucent(texture, false));
        Vector3f offset = origin.subtract(d.eye).toVector3f();
        Vector3f center = new Vector3f(),
                x = new Vector3f(),
                y = new Vector3f(),
                z = new Vector3f();
        Quaternionf turn = new Quaternionf();
        for (int i = 0; i < count; i++) {
            BurstPlan.Piece piece = pieces[i];
            piece.position(age, plan.gravity(), center).add(offset);
            float radius = .5F * size * piece.scale();
            float angle = (float) Math.toRadians(piece.angle() + age * piece.spin());
            if (plan.depth() == 0) {
                turn.set(Minecraft.getInstance().gameRenderer.getMainCamera().rotation())
                        .rotateZ(angle);
            } else {
                turn.rotationYXZ((float) Math.toRadians(piece.angle()), angle, angle * .7F);
            }
            turn.transform(x.set(radius, 0, 0));
            turn.transform(y.set(0, radius * plan.aspect(), 0));
            turn.transform(z.set(0, 0, radius * plan.depth()));
            face(out, center, x, y, z, piece, red, green, blue, opacity);
            if (plan.depth() > 0) {
                face(out, center, y, z, x, piece, red, green, blue, opacity);
                face(out, center, z, x, y, piece, red, green, blue, opacity);
            }
        }
        d.vertices += count * (plan.depth() == 0 ? 4 : 12);
    }

    private int channel(int color, int shift) {
        return (color >> shift & 255) * (tint >> shift & 255) / 255;
    }

    // Only the nearer face of each opposing pair can be seen.
    private void face(
            VertexConsumer out,
            Vector3f center,
            Vector3f x,
            Vector3f y,
            Vector3f normal,
            BurstPlan.Piece piece,
            int red,
            int green,
            int blue,
            int alpha) {
        float sign = normal.dot(center) > 0 ? -1 : 1;
        float cx = center.x + sign * normal.x,
                cy = center.y + sign * normal.y,
                cz = center.z + sign * normal.z;
        float scale = plan.depth() == 0 ? 0 : sign / normal.length();
        for (int corner = 0; corner < 4; corner++) {
            int a = corner == 1 || corner == 2 ? 1 : -1, b = corner >= 2 ? 1 : -1;
            float u = a > 0 ? 1 : 0, v = b > 0 ? 0 : 1;
            if (sprite != null) {
                u = sprite.getU(piece.u() + .25F * u);
                v = sprite.getV(piece.v() + .25F * v);
            }
            out.addVertex(cx + a * x.x + b * y.x, cy + a * x.y + b * y.y, cz + a * x.z + b * y.z)
                    .setColor(red, green, blue, alpha)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(
                            normal.x * scale,
                            plan.depth() == 0 ? 1 : normal.y * scale,
                            normal.z * scale);
        }
    }
}
