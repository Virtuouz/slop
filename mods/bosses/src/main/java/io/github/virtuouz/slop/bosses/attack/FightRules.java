package io.github.virtuouz.slop.bosses.attack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.world.Difficulty;

/**
 * A boss's whole file, read: a {@link FightTable} for each difficulty and phase.
 *
 * @param sources for each setting that a file gives, by its path, the layer it comes from and what
 *     it is there
 */
public record FightRules(
        Map<Difficulty, List<FightTable>> tables, Map<String, FightLayers.Source> sources) {
    /** What the boss's own numbers are listed under. */
    public static final String BOSS = "boss";

    /**
     * @param phase from 1. After the last one the file knows, that one goes on
     */
    public FightTable table(Difficulty difficulty, int phase) {
        List<FightTable> phases =
                tables.get(difficulty == Difficulty.PEACEFUL ? Difficulty.EASY : difficulty);
        return phases.get(Math.clamp(phase, 1, phases.size()) - 1);
    }

    public List<String> names() {
        return table(Difficulty.NORMAL, 1).attacks().stream().map(AttackEntry::name).toList();
    }

    /**
     * Each setting of an attack, or of the {@link #BOSS} itself, that a file gives, with where it
     * comes from.
     */
    public List<String> describe(String attack) {
        List<String> lines = new ArrayList<>();
        new TreeMap<>(sources)
                .forEach((path, source) -> {
                    if (("." + path + ".").contains(".attacks." + attack + ".")
                            || attack.equals(BOSS) && ("." + path).contains("." + BOSS + ".")) {
                        lines.add(path + " = " + source.value() + " (" + source.layer() + ")");
                    }
                });
        return lines;
    }
}
