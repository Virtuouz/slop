package io.github.virtuouz.slop.bosses.attack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** What one boss has to remember between its attacks. All of it is saved, in ticks. */
final class AttackMemory {
    /** No rule looks further back. */
    static final int REMEMBERED = 10;

    /** About one attack. */
    static final class Past {
        /** How many others have begun since it did, or since the fight began. */
        int others;

        /** The same, but for those that began while its phase or the players ruled it out. */
        int waited;

        boolean used;
        int cooldown;

        /** It couldn't begin, and isn't asked again for so long. */
        int refused;
    }

    /** About one landmark. */
    static final class Mark {
        /** Its share of health was reached. It stays so when the boss heals. */
        boolean passed;

        boolean came;

        /** Until it can come again, or be tried again. */
        int wait;
    }

    /**
     * The first pause is still to begin: nothing has happened yet, or it gave up since. Only of use
     * with {@code steady_pauses} or a first pause from when the boss is ready.
     */
    boolean fresh = true;

    /** Until the next attack that isn't {@code first}. */
    int pause;

    /** Until the first one of a new fight, whichever it is. */
    int opening;

    int phaseTicks;

    /** The last ones, the newest last. Those during another don't count. */
    final List<String> recent = new ArrayList<>();

    private final Map<String, Past> past = new HashMap<>();
    private final Map<String, Mark> marks = new HashMap<>();

    Past past(String name) {
        return past.computeIfAbsent(name, any -> new Past());
    }

    Mark mark(String name) {
        return marks.computeIfAbsent(name, any -> new Mark());
    }

    /** Notes each landmark whose share of health is reached, however many it is at once. */
    void reached(FightTable table, double health) {
        for (Landmark one : table.landmarks()) {
            if (one.isPassed(health)) {
                mark(one.name()).passed = true;
            }
        }
    }

    void begun(FightTable table, String name) {
        for (AttackEntry entry : table.attacks()) {
            Past one = past(entry.name());
            one.others++;
            one.waited++;
        }
        Past own = past(name);
        own.others = 0;
        own.waited = 0;
        own.used = true;
        AttackEntry begun = table.attack(name);
        if (begun == null || !begun.isGuest()) {
            recent.add(name);
            if (recent.size() > REMEMBERED) {
                recent.removeFirst();
            }
        }
    }

    /**
     * What the phase or the number of players rules out isn't waiting. Otherwise all attacks of a
     * new phase would be due at once, and come in the order of the file.
     */
    void ruledOut(FightTable table, Choice.Situation now) {
        for (AttackEntry entry : table.attacks()) {
            if (entry.mustCome() > 0
                    && !(entry.inPhase(now.phase(), now.lastPhase())
                            && entry.forPlayers(now.players()))) {
                past(entry.name()).waited = 0;
            }
        }
    }

    /** While it fights and could act. */
    void tick() {
        fought();
        rest();
    }

    /** A tick of the fight in which it could act. */
    void fought() {
        phaseTicks++;
        for (Mark one : marks.values()) {
            one.wait = Math.max(0, one.wait - 1);
        }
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
        recent.clear();
        past.clear();
        marks.clear();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("fresh", fresh);
        tag.putInt("pause", pause);
        tag.putInt("opening", opening);
        tag.putInt("phase_ticks", phaseTicks);
        ListTag last = new ListTag();
        recent.forEach(name -> last.add(StringTag.valueOf(name)));
        tag.put("recent", last);
        CompoundTag attacks = new CompoundTag();
        past.forEach((name, one) -> {
            CompoundTag own = new CompoundTag();
            own.putInt("others", one.others);
            own.putInt("waited", one.waited);
            own.putBoolean("used", one.used);
            own.putInt("cooldown", one.cooldown);
            own.putInt("refused", one.refused);
            attacks.put(name, own);
        });
        tag.put("attacks", attacks);
        CompoundTag landmarks = new CompoundTag();
        marks.forEach((name, one) -> {
            CompoundTag own = new CompoundTag();
            own.putBoolean("passed", one.passed);
            own.putBoolean("came", one.came);
            own.putInt("wait", one.wait);
            landmarks.put(name, own);
        });
        tag.put("landmarks", landmarks);
        return tag;
    }

    void load(CompoundTag tag) {
        clear();
        fresh = !tag.contains("fresh") || tag.getBoolean("fresh");
        pause = tag.getInt("pause");
        opening = tag.getInt("opening");
        phaseTicks = tag.getInt("phase_ticks");
        tag.getList("recent", Tag.TAG_STRING).forEach(name -> recent.add(name.getAsString()));
        CompoundTag attacks = tag.getCompound("attacks");
        for (String name : attacks.getAllKeys()) {
            CompoundTag own = attacks.getCompound(name);
            Past one = past(name);
            one.others = own.getInt("others");
            one.waited = own.getInt("waited");
            one.used = own.getBoolean("used");
            one.cooldown = own.getInt("cooldown");
            one.refused = own.getInt("refused");
        }
        CompoundTag landmarks = tag.getCompound("landmarks");
        for (String name : landmarks.getAllKeys()) {
            CompoundTag own = landmarks.getCompound(name);
            Mark one = mark(name);
            one.passed = own.getBoolean("passed");
            one.came = own.getBoolean("came");
            one.wait = own.getInt("wait");
        }
    }
}
