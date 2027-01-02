package io.github.virtuouz.slop.combat.client.glaive;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.impl.weapon.glaive.ShaftBend;
import io.github.virtuouz.slop.core.client.look.HeldCurve;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class GlaiveCurve implements HeldCurve {
    private static final double LENGTH = 49.89;
    private final Vec3[] points;
    private final double amount;

    private GlaiveCurve(double amount) {
        this.amount = amount;
        points =
                ShaftBend.stations(
                        new Vec3(0, -54, 0), new Vec3(0, 1, 0), new Vec3(1, 0, 0), LENGTH, amount);
    }

    static HeldCurve sample(LivingEntity wearer) {
        if (!(wearer instanceof Player player)) return null;
        // A release is predicted before its first visible sample. Use the
        // exact node and phase that placed the palms, including any hit stop.
        var picture = MovePoses.rendered(player);
        double bend;
        if (picture != null) {
            var run = picture.run();
            if (!run.plan().id().toString().equals("slop_combat:glaive/main")) return null;
            bend = ShaftBend.picture(run.node(), picture.tick() - run.part().from());
        } else {
            // First person can have no third-person pose this frame.
            var game = Minecraft.getInstance();
            var seen = ClientRuns.of(player.getId());
            var run =
                    player == game.player
                            ? OwnMove.predicted(player)
                            : seen == null ? null : seen.run();
            if (run == null || !run.plan().id().toString().equals("slop_combat:glaive/main"))
                return null;
            double t =
                    ClientRuns.now()
                            - 1
                            + game.getTimer().getGameTimeDeltaPartialTick(false)
                            - run.start();
            if (t > run.end() - run.start()) return null;
            bend = ShaftBend.picture(run.node(), t);
        }
        return bend > 0 ? new GlaiveCurve(bend) : null;
    }

    public float[] seams() {
        float[] cuts = new float[8];
        for (int i = 0; i < 8; i++) cuts[i] = (float) (-54 + LENGTH * (i + 1) / 8);
        return cuts;
    }

    public Vector3f map(Vector3f p) {
        double distance = p.y + 54;
        var at = ShaftBend.along(points, distance);
        double angle = Math.clamp(4 - 8 * distance / LENGTH, -3.5, 3.5) * .21 * amount;
        return p.set(
                (float) (at.x + p.x * Math.cos(angle)),
                (float) (at.y - p.x * Math.sin(angle)),
                p.z);
    }
}
