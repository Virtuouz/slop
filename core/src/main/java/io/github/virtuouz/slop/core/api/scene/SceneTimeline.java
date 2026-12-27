package io.github.virtuouz.slop.core.api.scene;

import java.util.ArrayList;
import java.util.List;

/**
 * The clock of a scene as a player's game keeps it between the server's messages, and which steps
 * it has yet to show. Plain arithmetic, so that the server's tests can follow what a player sees.
 */
public final class SceneTimeline {
    private final SceneDefinition scene;
    private int synced;
    private int next;
    private boolean running;
    private int since;
    private int shown;

    /**
     * A step that is now to be shown.
     *
     * @param late ticks since it happened, for those who came after
     */
    public record Due(SceneStep step, int late) {}

    public SceneTimeline(SceneDefinition scene, int clock, int next, boolean running) {
        this.scene = scene;
        sync(clock, next, running);
    }

    public SceneDefinition scene() {
        return scene;
    }

    /** The server's clock, its first step not yet done, and whether the clock moves. */
    public void sync(int clock, int next, boolean running) {
        synced = clock;
        this.next = next;
        this.running = running;
        since = 0;
    }

    public void tick() {
        if (running) {
            since++;
        }
    }

    /** Ticks into the scene. It never passes a step that the server may still be waiting at. */
    public int clock() {
        int clock = synced + since;
        List<SceneDefinition.Timed> steps = scene.steps();
        for (int i = next; i < steps.size(); i++) {
            if (steps.get(i).step().mayHold()) {
                return Math.max(synced, Math.min(clock, steps.get(i).at()));
            }
        }
        return clock;
    }

    /** Whether the clock moves. */
    public boolean isRunning() {
        return running;
    }

    /** The steps reached since the last call, in order. Each comes once. */
    public List<Due> due() {
        int clock = clock();
        List<Due> due = new ArrayList<>();
        List<SceneDefinition.Timed> steps = scene.steps();
        while (shown < steps.size() && steps.get(shown).at() <= clock) {
            SceneDefinition.Timed timed = steps.get(shown++);
            due.add(new Due(timed.step(), clock - timed.at()));
        }
        return due;
    }
}
