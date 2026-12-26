package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Kinds of attack that do nothing, to read files and to choose with. */
final class Kinds {
    record Numbers(double damage, Inner inner) {
        record Inner(int rings) {}

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("damage", Codec.doubleRange(0, 100), 10.0)
                                                .forGetter(Numbers::damage),
                                        Settings.setting(
                                                        "inner",
                                                        RecordCodecBuilder.<Inner>create(j ->
                                                                j.group(
                                                                                Settings.setting(
                                                                                                "rings",
                                                                                                Codec
                                                                                                        .intRange(
                                                                                                                1,
                                                                                                                9),
                                                                                                3)
                                                                                        .forGetter(
                                                                                                Inner
                                                                                                        ::rings))
                                                                        .apply(j, Inner::new)),
                                                        new Inner(3))
                                                .forGetter(Numbers::inner))
                                .apply(i, Numbers::new));
    }

    static final Set<String> NAMES =
            Set.of("a", "b", "c", "d", "e", "hand", "free", "claw", "fire", "roar", "lead");

    /** In ticks, of the kind that is called so. */
    static final int LEAD = 30;

    private Kinds() {}

    static AttackKind<?> get(ResourceLocation id) {
        if (!id.getPath().startsWith("test/") || !NAMES.contains(id.getPath().substring(5))) {
            return null;
        }
        AttackKind<Numbers> kind =
                new AttackKind<Numbers>(
                                id,
                                Numbers.CODEC,
                                start -> {
                                    throw new AssertionError("Nothing is started here");
                                })
                        .checked(numbers -> numbers.damage() == 66 ? "66 is cursed" : null);
        if (id.getPath().equals("test/lead")) {
            kind.leadsIn(LEAD);
        }
        return id.getPath().equals("test/free") ? kind.reserves("left_hand") : kind;
    }

    static FightLayers.Stack read(int phases, FightLayers.Layer... layers) {
        return read(phases, null, layers);
    }

    /**
     * @param numbers of the boss itself, or null
     */
    static FightLayers.Stack read(int phases, Codec<?> numbers, FightLayers.Layer... layers) {
        FightReader reader =
                new FightReader(
                        ResourceLocation.fromNamespaceAndPath("slop_bosses", "test"),
                        phases,
                        Kinds::get,
                        numbers);
        return FightLayers.read(List.of(layers), reader);
    }

    static FightLayers.Layer layer(String name, String json) {
        return new FightLayers.Layer(name, JsonParser.parseString(json));
    }

    /** Of a file that has to be right. */
    static FightRules rules(int phases, String json) {
        FightLayers.Stack stack = read(phases, layer("test", json));
        if (!stack.mistakes().isEmpty()) {
            throw new AssertionError(stack.mistakes());
        }
        return stack.rules();
    }

    /** A situation to be changed by a test: phase 1, one player at 10 blocks, nothing going on. */
    static final class Now implements Choice.Situation {
        int phase = 1;
        int lastPhase = 3;
        int players = 1;
        double distance = 10;
        boolean busy;

        /** The attacks that are open for others, and since when. */
        final Map<String, Integer> open = new HashMap<>();

        final Set<String> unwanted = new HashSet<>();
        List<AttackEntry> running = List.of();
        Set<String> reserved = Set.of();

        /** By the name of the consideration. What isn't here can't be measured. */
        final Map<String, Double> measured = new HashMap<>();

        @Override
        public int phase() {
            return phase;
        }

        @Override
        public int lastPhase() {
            return lastPhase;
        }

        @Override
        public int players() {
            return players;
        }

        @Override
        public double distance() {
            return distance;
        }

        @Override
        public double measure(Consideration what) {
            return measured.getOrDefault(what.name(), Double.NaN);
        }

        @Override
        public boolean wants(AttackEntry attack) {
            return !unwanted.contains(attack.name());
        }

        @Override
        public List<AttackEntry> running() {
            return running;
        }

        @Override
        public Set<String> reserved() {
            return reserved;
        }

        @Override
        public int open(String host) {
            return open.getOrDefault(host, -1);
        }

        @Override
        public boolean busy() {
            return busy;
        }
    }
}
