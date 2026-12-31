package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Dodge;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Profile.Target;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.Pass;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Responses belong to the hands that paid. A woven pair can keep its ordinary swings. */
public record Evade(
        Weapon weapon, Grip grip, Plan.Bundle bundle, Response selected, StepWay direction) {
    public static @Nullable Evade select(Player player, Vec3 vector, boolean air) {
        var base = of(player);
        if (base == null) return null;
        Vec3 local = vector.yRot((float) Math.toRadians(player.getYRot()));
        StepWay way =
                Math.abs(local.x) > Math.abs(local.z)
                        ? (local.x > 0 ? StepWay.LEFT : StepWay.RIGHT)
                        : (local.z > 0 ? StepWay.FORWARD : StepWay.BACK);
        StepWay authored = player.getMainArm() == HumanoidArm.LEFT ? way.mirrored() : way;
        Response family = air ? Response.AIR_ROLL : Response.ROLL;
        Response variant = Response.valueOf(family.name() + "_" + authored.name());
        Response chosen = base.has(variant) ? variant : family;
        if (air && !base.has(chosen)) {
            var ground = Response.valueOf("ROLL_" + authored.name());
            chosen = base.has(ground) ? ground : Response.ROLL;
        }
        return new Evade(base.weapon, base.grip, base.bundle, chosen, way);
    }

    public @Nullable Dodge dodge() {
        var target = responses().get(selected);
        if (target == null) return null;
        return bundle.plans()
                .get(target.graph())
                .profile()
                .rules()
                .orElseThrow()
                .nodes()
                .get(target.node())
                .dodge()
                .orElse(null);
    }

    public static @Nullable Evade of(Player player) {
        var data = player.registryAccess();
        var pair = DualWielding.of(player);
        var style =
                pair.map(DualWielding.Pair::weapon)
                        .or(() -> Movesets.of(data, player.getMainHandItem()))
                        .orElse(null);
        if (style == null) return null;
        var moves = style.moveset().moves();
        var id = moves.map(Moves::light).orElse(null);
        if (id == null || !MoveData.declared(data, id)) {
            var main = Movesets.of(data, player.getMainHandItem()).orElse(null);
            if (main == null) return null;
            id = main.id().withPrefix("roll/");
            if (pair.isPresent()) {
                var off = Movesets.of(data, player.getOffhandItem()).orElse(null);
                if (off == null) return null;
                id = id.withSuffix("/" + off.id().getNamespace() + "/" + off.id().getPath());
            }
            if (!MoveData.declared(data, id)) {
                // An ordinary woven pair may have no separate graph. Keep the main hand's dodge.
                if (pair.isEmpty()) return null;
                id =
                        main.moveset()
                                .moves()
                                .map(Moves::light)
                                .filter(key -> MoveData.declared(data, key))
                                .orElse(main.id().withPrefix("roll/"));
                if (!MoveData.declared(data, id)) return null;
            }
        } else if (Weapon.of(player).filter(w -> w.refusal().isEmpty()).isEmpty()) return null;
        var bundle = MoveData.bundle(data, id).result().orElse(null);
        if (bundle == null) return null;
        var binding = bundle.root().profile().rules().orElseThrow().binding();
        if (binding.off().isPresent() && pair.isEmpty()
                || (binding.responses().keySet().stream().noneMatch(Response::roll)
                        && !binding.responses().containsKey(Response.PERFECT_DODGE))) return null;
        return new Evade(
                new Weapon(style.id(), style.moveset(), pair, new Moves(id, Optional.empty())),
                Grip.of(player, pair.isPresent()),
                bundle,
                Response.ROLL,
                StepWay.NONE);
    }

    private Map<Response, Target> responses() {
        return bundle.root().profile().rules().orElseThrow().binding().responses();
    }

    public boolean has(Response response) {
        return responses().containsKey(response);
    }

    public Response perfect(Player player, Rules.Movement movement, Crowd crowd) {
        StepWay side = movement.held().across();
        if (side == StepWay.NONE
                && has(Response.PERFECT_DODGE_LEFT)
                && has(Response.PERFECT_DODGE_RIGHT)) {
            var target = responses().get(Response.PERFECT_DODGE);
            if (target != null) {
                var pass =
                        bundle.plans().get(target.graph()).node(target.node()).pass().orElse(null);
                if (pass != null && pass.beside().isPresent())
                    side = Pass.nearer(pass, player, crowd, movement.lastSide());
            }
        }
        if (player.getMainArm() == HumanoidArm.LEFT) side = side.mirrored();
        return switch (side) {
            case LEFT ->
                    has(Response.PERFECT_DODGE_LEFT)
                            ? Response.PERFECT_DODGE_LEFT
                            : Response.PERFECT_DODGE;
            case RIGHT ->
                    has(Response.PERFECT_DODGE_RIGHT)
                            ? Response.PERFECT_DODGE_RIGHT
                            : Response.PERFECT_DODGE;
            default -> Response.PERFECT_DODGE;
        };
    }

    public Run run(Player player, Response response, int action, double start, int ticks) {
        var target = responses().get(response);
        var plan = bundle.plans().get(target.graph());
        var dodge = response.roll() ? dodge() : null;
        var way = dodge == null ? StepWay.NONE : direction;
        var keys =
                switch (way) {
                    case LEFT, RIGHT -> new Steering(StepWay.NONE, way);
                    default -> new Steering(way, StepWay.NONE);
                };
        var wish = Wish.of(player, plan.id(), keys, true, false).orElseThrow();
        double speed =
                response.roll()
                        ? 20.0 / ticks
                        : 20 / plan.graph().clock().flatMap(c -> c.swing()).orElse(10.0);
        var ask =
                new Ask(
                        plan.id(),
                        speed,
                        wish.mainLength(),
                        wish.offLength(),
                        wish.mirrored() ^ (dodge != null && dodge.mirror()),
                        wish.from(),
                        keys);
        return Run.at(
                action,
                plan,
                ask,
                target.node(),
                -1,
                plan.node(target.node()).steer().containsKey(way) ? way : StepWay.NONE,
                start,
                0,
                0,
                false);
    }
}
