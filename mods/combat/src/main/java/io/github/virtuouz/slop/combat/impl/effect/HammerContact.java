package io.github.virtuouz.slop.combat.impl.effect;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class HammerContact {
    private HammerContact() {}

    public record Surface(Vec3 point, BlockState state, boolean water) {}

    @Nullable
    public static Graph.Blow swing(Run run, double tick) {
        for (var blow : run.part().blows()) {
            if (blow.edge().equals("head")
                    && tick >= blow.at().first()
                    && tick <= blow.at().end() + .5) return blow;
        }
        return null;
    }

    /** Weight follows the active head blow, with less behind recovery and more behind a descent. */
    public static double weight(Run run, double tick) {
        var blow = swing(run, tick);
        double weight = run.part().impact().orElse(2) * .5;
        // The observed run can have a corrected step list after landing. Keep its authored descent.
        var arc = run.part().stride().ballistic().orElse(null);
        if (arc != null && tick >= arc.fall()) weight *= 3.25;
        return weight * (blow == null ? .8 : Math.sqrt(blow.damage()));
    }

    // The wheel's lowest rim clears a flat floor by just under a tenth of a block.
    public static double clearance(Set<String> cues) {
        return cues.contains("heave") ? .10 : .055;
    }

    public static int impact(Run run, double tick, Vec3 velocity, double weight, Set<String> cues) {
        int force = grade(velocity, weight);
        if (velocity.y >= 0 || run.part().blows().isEmpty()) return force;
        var window = run.part().blows().getFirst().at();
        boolean strike = tick >= window.first() && tick <= window.end() + 2;
        if (strike && (cues.contains("quake") || cues.contains("heave"))) return 3;
        // The rim can settle twice during a stake. Only the descending drive breaks ground.
        if (strike && cues.contains("stake") && velocity.y < -.2) return 3;
        return force;
    }

    /** A shallow pass can score the floor however fast it travels. */
    public static int grade(Vec3 velocity, double weight) {
        double speed = velocity.length();
        if (speed < .14) return 0;
        double down = Math.max(0, -velocity.y);
        double force = down * (.65 + .35 * down / speed) * weight;
        return force >= .74 ? 3 : force >= .24 ? 2 : 1;
    }

    /** Lowest point on the cylindrical drum. Edge ends are inset a quarter of a cap. */
    public static Vec3 sole(Vec3 a, Vec3 b) {
        Vec3 axis = b.subtract(a);
        Vec3 unit = axis.normalize();
        Vec3 radial = new Vec3(0, -1, 0).add(unit.scale(unit.y));
        return a.lerp(b, axis.y < 0 ? 7. / 6 : -1. / 6)
                .add(radial.normalize().scale(axis.length() * 2 / 7));
    }

    /** Search down only. The visible snow layer can be higher than its collision box. */
    @Nullable
    public static Surface below(BlockGetter world, Vec3 at, double depth) {
        double top = at.y + .06;
        for (int y = Mth.floor(top); y >= Mth.floor(at.y - depth); y--) {
            BlockPos pos = BlockPos.containing(at.x, y, at.z);
            var state = world.getBlockState(pos);
            if (state.isAir()) continue;
            var shape =
                    state.is(Blocks.SNOW)
                            ? state.getShape(world, pos)
                            : state.getCollisionShape(world, pos);
            double height =
                    shape.max(
                            net.minecraft.core.Direction.Axis.Y,
                            at.z - pos.getZ(),
                            at.x - pos.getX());
            var fluid = state.getFluidState();
            double wet =
                    fluid.is(FluidTags.WATER)
                            ? fluid.getHeight(world, pos)
                            : Double.NEGATIVE_INFINITY;
            double surface = y + Math.max(height, wet);
            if (surface > top) return null;
            if (surface >= at.y - depth)
                return new Surface(new Vec3(at.x, surface, at.z), state, wet > height);
        }
        return null;
    }
}
