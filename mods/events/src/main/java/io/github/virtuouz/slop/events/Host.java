package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** A wandering larder. Weapons handles the infection and the drop from the figure tag. */
final class Host extends Encounter {
    private final int health;
    private final int damage;
    private Figure body;
    private ServerPlayer marked;
    private Vec3 wander = Vec3.ZERO;

    private Host(int health, int damage) {
        this.health = health;
        this.damage = damage;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var fields = new Fields(json, "health", "damage");
        int health = fields.number("health", 1, 1000, 44);
        int damage = fields.number("damage", 1, 20, 2);
        return () -> new Host(health, damage);
    }

    @Override
    void begin() {
        var player = nearest(context.origin().getCenter());
        if (player != null)
            for (int i = 0; i < 12; i++) {
                var at = player.position().add(way(player.getYRot() + i * 30).scale(12));
                double y = ground(at.x, at.z);
                if (!Double.isFinite(y) || Math.abs(y - player.getY()) > 5) continue;
                var candidate = new Figure(level, "host", Component.literal("the Host"), health);
                candidate.setPos(at.x, y, at.z);
                if (!level.noCollision(candidate)
                        || level.containsAnyLiquid(candidate.getBoundingBox())) continue;
                body = add(candidate, candidate.position(), yaw(player.position().subtract(at)));
                body.struck = (by, amount) -> true;
                body.hurtSound = SoundEvents.HUSK_HURT;
                body.state("walk");
                return;
            }
        finish(Set.of());
    }

    @Override
    void step() {
        if (body.isRemoved()) {
            finish(Set.of());
            return;
        }
        if (!body.isAlive()) return;
        if (marked != null) {
            body.walk(Vec3.ZERO);
            if (body.since() == 10
                    && near(marked)
                    && !marked.getAbilities().invulnerable
                    && body.distanceToSqr(marked) < 5
                    && body.hasLineOfSight(marked))
                marked.hurt(level.damageSources().mobAttack(body), damage);
            if (body.since() >= 24) {
                marked = null;
                body.state("walk");
            }
            return;
        }
        var target =
                players().stream()
                        .filter(p -> !p.getAbilities().invulnerable && body.hasLineOfSight(p))
                        .min(java.util.Comparator.comparingDouble(p -> body.distanceToSqr(p)))
                        .orElse(null);
        Vec3 dir;
        if (target != null && body.distanceToSqr(target) < 18 * 18) {
            dir = flat(target.position().subtract(body.position())).normalize();
            if (body.distanceToSqr(target) < 3.6) {
                marked = target;
                body.state("reach");
                sound(body.position(), SoundEvents.HUSK_AMBIENT, .7, .65);
            }
        } else {
            if (age % 60 == 1) wander = way(level.random.nextInt(360));
            dir =
                    body.position().distanceToSqr(context.origin().getCenter()) > 20 * 20
                            ? flat(context.origin().getCenter().subtract(body.position()))
                                    .normalize()
                            : wander;
        }
        body.turn(yaw(dir));
        body.walk(dir.scale(marked == null ? .105 : 0));
    }
}
