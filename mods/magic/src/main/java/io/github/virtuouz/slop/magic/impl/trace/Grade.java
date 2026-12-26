package io.github.virtuouz.slop.magic.impl.trace;

/** How well a sigil was traced. */
public enum Grade {
    FAILED,
    ROUGH,
    CLEAN,
    FLAWLESS;

    public String key() {
        return "slop_magic.grade." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
