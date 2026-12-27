package io.github.virtuouz.slop.core.api.scene;

/** Why a scene is over. */
public enum EndReason {
    /** It ran to its end. */
    COMPLETED,
    /** By command or a mod. */
    STOPPED,
    /** Another scene took its place. */
    REPLACED,
    /** Nobody was left, and the file says to end then. */
    EMPTY,
    /** Something it placed died or was removed. */
    ENTITY_REMOVED,
    /** A condition wasn't met in time, and the file says to end then. */
    TIMED_OUT,
    /** The server restarted, and the file says not to go on. */
    RESTART,
    /** A step failed, or the saved run can't be read. */
    BROKEN
}
