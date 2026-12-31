package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HurtGameTest implements FabricGameTest {
    private record Body(ServerPlayer body) implements Fighter {
        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean aims(Entity target) {
            return target != body;
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return false;
        }
    }

    private static Track prone(float end, float z) {
        return new Track(
                List.of(
                        new Track.Key(0, 0, .3f, z, 0, 0, 0, 1),
                        new Track.Key(end, 0, .3f, z, 0, 0, 0, 1)));
    }

    private static void drop(ServerPlayer player, float offset) {
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var base = MoveData.plan(player.level().registryAccess(), id).orElseThrow();
        var paths = new HashMap<>(base.paths());
        paths.replaceAll((node, path) -> {
            var tracks = new HashMap<>(path.tracks());
            tracks.put("hurt_pelvis", prone(path.ticks(), offset));
            tracks.put("hurt_chest", prone(path.ticks(), offset + .45f));
            tracks.put("hurt_head", prone(path.ticks(), offset + .9f));
            return new BladePath(tracks);
        });
        var plan = new Plan(id, base.graph(), paths, base.profile());
        var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
        var run = Run.begin(1, plan, ask, player.server.getTickCount(), leap -> true).orElseThrow();
        if (!Engine.start(new Body(player), run)) throw new AssertionError("trial refused");
    }

    private static boolean arrow(ServerPlayer player, double y, double z) {
        var level = player.level();
        var arrow = new Arrow(EntityType.ARROW, level);
        var from = player.position().add(-2, y, z);
        var to = from.add(4, 0, 0);
        arrow.setPos(from);
        return ProjectileUtil.getEntityHitResult(
                        level,
                        arrow,
                        from,
                        to,
                        arrow.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                        e -> e == player)
                != null;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drawnBodyCanReachBeyondTheUprightSearch(GameTestHelper test) {
        var line = new Line(test, new Vec3(3.5, 2, 1.5), 0, false, (wire, tick) -> {});
        var other = new Line(test, new Vec3(3.5, 2, 7.5), 0, false, (wire, tick) -> {});
        try {
            drop(line.player, 5);
            var head = line.player.position().add(0, .3, 5.9);
            var field = new WorldField(new Body(other.player));
            var found = field.near(new AABB(head, head).inflate(.1));
            test.assertTrue(
                    found.stream().anyMatch(target -> target.id() == line.player.getId()),
                    "missed distant head");
        } finally {
            line.close();
            other.close();
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arrowAndMobUseTheBodyWhileCollisionStaysUp(GameTestHelper test) {
        var line = new Line(test, new Vec3(3.5, 2, 3.5), 0, false, (wire, tick) -> {});
        var player = line.player;
        try {
            var box = player.getBoundingBox();
            var mob = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 3, 3.5));
            test.assertTrue(
                    arrow(player, 1.4, 0) && mob.isWithinMeleeAttackRange(player),
                    "standing control");
            drop(player, 0);
            test.assertTrue(!arrow(player, 1.4, 0), "arrow caught overhead");
            test.assertTrue(arrow(player, .3, .9), "arrow missed extended head");
            test.assertTrue(!mob.isWithinMeleeAttackRange(player), "high mob reached down");
            mob.setPos(player.position());
            test.assertTrue(mob.isWithinMeleeAttackRange(player), "level mob missed");
            test.assertTrue(box.equals(player.getBoundingBox()), "collision changed");
            long tick = player.server.getTickCount();
            Past.remember(player, tick);
            Engine.stop(player);
            test.assertTrue(arrow(player, 1.4, 0), "stale prone box");
            test.assertTrue(Past.parts(mob, player, tick).size() == 3, "lost delayed target");
        } finally {
            Engine.stop(player);
            line.close();
        }
        test.succeed();
    }
}
