package io.github.virtuouz.slop.core.client.fx;

import io.github.virtuouz.slop.core.api.fx.FxKinds;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * How each kind of layer is drawn. A mod adds a kind while the game starts: how its keys are read
 * with {@link FxKinds#register}, and here what draws the plan that came of it.
 */
public final class FxLayers {
    private static final Map<Class<?>, Function<FxKinds.Plan, FxLayer>> DRAWN =
            new ConcurrentHashMap<>();

    private FxLayers() {}

    /**
     * @param begin makes the layer of one effect that starts to play
     */
    public static <P extends FxKinds.Plan> void register(
            Class<P> plan, Function<P, FxLayer> begin) {
        if (DRAWN.putIfAbsent(plan, made -> begin.apply(plan.cast(made))) != null) {
            throw new IllegalStateException(plan + " is drawn by two");
        }
    }

    /** Null for a kind that is read but that nothing draws, as on a server. */
    @Nullable
    static FxLayer begin(FxKinds.Plan plan) {
        Function<FxKinds.Plan, FxLayer> begin = DRAWN.get(plan.getClass());
        return begin == null ? null : begin.apply(plan);
    }
}
