package io.github.virtuouz.slop.bosses.reset;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What a preview found, or what a reset has removed so far.
 *
 * @param stacks item stacks in containers and on armor stands and item frames
 * @param chunks the chunks it covers: those of the area that were loaded at the start
 * @param notLoaded chunks of the area that weren't, and stay as they are
 * @param givenUp covered chunks that were unloaded and didn't come back, so they were left
 * @param ticks ticks it has worked, {@code totalNanos} all it took of them, and {@code
 *     maxTickNanos} the longest of its shares of one
 */
public record ResetReport(
        ResourceLocation area,
        ResetMode mode,
        Map<ResourceLocation, Long> blocks,
        Map<ResourceLocation, Long> entities,
        long containers,
        long stacks,
        int chunks,
        int notLoaded,
        int givenUp,
        int ticks,
        long totalNanos,
        long maxTickNanos) {
    public long blockCount() {
        return blocks.values().stream().mapToLong(Long::longValue).sum();
    }

    public long entityCount() {
        return entities.values().stream().mapToLong(Long::longValue).sum();
    }
}
