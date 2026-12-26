package io.github.virtuouz.slop.magic.impl.trace;

import java.util.Locale;

/**
 * What the judge says about a trace.
 *
 * @param average how far trace and sigil are apart, on the whole
 * @param worst how far they are apart where they fit worst
 */
public record Verdict(Grade grade, Reason reason, double average, double worst) {
    /** Why a trace failed, for the player to see. */
    public enum Reason {
        NONE,
        /** It ends before the sigil does. */
        UNFINISHED,
        /** It is some other shape, leaves a part out or adds one. */
        STRAYED,
        /** No hand draws like that. */
        TOO_FAST,
        /** No game of ours sends this. */
        NONSENSE;

        public String key() {
            return "slop_magic.reason." + name().toLowerCase(Locale.ROOT);
        }
    }

    static Verdict failed(Reason reason) {
        return new Verdict(Grade.FAILED, reason, Double.NaN, Double.NaN);
    }

    public boolean passed() {
        return grade != Grade.FAILED;
    }
}
