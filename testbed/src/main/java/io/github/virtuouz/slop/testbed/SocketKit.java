package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.SocketKit.Part.*;
import static io.github.virtuouz.slop.testbed.SocketKit.Socket.*;

import java.util.Map;

/** Each prop has one parent. Replace the whole assignment at an edit. */
public enum SocketKit {
    SHIELD(Map.of(CYAN, RIGHT, OBLONG, LEFT, CASE, BACK)),
    SPLIT(Map.of(CYAN, LEFT, AMBER, RIGHT, CASE, BACK)),
    WHEEL(Map.of(ARC_HIGH, RIGHT, ARC_LOW, LEFT, WARM, HIP)),
    FLANK(Map.of(DARK, RIGHT, RIM, LEFT)),
    TWINS(Map.of(DARK, RIGHT, DARK_SHORT, LEFT)),
    REACH(Map.of(LONG, RIGHT)),
    ARCHER(Map.of(BOW, LEFT, ARROW, RIGHT)),
    DUELLIST(Map.of(GOLD, RIGHT, BRACER, FOREARM));

    public enum Socket {
        RIGHT,
        LEFT,
        FOREARM,
        HIP,
        BACK
    }

    public enum Part {
        CYAN,
        AMBER,
        ARC_HIGH,
        ARC_LOW,
        OBLONG,
        RIM,
        DARK,
        DARK_SHORT,
        LONG,
        BOW,
        ARROW,
        GOLD,
        BRACER,
        WARM,
        CASE
    }

    private final Map<Part, Socket> mounts;

    SocketKit(Map<Part, Socket> mounts) {
        this.mounts = mounts;
    }

    public Map<Part, Socket> mounts() {
        return mounts;
    }

    /** The white edit changes the hand carrying cyan on the first frame of the split. */
    public static SocketKit lead(int frame) {
        if (frame < 975 || frame >= 1385) throw new IllegalArgumentException("Outside W11–14");
        return frame < 1115 ? SHIELD : SPLIT;
    }
}
