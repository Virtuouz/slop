package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;

/**
 * Players' games work out a mob's hitbox from its type and scale, so a hitbox of its own is unknown
 * to them. Vanilla interaction entities ride such a mob and fill its box, and hits and clicks on
 * them go to the mob. Nothing rides a mob whose box is no larger than its scale says.
 *
 * <p>An interaction entity sits at the top of the mob, so it needs a negative height to reach down.
 * A second one covers what is above the point they ride at.
 */
public final class HitProxy {
    private static final AttachmentType<Boolean> PROXY =
            AttachmentRegistry.create(SlopMobAffixes.id("hit_proxy"));

    private HitProxy() {}

    public static boolean is(Entity entity) {
        return entity instanceof Interaction && entity.hasAttached(PROXY);
    }

    /** Adds, resizes or removes them. Called every tick for mobs with a tier. */
    public static void sync(Mob mob) {
        float scale = mob.getScale();
        double width = mob.getBbWidth();
        // What players' games see is the vanilla box at its scale.
        boolean larger =
                width > mob.getType().getDimensions().width() * scale + 0.1
                        || mob.getBbHeight() > mob.getType().getDimensions().height() * scale + 0.1;
        List<Entity> proxies = mob.getPassengers().stream().filter(HitProxy::is).toList();
        if (!larger) {
            proxies.forEach(Entity::discard);
            return;
        }
        Interaction below = proxies.isEmpty() ? add(mob) : (Interaction) proxies.getFirst();
        double seat = mob.getPassengerRidingPosition(below).y - mob.getY();
        fit(below, width, -seat);
        double above = mob.getBbHeight() - seat;
        if (above > 0.05) {
            fit(proxies.size() < 2 ? add(mob) : (Interaction) proxies.get(1), width, above);
        } else if (proxies.size() > 1) {
            proxies.get(1).discard();
        }
    }

    private static Interaction add(Mob mob) {
        Interaction proxy = EntityType.INTERACTION.create(mob.level());
        proxy.setAttached(PROXY, true);
        proxy.moveTo(mob.getX(), mob.getY(), mob.getZ());
        mob.level().addFreshEntity(proxy);
        proxy.startRiding(mob, true);
        return proxy;
    }

    private static void fit(Interaction proxy, double width, double height) {
        if (proxy.getWidth() != (float) width || proxy.getHeight() != (float) height) {
            proxy.setWidth((float) width);
            proxy.setHeight((float) height);
        }
    }
}
