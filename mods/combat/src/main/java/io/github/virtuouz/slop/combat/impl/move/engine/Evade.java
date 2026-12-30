package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Responses belong to the hands that paid. A woven pair can keep its ordinary swings. */
public record Evade(Weapon weapon, Grip grip, Plan.Bundle bundle) {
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
            if (!MoveData.declared(data, id)) return null;
        } else if (Weapon.of(player).filter(w -> w.refusal().isEmpty()).isEmpty()) return null;
        var bundle = MoveData.bundle(data, id).result().orElse(null);
        if (bundle == null) return null;
        var binding = bundle.root().profile().rules().orElseThrow().binding();
        if (binding.off().isPresent() != pair.isPresent()
                || (!binding.responses().containsKey(Response.ROLL)
                        && !binding.responses().containsKey(Response.PERFECT_DODGE))) return null;
        return new Evade(
                new Weapon(style.id(), style.moveset(), pair, new Moves(id, Optional.empty())),
                Grip.of(player, pair.isPresent()),
                bundle);
    }

    public boolean has(Response response) {
        return bundle.root()
                .profile()
                .rules()
                .orElseThrow()
                .binding()
                .responses()
                .containsKey(response);
    }

    public Run run(Player player, Response response, int action, double start, int ticks) {
        var target =
                bundle.root().profile().rules().orElseThrow().binding().responses().get(response);
        var plan = bundle.plans().get(target.graph());
        var wish = Wish.of(player, plan.id(), Steering.NONE, true, false).orElseThrow();
        double speed =
                response == Response.ROLL
                        ? 20.0 / ticks
                        : 20 / plan.graph().clock().flatMap(c -> c.swing()).orElse(10.0);
        var ask =
                new Ask(
                        plan.id(),
                        speed,
                        wish.mainLength(),
                        wish.offLength(),
                        wish.mirrored(),
                        wish.from(),
                        Steering.NONE);
        return Run.at(action, plan, ask, target.node(), -1, StepWay.NONE, start, 0, 0, false);
    }
}
