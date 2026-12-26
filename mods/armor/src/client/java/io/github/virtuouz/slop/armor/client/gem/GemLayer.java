package io.github.virtuouz.slop.armor.client.gem;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.client.mixin.BufferSourceAccessor;
import io.github.virtuouz.slop.armor.client.shell.Bends;
import io.github.virtuouz.slop.armor.impl.WornGems;
import io.github.virtuouz.slop.armor.impl.WornGems.Seen;
import io.github.virtuouz.slop.core.api.look.Breath;
import io.github.virtuouz.slop.core.client.look.LookClock;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;

/** Draws the gems on worn armor. */
public final class GemLayer {
    private static final ResourceLocation TEXTURE = SlopArmor.id("textures/entity/gem_setting.png");
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(TEXTURE);
    // It adds light and hides nothing, so it can come after everything solid.
    private static final RenderType SHINE_LIGHT = RenderType.eyes(TEXTURE);
    // Beyond this many blocks the claws are too small to miss.
    private static final double NEAR = 10;
    // A stone at work is about as bright as a torch's edge: it shows at night, but lights nothing.
    private static final int GLOW = 13;
    private static final float ASLEEP = 0.3F;
    private static final float SHINE = 0.45F;
    // An ember between two breaths and at its hottest, and how much of that is left asleep.
    private static final float COOL = 0.4F;
    private static final int HOT = 0xFF9632;
    private static final float SMOLDER = 0.35F;
    // The second gem of a piece breathes a little later.
    private static final double LATER = 0.13;
    // And two wearers don't breathe as one.
    private static final double APART = 977;

    // Worked out once a tick: what someone wears doesn't change within a frame.
    private static final Map<LivingEntity, Known> KNOWN = new WeakHashMap<>();

    // Whether the camera is at 0, 0, 0. In the inventory it is not.
    private static boolean inWorld;

    private GemLayer() {}

    /**
     * Collects the gems of all wearers in sight, so that a frame draws them in two goes, however
     * many there are.
     */
    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(game -> {
            var collected =
                    ((BufferSourceAccessor) game.renderBuffers().bufferSource())
                            .slopArmor$fixedBuffers();
            for (RenderType type : List.of(SOLID, SHINE_LIGHT)) {
                collected.put(type, new ByteBufferBuilder(type.bufferSize()));
            }
        });
        WorldRenderEvents.START.register(context -> inWorld = true);
        // Else the game would draw them after water and glass, and they would vanish behind both.
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            inWorld = false;
            if (context.consumers() instanceof MultiBufferSource.BufferSource buffers) {
                buffers.endBatch(SOLID);
                buffers.endBatch(SHINE_LIGHT);
            }
        });
    }

    private record Known(int tick, List<Seen> gems) {}

    public static void render(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            LivingEntity wearer,
            HumanoidModel<?> model) {
        Known known = KNOWN.get(wearer);
        if (known == null || known.tick != wearer.tickCount) {
            known = new Known(wearer.tickCount, WornGems.of(wearer));
            KNOWN.put(wearer, known);
        }
        List<Seen> gems = known.gems;
        if (gems.isEmpty()) {
            return;
        }
        VertexConsumer solid = buffers.getBuffer(SOLID);
        boolean near =
                wearer.distanceToSqr(
                                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())
                        < NEAR * NEAR;
        int glow =
                LightTexture.pack(
                        Math.max(LightTexture.block(light), GLOW), LightTexture.sky(light));
        double now = LookClock.millis() + wearer.getId() * APART;
        boolean shines = false;
        for (Seen gem : gems) {
            GemSetting setting = GemSetting.at(gem.slot(), gem.place());
            GemPlace place = place(wearer, gem, setting);
            enter(pose, place, model);
            if (place.band()) {
                setting.band.draw(pose.last(), solid, light, 0xFFFFFF, inWorld);
            }
            setting.holder(gem.look(), near).draw(pose.last(), solid, light, 0xFFFFFF, inWorld);
            int color = gem.awake() ? gem.color() : GemMesh.shade(gem.color(), ASLEEP);
            setting.stone(gem.look())
                    .draw(
                            pose.last(),
                            solid,
                            gem.awake() ? glow : light,
                            color,
                            GemCut.of(gem.look()).ember ? ember(gem, now) : color,
                            inWorld);
            pose.popPose();
            shines |= gem.awake();
        }
        if (!shines) {
            return;
        }
        VertexConsumer shine = buffers.getBuffer(SHINE_LIGHT);
        for (Seen gem : gems) {
            if (gem.awake()) {
                GemSetting setting = GemSetting.at(gem.slot(), gem.place());
                enter(pose, place(wearer, gem, setting), model);
                float bright =
                        GemCut.of(gem.look()).ember
                                ? SHINE * (COOL + heat(gem, now) * (1.2F - COOL))
                                : SHINE;
                setting.shine.draw(
                        pose.last(), shine, light, GemMesh.shade(gem.color(), bright), false);
                pose.popPose();
            }
        }
    }

    private static float heat(Seen gem, double now) {
        return Breath.at(now, (gem.slot().getIndex() + gem.place()) * LATER);
    }

    /** What glows inside. It never goes out, not even asleep. */
    private static int ember(Seen gem, double now) {
        float heat = heat(gem, now);
        int hot =
                FastColor.ARGB32.lerp(
                        heat * heat, GemMesh.shade(gem.color(), COOL + heat * (1 - COOL)), HOT);
        return gem.awake() ? hot : GemMesh.shade(hot, SMOLDER);
    }

    /** Moves to the middle of the gem, on the surface of the armor. */
    private static void enter(PoseStack pose, GemPlace place, HumanoidModel<?> model) {
        pose.pushPose();
        if (model.young) {
            // As the game shrinks a baby's armor: the head less than the rest.
            boolean head = place.part() == GemPlace.Part.HEAD;
            float size = head ? 0.75F : 0.5F;
            pose.scale(size, size, size);
            pose.translate(0, head ? 1 : 1.5F, 0);
        }
        ModelPart part = place.part().of(model);
        part.translateAndRotate(pose);
        if (place.part() != GemPlace.Part.HEAD) {
            Bends.follow(pose, part, place.part() != GemPlace.Part.BODY, place.y());
        }
        pose.translate(place.x() / 16, place.y() / 16, place.z() / 16);
        if (place.turn() != 0) {
            pose.mulPose(Axis.YP.rotationDegrees(-place.turn()));
        }
        if (place.tilt() != 0) {
            pose.mulPose(Axis.XP.rotationDegrees(-place.tilt()));
        }
        if (place.size() != 1) {
            pose.scale(place.size(), place.size(), place.size());
        }
    }

    private static GemPlace place(LivingEntity wearer, Seen gem, GemSetting setting) {
        return GemPlaces.of(
                wearer.getItemBySlot(gem.slot()), gem.slot(), gem.place(), setting.usual);
    }
}
