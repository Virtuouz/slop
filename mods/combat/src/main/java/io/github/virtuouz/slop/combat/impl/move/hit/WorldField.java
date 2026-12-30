package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.travel.Past;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The world around a fighter in this tick. A creature doesn't find players in it: whether it hits
 * them is {@link Late}'s to say.
 */
public record WorldField(Fighter fighter) implements Sweep.Collision {
    @Override
    public List<Vec3> solid(Run run, Graph.Blow blow) {
        var rules = run.plan().profile().rules().orElseThrow();
        var stroke = rules.nodes().get(run.node()).blows().get(blow.id());
        var binding = rules.binding();
        var id = stroke.hand() == Graph.Side.MAIN ? binding.main() : binding.off().orElseThrow();
        var shape = Calibration.find(fighter.body().level().registryAccess(), id).orElseThrow();
        double scale = run.ask().length(stroke.hand());
        return shape.sections().get(stroke.solid()).stream().map(p -> p.scale(scale)).toList();
    }

    @Override
    public List<AABB> blocks(AABB bounds) {
        var body = fighter.body();
        List<AABB> boxes = new ArrayList<>();
        for (var shape : body.level().getBlockCollisions(body, bounds)) {
            boxes.addAll(shape.toAabbs());
        }
        return boxes;
    }

    @SuppressWarnings("deprecation")
    public boolean eligible(int id) {
        var entity = ((ServerLevel) fighter.body().level()).getEntityOrPart(id);
        return entity != null && entity.isAlive() && !entity.isRemoved() && fighter.aims(entity);
    }

    @SuppressWarnings("deprecation")
    public int owner(int id) {
        var entity = ((ServerLevel) fighter.body().level()).getEntityOrPart(id);
        return entity instanceof EnderDragonPart part ? part.parentMob.getId() : id;
    }

    @Override
    public List<Target> near(AABB box) {
        LivingEntity body = fighter.body();
        List<Target> found = new ArrayList<>();
        boolean creature = !(body instanceof Player);
        // Somebody fast may have been in the box and be out of it by now.
        body.level()
                .getEntities(
                        body,
                        box.inflate(4),
                        entity -> {
                            if (creature && entity instanceof ServerPlayer) {
                                return false;
                            }
                            Target target = Past.target(body, entity);
                            // Where somebody is costs less to ask than who.
                            if (target.from().minmax(target.to()).intersects(box)
                                    && fighter.aims(entity)) {
                                found.add(target);
                            }
                            return false;
                        });
        return found;
    }

    @Override
    public boolean clear(Vec3 from, Vec3 to) {
        LivingEntity body = fighter.body();
        return body.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        body))
                        .getType()
                == HitResult.Type.MISS;
    }

    @Override
    public double eyes() {
        return fighter.body().getEyeHeight();
    }
}
