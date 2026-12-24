package io.github.virtuouz.slop.poi.planner;

import java.util.Optional;
import java.util.Set;

/**
 * One part of planning. A step keeps nothing between calls, because many places are planned at
 * once.
 */
public interface Step {
    /** Also what its random numbers come from, so a step that replaces another may keep it. */
    String name();

    /** What it reads. An earlier step has to make each of them. */
    Set<Key<?>> inputs();

    /** What it writes. */
    Set<Key<?>> outputs();

    /** Empty if it worked, else why no plan can be made this way. */
    Optional<String> run(StepContext context);
}
