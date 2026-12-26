package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.attack.FightRules;
import io.github.virtuouz.slop.bosses.attack.LandmarkCall;
import io.github.virtuouz.slop.bosses.attack.LandmarkCalls;
import io.github.virtuouz.slop.bosses.attack.Measure;
import io.github.virtuouz.slop.bosses.attack.Measures;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/** Attacks that only write down what happens to them. Their rules are given by each test. */
public final class TrialAttacks implements ModInitializer {
    static final ResourceLocation FIGHT = SlopBosses.id("trial");
    static final ResourceLocation MARK = SlopBosses.id("trial/mark");

    /** What a server's owner once set elsewhere. */
    static final JsonObject OLDER = new JsonObject();

    /** How often each boss measured something. */
    static final Map<UUID, Integer> COUNTED = new ConcurrentHashMap<>();

    static final Set<UUID> DOWN = ConcurrentHashMap.newKeySet();

    /** What happened, by boss, with the attack's own tick. */
    private static final Map<UUID, List<String>> LOG = new ConcurrentHashMap<>();

    /**
     * In ticks from its start.
     *
     * @param end 0 for one that never ends by itself
     */
    record Numbers(int hit, int free, int end, boolean refuses) {
        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("hit", Codec.intRange(0, 1000), 10)
                                                .forGetter(Numbers::hit),
                                        Settings.setting("free", Codec.intRange(0, 1000), 20)
                                                .forGetter(Numbers::free),
                                        Settings.setting("end", Codec.intRange(0, 1000), 20)
                                                .forGetter(Numbers::end),
                                        Settings.setting("refuses", Codec.BOOL, false)
                                                .forGetter(Numbers::refuses))
                                .apply(i, Numbers::new));
    }

    @Override
    public void onInitialize() {
        AttackKinds.register(new AttackKind<>(id("plain"), Numbers.CODEC, Trial::new));
        AttackKinds.register(
                new AttackKind<>(id("tough"), Numbers.CODEC, Trial::new)
                        .survives(Ending.WEAK, Ending.PHASE)
                        .steadfast());
        AttackKinds.register(
                new AttackKind<>(id("again"), Numbers.CODEC, Trial::new).resumes().limit(0));
        AttackKinds.register(new AttackKind<>(id("twice"), Numbers.CODEC, Trial::new).overlaps());
        // As another mod adds its own.
        Measures.register(
                new Measure<>(
                        MARK.withPath("trial/count"),
                        Codec.unit(Unit.INSTANCE),
                        (around, none) -> COUNTED.merge(around.boss().getUUID(), 1, Integer::sum)));
        LandmarkCalls.register(
                new LandmarkCall<>(
                        MARK.withPath("trial/note"),
                        Codec.unit(Unit.INSTANCE),
                        (attacks, none) -> {
                            log(attacks.boss()).add("called begins 0");
                            // It finds a way the second time.
                            return Collections.frequency(log(attacks.boss()), "called begins 0")
                                    > 1;
                        }));
        Downed.when(player -> DOWN.contains(player.getUUID()));
        FightFiles.carryOver(FIGHT, "an older config", OLDER::deepCopy);
        AttackKinds.register(new AttackKind<>(id("short"), Numbers.CODEC, Trial::new).limit(50));
    }

    private static ResourceLocation id(String name) {
        return FIGHT.withSuffix("/" + name);
    }

    /** These alone, whatever the files say. */
    static FightRules rules(String json) {
        return FightFiles.with(
                FIGHT, json.replace('\'', '"').replaceFirst("\\{", "{\"replace\": true, "));
    }

    /** Gives a boss these rules, and nobody else. */
    static Attacks give(Boss boss, String json) {
        boss.useAttacks(FIGHT);
        boss.attacks().setRules(rules(json));
        // Always the first of those that are possible.
        boss.attacks().setChance(most -> 0);
        return boss.attacks();
    }

    static List<String> log(Boss boss) {
        return LOG.computeIfAbsent(boss.getUUID(), any -> new ArrayList<>());
    }

    private static final class Trial extends Attack<Numbers> {
        private final String name;

        Trial(Start<Numbers> start) {
            super(start);
            name = start.entry().name();
        }

        private void note(String what) {
            log(boss).add(name + " " + what + " " + tick);
        }

        @Override
        protected boolean begin() {
            own(() -> note("undone"));
            if (settings.refuses()) {
                return false;
            }
            note("begins");
            own(() -> note("undone first"));
            show(MARK, boss.position(), 100, new CompoundTag());
            cue(settings.hit()).warned(5).mark(() -> note("warns")).hit(() -> note("hits"));
            at(settings.free(), this::letGo);
            if (settings.end() > 0) {
                at(settings.end(), this::finish);
            }
            return true;
        }

        @Override
        protected void save(CompoundTag tag) {
            tag.putInt("was", tick);
        }

        @Override
        protected boolean resume(CompoundTag tag) {
            note("goes on from " + tag.getInt("was") + ":");
            return begin();
        }

        @Override
        protected void ended(Ending ending) {
            note(ending.name());
        }
    }
}
