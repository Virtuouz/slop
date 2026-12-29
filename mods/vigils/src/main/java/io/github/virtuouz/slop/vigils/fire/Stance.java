package io.github.virtuouz.slop.vigils.fire;

import net.minecraft.util.StringRepresentable;

/** How the keeper sits, which says how things stand with its fire. */
public enum Stance implements StringRepresentable {
    /** The hands lie open beside the fire: it is there for everybody. */
    OPEN("open", 15),
    /** The hands are closed around it: only for its owner. */
    CLOSED("closed", 9),
    /** The fire is out and the head raised. */
    OUT("out", 0);

    /** How long it takes to go from one to another, in ticks. */
    public static final int MOVES = 24;

    private final String name;
    final int light;

    Stance(String name, int light) {
        this.name = name;
        this.light = light;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
