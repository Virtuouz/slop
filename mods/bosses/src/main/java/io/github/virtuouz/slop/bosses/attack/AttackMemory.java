package io.github.virtuouz.slop.bosses.attack;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

/** What one boss has to remember between its attacks. All of it is saved, in ticks. */
final class AttackMemory {
    /** About one attack. */
    static final class Past {
        /** How many others have begun since it did, or since the fight began. */
        int others;

        boolean used;
        int cooldown;

        /** It couldn't begin, and isn't asked again for so long. */
        int refused;
    }

    /** Nothing has happened yet, or it gave up since. Only of use with {@code steady_pauses}. */
    boolean fresh = true;

    /** Until the next attack that isn't {@code first}. */
    int pause;

    /** Until the first one of a new fight, whichever it is. */
    int opening;

    int phaseTicks;
    private final Map<String, Past> past = new HashMap<>();

    Past past(String name) {
        return past.computeIfAbsent(name, any -> new Past());
    }

    void begun(FightTable table, String name) {
        table.attacks().forEach(entry -> past(entry.name()).others++);
        Past own = past(name);
        own.others = 0;
        own.used = true;
    }

    /** While it fights and could act. */
    void tick() {
        phaseTicks++;
        rest();
    }

    /** What rests gets nearer to its next time. */
    void rest() {
        for (Past one : past.values()) {
            one.cooldown = Math.max(0, one.cooldown - 1);
            one.refused = Math.max(0, one.refused - 1);
        }
    }

    void clear() {
        fresh = true;
        pause = 0;
        opening = 0;
        phaseTicks = 0;
        past.clear();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("fresh", fresh);
        tag.putInt("pause", pause);
        tag.putInt("opening", opening);
        tag.putInt("phase_ticks", phaseTicks);
        CompoundTag attacks = new CompoundTag();
        past.forEach((name, one) -> {
            CompoundTag own = new CompoundTag();
            own.putInt("others", one.others);
            own.putBoolean("used", one.used);
            own.putInt("cooldown", one.cooldown);
            own.putInt("refused", one.refused);
            attacks.put(name, own);
        });
        tag.put("attacks", attacks);
        return tag;
    }

    void load(CompoundTag tag) {
        clear();
        fresh = !tag.contains("fresh") || tag.getBoolean("fresh");
        pause = tag.getInt("pause");
        opening = tag.getInt("opening");
        phaseTicks = tag.getInt("phase_ticks");
        CompoundTag attacks = tag.getCompound("attacks");
        for (String name : attacks.getAllKeys()) {
            CompoundTag own = attacks.getCompound(name);
            Past one = past(name);
            one.others = own.getInt("others");
            one.used = own.getBoolean("used");
            one.cooldown = own.getInt("cooldown");
            one.refused = own.getInt("refused");
        }
    }
}
