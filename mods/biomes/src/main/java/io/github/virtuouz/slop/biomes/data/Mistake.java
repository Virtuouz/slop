package io.github.virtuouz.slop.biomes.data;

/** A file that can't be used. The message is for the one who wrote it. */
public final class Mistake extends RuntimeException {
    private static final long serialVersionUID = 1;

    public Mistake(String message) {
        super(message);
    }
}
