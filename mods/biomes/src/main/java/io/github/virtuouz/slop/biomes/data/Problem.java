package io.github.virtuouz.slop.biomes.data;

/**
 * Something wrong with a file.
 *
 * @param file its path in the data pack
 * @param leftOut whether the whole file is left out. Otherwise only what is named is missing.
 */
public record Problem(String file, String what, boolean leftOut) {
    public String describe() {
        return file + (leftOut ? " is left out: " : ": ") + what;
    }
}
