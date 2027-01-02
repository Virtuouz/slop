package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.data.ShieldPartner;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * What a player holds, if it fights with moves: one weapon or a pair. This alone decides between
 * moves and today's swings, the same on the server and in the player's game.
 *
 * @param id the moveset's, or the pair's
 * @param pair the two weapons, if it is a pair
 */
public record Weapon(
        ResourceLocation id,
        Moveset moveset,
        Optional<DualWielding.Pair> pair,
        Moves moves,
        Optional<String> refusal) {
    public Weapon(
            ResourceLocation id, Moveset moveset, Optional<DualWielding.Pair> pair, Moves moves) {
        this(id, moveset, pair, moves, Optional.empty());
    }

    private static final Map<RegistryAccess, Set<String>> REPORTED = new WeakHashMap<>();

    public static boolean charges(Player player) {
        return of(player)
                .flatMap(w -> w.moves.heavy())
                .flatMap(id -> MoveData.plan(player.registryAccess(), id))
                .map(plan ->
                        !plan.graph().charges().isEmpty()
                                || plan.profile()
                                        .rules()
                                        .map(r ->
                                                r.nodes().values().stream()
                                                        .anyMatch(n -> n.charge().isPresent()))
                                        .orElse(false))
                .orElse(false);
    }

    public static Optional<Weapon> of(Player player) {
        RegistryAccess data = player.level().registryAccess();
        var pair = DualWielding.of(player);
        var stack = player.getMainHandItem();
        var found = pair.map(DualWielding.Pair::weapon).or(() -> Movesets.of(data, stack));
        if (found.isEmpty()) return Optional.empty();
        var style = found.get();
        var partner = ShieldRules.partner(player);
        var selectedMoves = partner.map(ShieldPartner::blows).or(style.moveset()::moves);
        if (selectedMoves.isEmpty()) return Optional.empty();
        var weapon = new Weapon(style.id(), style.moveset(), pair, selectedMoves.get());
        var selected =
                weapon.whole(
                        data,
                        () -> {
                            if (partner.isPresent()) return Set.of(partner.get().ability());
                            Set<ResourceLocation> abilities = new LinkedHashSet<>();
                            style.moveset().ability().ifPresent(abilities::add);
                            Abilities.base(data, stack)
                                    .or(() ->
                                            Movesets.of(data, stack)
                                                    .flatMap(main -> main.moveset().ability()))
                                    .ifPresent(abilities::add);
                            Abilities.own(data, stack).stream()
                                    .limit(AbilityData.SLOTS - 1)
                                    .forEach(abilities::add);
                            return abilities;
                        },
                        player.level().isClientSide());
        selected.flatMap(Weapon::refusal)
                .ifPresent(reason ->
                        report(
                                data,
                                stack.getItem()
                                        + " / "
                                        + player.getOffhandItem().getItem()
                                        + " "
                                        + reason));
        return selected;
    }

    private static synchronized void report(RegistryAccess registries, String reason) {
        if (REPORTED.computeIfAbsent(registries, k -> new HashSet<>()).add(reason)) {
            SlopCombat.LOGGER.warn("Refused Combat profile {}", reason);
        }
    }

    // Returning empty hands control to legacy swings. A refused v2 keeps that gate closed.
    Optional<Weapon> whole(
            RegistryAccess data, Supplier<Collection<ResourceLocation>> abilities, boolean client) {
        if (!MoveData.declared(data, moves.light())
                && moves.heavy().filter(id -> MoveData.declared(data, id)).isEmpty()) {
            if (MoveData.plan(data, moves.light()).isEmpty()) return Optional.empty();
            if (moves.heavy().isPresent() && MoveData.plan(data, moves.heavy().get()).isEmpty())
                return Optional.empty();
            return Optional.of(this);
        }
        var staged = MoveData.bundle(data, moves.light());
        Optional<String> problem = staged.error().map(error -> error.message());
        if (staged.result().isPresent()) {
            var bundle = staged.result().get();
            problem = check(data, abilities.get(), bundle);
            if (problem.isEmpty() && client) problem = MoveData.artProblem(bundle);
            problem =
                    problem.map(
                            reason -> "revision " + bundle.manifest().revision() + " " + reason);
        }
        return Optional.of(
                new Weapon(
                        id,
                        moveset,
                        pair,
                        moves,
                        problem.map(reason ->
                                "style " + id + " graph " + moves.light() + " " + reason)));
    }

    private Optional<String> check(
            RegistryAccess data, Collection<ResourceLocation> abilities, Plan.Bundle bundle) {
        if (moves.heavy().isPresent() && !bundle.plans().containsKey(moves.heavy().get()))
            return Optional.of("moves.heavy missing from binding.required " + moves.heavy().get());
        var binding = bundle.root().profile().rules().orElseThrow().binding();
        if (pair.isPresent() && binding.off().isEmpty())
            return Optional.of("pair missing binding.off");
        for (var id : abilities) {
            var ability = AbilityData.ability(data, id);
            if (ability.isEmpty()) return Optional.of("missing or invalid ability/" + id);
            var move = ability.get().move();
            if (move.isPresent() && !bundle.plans().containsKey(move.get()))
                return Optional.of(
                        "ability/" + id + " move missing from binding.required " + move.get());
        }
        return Optional.empty();
    }

    public Optional<ResourceLocation> move(Graph.Input input) {
        if (refusal.isPresent()) return Optional.empty();
        return input == Graph.Input.HEAVY ? moves.heavy() : Optional.of(moves.light());
    }
}
