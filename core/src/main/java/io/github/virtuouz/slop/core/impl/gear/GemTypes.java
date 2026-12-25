package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;

/** The behaviors gem files can name. */
public final class GemTypes {
    public static final TypeRegistry<GemBehavior> BEHAVIORS =
            new TypeRegistry<>("behavior", GemBehavior::type);

    private GemTypes() {}
}
