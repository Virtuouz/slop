package io.github.virtuouz.slop.events;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/** Kept on the object so commands that edit entity tags can't detach ownership. */
public interface EventMob {
    @Nullable
    UUID slopEvents$owner();

    void slopEvents$own(UUID run);
}
