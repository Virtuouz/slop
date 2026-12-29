package io.github.virtuouz.slop.graves.client.sorrow;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.client.SeenSorrows;
import io.github.virtuouz.slop.graves.client.SeenSorrows.Shown;
import io.github.virtuouz.slop.graves.impl.Clip;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;

@SuppressWarnings("deprecation") // the methods it wants instead only call these
final class SorrowModel extends GeoModel<SorrowAnimatable> {
    private static final ResourceLocation MODEL = SlopGraves.id("geo/entity/sorrow.geo.json");
    private static final ResourceLocation PICTURE = SlopGraves.id("textures/entity/sorrow.png");
    private static final ResourceLocation CLIPS =
            SlopGraves.id("animations/entity/sorrow.animation.json");
    // How far it looks for somebody, in blocks, and how far it turns its head, in degrees.
    private static final double FAR = 8;
    private static final float ASIDE = 32;
    private static final float DOWN = 14;
    // The part of the way it turns within a tick: slowly, it is never startled.
    private static final double SLOW = 0.07;

    @Override
    public ResourceLocation getModelResource(SorrowAnimatable sorrow) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(SorrowAnimatable sorrow) {
        return PICTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(SorrowAnimatable sorrow) {
        return CLIPS;
    }

    /** No clip touches the bone that turns its head to whoever is near. */
    @Override
    public void setCustomAnimations(
            SorrowAnimatable sorrow, long id, AnimationState<SorrowAnimatable> state) {
        GeoBone look = getAnimationProcessor().getBone("look");
        Entity entity = state.getData(DataTickets.ENTITY);
        Shown shown = entity == null ? null : SeenSorrows.get(entity);
        if (look == null || shown == null || !(entity instanceof LivingEntity body)) {
            return;
        }
        float yaw = 0;
        float pitch = 0;
        boolean rests = shown.clip() == Clip.IDLE || shown.clip() == Clip.KNEEL_IDLE;
        Player near = rests ? body.level().getNearestPlayer(body, FAR) : null;
        if (near != null) {
            Vec3 way = near.getEyePosition().subtract(body.getEyePosition());
            float turn =
                    Mth.wrapDegrees(
                            (float) Math.toDegrees(Mth.atan2(way.z, way.x)) - 90 - body.yBodyRot);
            // Nobody it could see: it doesn't look over its own back.
            if (Math.abs(turn) < 110) {
                yaw = Mth.clamp(turn, -ASIDE, ASIDE);
                double flat = Math.max(1, way.horizontalDistance());
                pitch = Mth.clamp((float) -Math.toDegrees(Mth.atan2(way.y, flat)), -DOWN, DOWN);
            }
        }
        double now = body.tickCount + (double) state.getPartialTick();
        double gone = Double.isNaN(shown.turned) ? 0 : Mth.clamp(now - shown.turned, 0, 20);
        shown.turned = now;
        float part = (float) (1 - Math.pow(1 - SLOW, gone));
        shown.yaw += (yaw - shown.yaw) * part;
        shown.pitch += (pitch - shown.pitch) * part;
        look.setRotY(-shown.yaw * Mth.DEG_TO_RAD);
        look.setRotX(-shown.pitch * Mth.DEG_TO_RAD);
    }
}
