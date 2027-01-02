package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.Stride;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Controlled server sweeps, without knockback between observations. Disposable film world only. */
final class ReachStudy implements Fighter, Course.Striker {
    private final ServerPlayer player;
    private final Plan plan;
    private final List<Entity> targets = new ArrayList<>();
    private final Set<String> hits = new LinkedHashSet<>();

    ReachStudy(ServerPlayer player) {
        this.player = player;
        plan =
                MoveData.plan(player.registryAccess(), ResourceLocation.parse("sketch:scythe"))
                        .orElseThrow();
    }

    public LivingEntity body() {
        return player;
    }

    public boolean able(Run run) {
        return true;
    }

    public boolean aims(Entity target) {
        return targets.contains(target);
    }

    public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity entity) {
        return false;
    }

    public void beat(Run run, Beat beat, String name) {}

    public boolean strike(Run run, Graph.Blow blow, Contact hit) {
        String key = blow.id() + ":" + (hit.victim() == targets.getFirst().getId() ? 0 : 1);
        if (!hits.add(key)) throw new AssertionError(key);
        System.out.println("TOUCH " + key + " " + hit.power());
        return true;
    }

    // Check both support states at every tick, including the return to carry.
    private void continuation() {
        Vec3 start = player.position();
        var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
        Run wheel = Run.opening(1, plan, ask, "wheel", 0, 0);
        for (int y : List.of(0, 1)) {
            player.setPos(start.add(0, y, 0));
            var movement = new Rules.Movement(player);
            if (movement.supported(player) != (y == 0)) throw new AssertionError("support");
            for (int tick = 0; tick < wheel.part().ticks(); tick++) {
                var tap =
                        Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, tick, tick)
                                .capture(player, movement, wheel);
                var next = Rules.choose(wheel, tap, tap.due(wheel), Set.of());
                if (next.isEmpty() || !next.get().node().equals("plant"))
                    throw new AssertionError("wheel continuation " + y + " " + tick + " " + next);
            }
        }
        player.setPos(start);
        System.out.println("Wheel continuation passed");
    }

    void measure() {
        continuation();
        Vec3 start = player.position();
        for (String mode : List.of("still", "walk", "pair", "wide", "wall")) {
            for (int k = 0; k < (mode.equals("pair") ? 2 : 1); k++) {
                Entity e =
                        (mode.equals("wide") ? EntityType.RAVAGER : EntityType.ZOMBIE)
                                .create(player.level());
                e.setPos(start.add(0, 0, 2));
                player.serverLevel().addFreshEntity(e);
                targets.add(e);
            }
            if (mode.equals("wall"))
                for (int x = -3; x <= 3; x++)
                    for (int y = 0; y < 5; y++)
                        player.level()
                                .setBlockAndUpdate(
                                        player.blockPosition().offset(x, y, 1),
                                        Blocks.STONE.defaultBlockState());
            for (String name :
                    List.of(
                            "main", "forward", "back", "left", "right", "crouch", "jump", "sprint",
                            "rising", "apex", "falling")) {
                for (double gap = 1.5; gap <= 4.5; gap += .25) {
                    if (!mode.equals("still") && !mode.equals("walk") && gap != 2.5) continue;
                    hits.clear();
                    System.out.println("PROBE " + mode + " " + name + " " + gap);
                    player.setPos(start);
                    player.setOnGround(true);
                    int k = 0;
                    for (Entity e : targets)
                        e.setPos(
                                start.add(
                                        mode.equals("pair") ? (k++ == 0 ? -.36 : .36) : 0, 0, gap));
                    Stand pose = new Stand(start, 0, 0);
                    for (String node :
                            name.equals("main")
                                    ? List.of("reap", "wheel", "plant")
                                    : List.of(name)) {
                        var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
                        Run run = Run.opening(1, plan, ask, node, 0, 0);
                        if (!name.equals("main") && run.lifts()) {
                            player.setPos(start.add(0, run.part().stride().height(0), 0));
                            pose = pose.at(player.position());
                        }
                        Course course = new Course(player.getId(), run);
                        var stride = new Stride(player, Crowd.of(player), 0);
                        int last =
                                node.equals("reap")
                                        ? 16
                                        : node.equals("wheel")
                                                ? 20
                                                : (int) Math.ceil(run.part().ticks());
                        for (int i = 1; i <= last && course.end() == null; i++) {
                            if (mode.equals("walk")) {
                                Entity e = targets.getFirst();
                                Vec3 to =
                                        player.position().subtract(e.position()).multiply(1, 0, 1);
                                e.move(
                                        MoverType.SELF,
                                        to.normalize()
                                                .scale(Math.clamp(to.length() - .7, 0, .114)));
                            }
                            stride.go(run, pose, i);
                            Stand after =
                                    Travel.turned(
                                            run,
                                            pose,
                                            new Stand(player.position(), 0, 0),
                                            i,
                                            Travel.faces(run, i)
                                                    ? Travel.mark(run, player, Crowd.of(player))
                                                    : null);
                            course.tick(
                                    new Footing(i, pose, after, player.onGround()),
                                    new WorldField(this),
                                    this);
                            pose = after;
                        }
                    }
                }
            }
            targets.forEach(Entity::discard);
            targets.clear();
        }
        player.setPos(start);
        System.out.println("PROBE done");
    }
}
