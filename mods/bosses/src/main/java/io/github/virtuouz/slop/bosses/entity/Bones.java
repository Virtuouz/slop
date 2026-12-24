package io.github.virtuouz.slop.bosses.entity;

import java.util.LinkedHashSet;
import java.util.Set;

/** A set of bone names as one synced string. */
final class Bones {
    private Bones() {}

    static Set<String> read(String names) {
        return names.isEmpty() ? Set.of() : Set.of(names.split(","));
    }

    static String with(String names, String bone, boolean hidden) {
        Set<String> set = new LinkedHashSet<>(read(names));
        if (hidden) {
            set.add(bone);
        } else {
            set.remove(bone);
        }
        return String.join(",", set);
    }
}
