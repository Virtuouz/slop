package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.UUID;

/** Kept on the object so commands that edit entity tags can't detach ownership. */
public interface EventMob extends EventActions.Member {
    void slopEvents$own(UUID run);
}
