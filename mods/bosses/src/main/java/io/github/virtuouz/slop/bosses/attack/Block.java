package io.github.virtuouz.slop.bosses.attack;

/** What keeps an attack from coming now. */
enum Block {
    OFF("switched off"),
    CLOSED("only during %s"),
    NO_WEIGHT("only by command, in a pair or when it is due"),
    PHASE("not in this phase"),
    PLAYERS("not for this many players"),
    NOBODY("nobody to turn to"),
    RANGE("the target is too near or too far"),
    FIRST_AFTER("too early in this phase, %s s left"),
    COOLDOWN("cooldown, %s s left"),
    REFUSED("found no way to begin, asked again in %s s"),
    UNWANTED("of no use now"),
    AFTER("never right after %s"),
    /** From here on, what goes on is in the way, so that waiting helps. */
    AT_ONCE("enough is going on"),
    RUNNING("still going on"),
    EXCLUDED("not beside what is going on"),
    RESERVED("what it needs is in use"),
    /** From here on, it only stands back, and comes if nothing else is left. */
    BETWEEN("used %s attacks ago"),
    ROOM("would delay what is due next"),
    SORT("it is time for another sort");

    private final String text;

    Block(String text) {
        this.text = text;
    }

    /** It goes away as soon as other attacks are over. */
    boolean passesWithOthers() {
        return this == AT_ONCE || this == RUNNING || this == EXCLUDED || this == RESERVED;
    }

    String text(Object number) {
        return text.formatted(number);
    }
}
