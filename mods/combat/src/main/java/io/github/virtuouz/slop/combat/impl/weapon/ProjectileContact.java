package io.github.virtuouz.slop.combat.impl.weapon;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Scope the actual ray contact to the synchronous damage call, including nested impacts. */
public record ProjectileContact(ServerPlayer player, Projectile shot, Vec3 point) {
    private static final ThreadLocal<ProjectileContact> CURRENT = new ThreadLocal<>();

    public static void around(ServerPlayer target, Projectile shot, Vec3 at, Runnable impact) {
        var before = CURRENT.get();
        CURRENT.set(new ProjectileContact(target, shot, at));
        try {
            impact.run();
        } finally {
            if (before == null) CURRENT.remove();
            else CURRENT.set(before);
        }
    }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((body, source, amount) -> {
            if (!(body instanceof ServerPlayer player)
                    || !(source.getDirectEntity() instanceof Projectile shot)) return true;
            var hit = CURRENT.get();
            var point =
                    hit != null && hit.player == player && hit.shot == shot
                            ? hit.point
                            : shot.position();
            int pierce = shot instanceof AbstractArrow arrow ? arrow.getPierceLevel() : 0;
            return !WeaponRule.held(player)
                    .intercept(player, new WeaponRule.Impact(source, shot, point, pierce, amount));
        });
    }
}
