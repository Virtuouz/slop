package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.DataResult;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A move ready to run: its file with the blade path of each node found and checked. The server and
 * the player's game make the same one from the same files.
 *
 * @param paths the blade path of each node, by the node's name
 */
public record Plan(ResourceLocation id, Graph graph, Map<String, BladePath> paths) {
    /** Or what is wrong, for the author of the file. */
    public static DataResult<Plan> of(
            ResourceLocation id,
            Graph graph,
            Function<ResourceLocation, @Nullable BladePath> find) {
        Map<String, BladePath> paths = new HashMap<>();
        for (var entry : graph.nodes().entrySet()) {
            Graph.Node node = entry.getValue();
            String where = "nodes: " + entry.getKey() + ": ";
            BladePath path = find.apply(node.clip());
            if (path == null) {
                return DataResult.error(() -> where + "clip: there is no path " + node.clip());
            }
            double end =
                    Math.max(
                            node.from() + node.ticks(),
                            node.rest().map(Graph.Span::end).orElse(0.0));
            if (end > path.ticks() + 1.0E-3) {
                return DataResult.error(() ->
                        where
                                + "clip: "
                                + node.clip()
                                + " ends at tick "
                                + path.ticks()
                                + ", the node needs "
                                + end);
            }
            for (Graph.Blow blow : node.blows()) {
                if (!path.tracks().containsKey(blow.track())) {
                    return DataResult.error(() ->
                            where
                                    + "blows: "
                                    + blow.id()
                                    + ": "
                                    + node.clip()
                                    + " has no track "
                                    + blow.track());
                }
            }
            if (node.thrown().isPresent()
                    && !path.tracks().containsKey(node.thrown().get().track())) {
                return DataResult.error(() ->
                        where
                                + "throw: "
                                + node.clip()
                                + " has no track "
                                + node.thrown().get().track());
            }
            paths.put(entry.getKey(), path);
        }
        return DataResult.success(new Plan(id, graph, Map.copyOf(paths)));
    }

    public Graph.Node node(String name) {
        return graph.nodes().get(name);
    }

    public Track track(String node, String track) {
        return paths.get(node).tracks().get(track);
    }

    public List<Vec3> edge(Graph.Blow blow) {
        return graph.edges().get(blow.edge());
    }

    /** Whose weapon a blow is done with. Anything that isn't a hand's counts as the main one's. */
    public Graph.Side side(Graph.Node node, Graph.Blow blow) {
        if (node.thrown().isPresent() && node.thrown().get().track().equals(blow.track())) {
            return node.thrown().get().hand();
        }
        return blow.track().equals("off") ? Graph.Side.OFF : Graph.Side.MAIN;
    }
}
