package io.github.virtuouz.slop.biomes.assemble;

import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.biomes.data.Growth;
import io.github.virtuouz.slop.biomes.data.Mistake;
import io.github.virtuouz.slop.biomes.data.PartKind;
import io.github.virtuouz.slop.biomes.data.Parts;
import io.github.virtuouz.slop.biomes.data.Stand;
import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.growth.Budget;
import io.github.virtuouz.slop.biomes.growth.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Makes the trees and rocks of a biome ready to grow. What can't be used is missing. */
final class ThingMaker {
    private ThingMaker() {}

    /** Only the thing, wherever it may stand. */
    static Kind one(Parts parts, String id) {
        List<String> missing = new ArrayList<>();
        Thing thing = read(parts, id);
        Kind kind = thing.stands() ? Kind.of(id, thing, Stand.ANYWHERE, missing::add) : null;
        if (kind == null || !missing.isEmpty()) {
            throw new Mistake(
                    missing.isEmpty() ? "has no body of its own" : String.join("; ", missing));
        }
        return kind;
    }

    private static Thing read(Parts parts, String id) {
        return PartKind.THING.read(
                parts.resolve(PartKind.THING, new JsonPrimitive(id), new ArrayList<>()));
    }

    static List<Kind> things(Parts parts, Growth growth, Consumer<String> missing) {
        List<Kind> kinds = new ArrayList<>();
        growth.things()
                .forEach((id, stand) -> {
                    String where = "growth.things: " + id + ": ";
                    try {
                        Thing thing = read(parts, id);
                        if (!thing.stands()) {
                            missing.accept(where + "it is only a part, without a body of its own");
                            return;
                        }
                        Kind kind = Kind.of(id, thing, stand, what -> missing.accept(where + what));
                        if (kind != null) {
                            kinds.add(kind);
                        }
                    } catch (Mistake e) {
                        missing.accept("growth.things: " + e.getMessage());
                    }
                });
        for (Kind kind : kinds) {
            kind.stand()
                    .beside()
                    .filter(beside -> kinds.stream().noneMatch(k -> k.id().equals(beside.thing())))
                    .ifPresent(beside ->
                            missing.accept(
                                    "growth.things: "
                                            + kind.id()
                                            + " never appears, as the biome doesn't have "
                                            + beside.thing()));
        }
        Budget budget = Budget.estimate(kinds);
        if (budget.blocks() > Budget.MOST) {
            missing.accept(
                    "growth.things: about "
                            + budget.blocks()
                            + " blocks in each chunk, more than "
                            + Budget.MOST
                            + ". New chunks may take longer. "
                            + budget.most()
                            + " has the most");
        }
        return List.copyOf(kinds);
    }
}
