package io.github.virtuouz.slop.core.api.fx;

/** What is wrong with an effect's file, with the place in it. Never stops the game. */
public final class FxMistake extends Exception {
    private static final long serialVersionUID = 1;

    public FxMistake(String where, String what) {
        super(where.isEmpty() ? what : where + ": " + what);
    }
}
