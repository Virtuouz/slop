package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import java.util.Optional;
import java.util.stream.Stream;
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
        ResourceLocation id, Moveset moveset, Optional<DualWielding.Pair> pair, Moves moves) {
    /** Empty for everything that swings as before, also if a file of its moves is missing. */
    public static Optional<Weapon> of(Player player) {
        RegistryAccess registries = player.level().registryAccess();
        Optional<DualWielding.Pair> pair = DualWielding.of(player);
        return pair.map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(registries, player.getMainHandItem()))
                .flatMap(found ->
                        found.moveset()
                                .moves()
                                .filter(moves -> whole(registries, moves))
                                .map(moves ->
                                        new Weapon(found.id(), found.moveset(), pair, moves)));
    }

    private static boolean whole(RegistryAccess registries, Moves moves) {
        return Stream.concat(Stream.of(moves.light()), moves.heavy().stream())
                .allMatch(move -> MoveData.plan(registries, move).isPresent());
    }

    public Optional<ResourceLocation> move(Graph.Input input) {
        return input == Graph.Input.HEAVY ? moves.heavy() : Optional.of(moves.light());
    }
}
