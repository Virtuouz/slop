package io.github.virtuouz.slop.core.api.jobs;

/**
 * What a job copied on the server thread for its calculation. Make it a record of plain values,
 * with no level, chunk or entity in it: the world changes while the calculation runs, and only the
 * server thread may touch it. See {@link Jobs} for what is checked.
 */
public interface Snapshot {}
