package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.travel.Past;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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

    @Override
    public List<Sweep.Surface> surfaces(AABB bounds) {
        var body = fighter.body();
        List<Sweep.Surface> result = new ArrayList<>();
        // Keep the owner even for shapes extending into another block, such as fences.
        var collisions =
                new BlockCollisions<>(
                        body.level(),
                        body,
                        bounds,
                        false,
                        (pos, shape) -> {
                            var owner = pos.immutable();
                            for (AABB box : shape.toAabbs())
                                result.add(new Sweep.Surface(owner, box));
                            return shape;
                        });
        collisions.forEachRemaining(shape -> {});
        return result;
    }

    /** Only a top face under the actual footprint counts, including at a ledge. */
    public @Nullable Sweep.BlockTouch landing(Run run, Footing footing) {
        Vec3 feet = footing.to().feet();
        double half = fighter.body().getBbWidth() / 2;
        Sweep.BlockTouch best = null;
        var footprint = new AABB(feet, feet).inflate(half, 1e-5, half);
        double speed = landingSpeed(run, footing);
        for (var surface : surfaces(footprint)) {
            AABB box = surface.box();
            if (!box.intersects(footprint) || Math.abs(box.maxY - feet.y) > 1e-5) continue;
            Vec3 on =
                    new Vec3(
                            Math.clamp(feet.x, box.minX, box.maxX),
                            box.maxY,
                            Math.clamp(feet.z, box.minZ, box.maxZ));
            if (best == null || on.distanceToSqr(feet) < best.place().distanceToSqr(feet)) {
                best =
                        new Sweep.BlockTouch(
                                footing.end(), on, Direction.UP, surface.block(), speed);
            }
        }
        return best;
    }

    private static double landingSpeed(Run run, Footing footing) {
        double end = footing.end();
        double from = Math.max(footing.begin(), end - .001);
        var landing = run.landingNode();
        // Follow the arriving weapon on the flight clip, before the landing pose takes over.
        String track = "main";
        Vec3 point = Vec3.ZERO;
        if (!landing.blows().isEmpty()) {
            var blow = landing.blows().getFirst();
            track = blow.track();
            point = run.edge(blow).getLast();
        }
        if (run.track(track) == null)
            return footing.from().feet().distanceTo(footing.to().feet()) / (end - footing.begin());
        Vec3 a = run.world(track, point, footing.at(from), from);
        Vec3 b = run.world(track, point, footing.to(), end);
        return a.distanceTo(b) / (end - from);
    }

    @SuppressWarnings("deprecation")
    public boolean eligible(int id) {
        var entity = ((ServerLevel) fighter.body().level()).getEntityOrPart(id);
        return entity != null && entity.isAlive() && !entity.isRemoved() && fighter.aims(entity);
    }

    @SuppressWarnings("deprecation")
    public int owner(int id) {
        var entity = ((ServerLevel) fighter.body().level()).getEntityOrPart(id);
        return entity == null ? id : EnemyHitboxes.owner(entity).getId();
    }

    @Override
    public List<Target> near(AABB box) {
        LivingEntity body = fighter.body();
        List<Target> found = new ArrayList<>();
        boolean creature = !(body instanceof Player);
        AABB search = box.inflate(4);
        // Somebody fast may have been in the box and be out of it by now.
        body.level()
                .getEntities(
                        body,
                        search,
                        entity -> {
                            if (creature && entity instanceof ServerPlayer) {
                                return false;
                            }
                            add(found, entity, box, Past.parts(body, entity));
                            return false;
                        });
        // A turned head can reach into the sweep from outside the ordinary search.
        if (!creature) {
            for (Player player : body.level().players()) {
                if (player == body
                        || search.intersects(player.getBoundingBox())
                        || Engine.of(player).isEmpty()) continue;
                var parts = Past.parts(body, player);
                if (parts.size() > 1) add(found, player, box, parts);
            }
        }
        return found;
    }

    private void add(List<Target> found, Entity entity, AABB box, List<Target> parts) {
        for (Target target : parts) {
            if (target.from().minmax(target.to()).intersects(box) && fighter.aims(entity))
                found.add(target);
        }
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
