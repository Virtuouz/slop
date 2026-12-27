package io.github.virtuouz.slop.bosses.follower;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.morwenna.NunBehavior;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

/**
 * The followers. To add one: a {@link FollowerKind} here, its settings in {@link FollowerConfig}
 * (and those of its boss's troop, if it is the boss's first), its name in the language file, and
 * its files. What it does is a {@link FollowerBehavior} named in the kind.
 */
public final class FollowerKinds {
    // The boss's placeholder, smaller, without what only a later stage shows.
    private static final Look SMALL =
            Look.of("placeholder")
                    .drawn(0.7F)
                    .stages(
                            Look.StageBones.from("growth_1_", 1),
                            Look.StageBones.from("growth_2_", 2));

    private static final List<FollowerKind> KINDS =
            List.of(
                    // Two for tests, one of each way to be defeated.
                    new FollowerKind(
                            "placeholder_guard",
                            "placeholder",
                            0.6F,
                            1.4F,
                            1.2F,
                            false,
                            FollowerKind.Defeat.DEAD,
                            20,
                            20,
                            8,
                            0.25,
                            Map.of("", SMALL),
                            List.of(new Vec3(2.5, 0, 0)),
                            false,
                            false,
                            false,
                            FollowerConfig::placeholderGuard,
                            Striker::new),
                    new FollowerKind(
                            "placeholder_shade",
                            "placeholder",
                            0.6F,
                            1.4F,
                            1.2F,
                            false,
                            FollowerKind.Defeat.AWAY,
                            20,
                            20,
                            8,
                            0.25,
                            Map.of("", SMALL),
                            List.of(new Vec3(-2.5, 0, 0)),
                            false,
                            false,
                            false,
                            FollowerConfig::placeholderShade,
                            Striker::new),
                    nun(
                            "nun_ember",
                            NunBehavior.Spell.EMBER,
                            new Vec3(3.2, 0, 0.8),
                            FollowerConfig::nunEmber),
                    nun(
                            "nun_chain",
                            NunBehavior.Spell.CHAIN,
                            new Vec3(-3.2, 0, 0.8),
                            FollowerConfig::nunChain),
                    nun(
                            "nun_veil",
                            NunBehavior.Spell.VEIL,
                            new Vec3(-0.8, 0, 3.4),
                            FollowerConfig::nunVeil));

    /**
     * One of Morwenna's kneeling nuns. They share a model and a texture, and each hides the parts
     * of the other two: those show only from a stage that a follower never has.
     */
    private static FollowerKind nun(
            String name,
            NunBehavior.Spell spell,
            Vec3 place,
            Function<FollowerConfig, FollowerSettings> numbers) {
        List<Look.StageBones> hidden = new ArrayList<>();
        for (NunBehavior.Spell other : NunBehavior.Spell.values()) {
            if (other != spell) {
                hidden.add(Look.StageBones.from(other.name().toLowerCase(Locale.ROOT) + "_", 1));
            }
        }
        return new FollowerKind(
                name,
                "morwenna",
                1.2F,
                1.6F,
                1.2F,
                true,
                FollowerKind.Defeat.DEAD,
                18,
                30,
                7,
                // She never walks.
                0,
                Map.of("", Look.of("morwenna_nun").stages(hidden.toArray(Look.StageBones[]::new))),
                List.of(place),
                true,
                true,
                true,
                numbers,
                () -> new NunBehavior(spell));
    }

    private static final Map<String, EntityType<Follower>> TYPES = new LinkedHashMap<>();
    private static final Map<EntityType<?>, FollowerKind> BY_TYPE = new LinkedHashMap<>();

    private FollowerKinds() {}

    public static void register() {
        for (FollowerKind kind : KINDS) {
            EntityType.Builder<Follower> builder =
                    EntityType.Builder.<Follower>of(Follower::new, MobCategory.MONSTER)
                            .sized(kind.width(), kind.height())
                            .eyeHeight(kind.eyeHeight())
                            // Its boss saves it.
                            .noSave()
                            .noSummon()
                            .clientTrackingRange(16)
                            .updateInterval(2);
            if (kind.fireImmune()) {
                builder.fireImmune();
            }
            EntityType<Follower> type =
                    Registry.register(
                            BuiltInRegistries.ENTITY_TYPE,
                            SlopBosses.id(kind.name()),
                            builder.build(kind.name()));
            TYPES.put(kind.name(), type);
            BY_TYPE.put(type, kind);
            FabricDefaultAttributeRegistry.register(type, Follower.attributes());
        }
    }

    public static List<FollowerKind> kinds() {
        return KINDS;
    }

    /** Those of this boss. */
    static List<FollowerKind> of(String boss) {
        return KINDS.stream().filter(kind -> kind.boss().equals(boss)).toList();
    }

    /** The type of the follower with this name, or null. */
    public static EntityType<Follower> type(String name) {
        return TYPES.get(name);
    }

    public static FollowerKind kind(EntityType<?> type) {
        return BY_TYPE.get(type);
    }
}
