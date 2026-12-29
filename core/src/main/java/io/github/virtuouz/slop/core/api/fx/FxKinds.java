package io.github.virtuouz.slop.core.api.fx;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * The kinds of layers an effect can be built from. A mod adds one while the game starts: here how
 * its keys are read, and in its client code ({@code FxLayers}) how it is drawn.
 */
public final class FxKinds {
    /** What one layer of one file asks for, read and checked. */
    public interface Plan {
        /**
         * Whether it paints over what is behind it. A warning needs a layer that does, since added
         * light can't be seen against a bright sky.
         */
        boolean covers();
    }

    @FunctionalInterface
    public interface Reader {
        /** Reads every key it knows. The caller finds the unknown ones. */
        Plan read(FxParams keys) throws FxMistake;
    }

    private static final Map<String, Reader> READERS = new ConcurrentHashMap<>();

    private FxKinds() {}

    /**
     * @param kind as in the file, such as {@code slop_core:ring}
     */
    public static void register(String kind, Reader reader) {
        if (READERS.putIfAbsent(kind, reader) != null) {
            throw new IllegalStateException(kind + " is read by two");
        }
    }

    @Nullable
    static Reader reader(String kind) {
        return READERS.get(kind);
    }

    static String known() {
        return String.join(", ", READERS.keySet().stream().sorted().toList());
    }
}
