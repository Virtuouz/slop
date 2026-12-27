package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.DoubleFunction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A simple stand-in for the trails of moves, with the trail of today's swings. {@link
 * MovePoses#trail} alone calls it.
 */
final class MoveTrails {
    private static final Map<Player, MoveTrails> MAIN = new WeakHashMap<>();
    private static final Map<Player, MoveTrails> OTHER = new WeakHashMap<>();

    private final Trail trail = new Trail();
    @Nullable private Trail.Stroke last;

    private MoveTrails() {}

    /**
     * A weapon that is being drawn in a move.
     *
     * @param track what carries it: its hand's, or its own if it is thrown
     * @param family what its edge is made of
     * @param now the moment that is shown, on the clock of the run
     * @param own whether it is in the own view. Then places are seen from the eye, else they are in
     *     the world
     * @param edge where the edge is at a moment up to {@code now}
     */
    record Moving(
            Player player,
            ItemStack stack,
            boolean main,
            Run run,
            String track,
            String family,
            double now,
            boolean own,
            DoubleFunction<BossTrails.Edge> edge) {}

    static void draw(Moving weapon, MultiBufferSource buffers) {
        (weapon.main ? MAIN : OTHER)
                .computeIfAbsent(weapon.player, player -> new MoveTrails())
                .follow(weapon, buffers);
    }

    private void follow(Moving weapon, MultiBufferSource buffers) {
        double now = weapon.now;
        boolean own = weapon.own;
        boolean near = own || Trail.near(weapon.player);
        Run run = weapon.run;
        int number = 0;
        Trail.Stroke stroke = null;
        for (Graph.Blow blow : run.part().blows()) {
            number++;
            double hit = (run.time(blow.at().first()) + run.time(blow.at().end())) / 2;
            if (blow.track().equals(weapon.track) && now >= hit - Trail.BEFORE) {
                // One number for each blow of each node of each action.
                long swing = 31L * (31L * run.action() + run.node().hashCode()) + number;
                var identity = Gear.identity(weapon.stack);
                stroke =
                        new Trail.Stroke(
                                trail.style(swing, () -> TrailFiles.styles().player(identity)),
                                weapon.family,
                                swing,
                                now,
                                hit,
                                own,
                                near);
            }
        }
        if (stroke == null && last != null && last.own() == own && last.hit() <= now) {
            // The next blow only winds up. What the one before left still fades.
            stroke =
                    new Trail.Stroke(
                            last.style(), last.family(), last.swing(), now, last.hit(), own, near);
        }
        last = stroke;
        if (stroke != null) {
            trail.draw(stroke, weapon.edge, buffers);
        }
    }
}
