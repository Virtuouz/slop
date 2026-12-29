package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.aveline.AvelineBehavior;
import io.github.virtuouz.slop.bosses.beast.BeastBehavior;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.giant.GiantBehavior;
import io.github.virtuouz.slop.bosses.lives.HoverBehavior;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaBehavior;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * The bosses. To add one: a {@link BossKind} here, a field in the config's numbers, its name in the
 * language file and in the tag {@code c:bosses}, a loot table, and its files. Its fight is a {@link
 * BossBehavior} named in the kind.
 */
public final class Bosses {
    // Made at four times her size, and drawn 1.27 times as large as she was made. Two of the
    // fight's four stages show the first body: she stands there in all her armor.
    private static final Look AVELINE =
            Look.of("aveline")
                    .drawn(0.3175F)
                    .stages(
                            Look.StageBones.until("s01_", 1),
                            Look.StageBones.until("s012_", 2),
                            new Look.StageBones("s2_", 2, 2),
                            Look.StageBones.from("s23_", 2),
                            Look.StageBones.from("s3_", 3))
                    .dying(3, 0)
                    .gaits(List.of(2.46, 3.09, 1.91, 3.12), List.of(4.71, 5.66, 4.61, 5.72));

    private static final Look ONDINE = Look.of("ondine").gaits(List.of(1.64), List.of());

    // As our world has worn him down. How he once was is only for the command.
    private static final Look BULA =
            new Look(
                    "bula_worn",
                    "bula_worn",
                    "bula",
                    false,
                    null,
                    2,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of());

    // The placeholder has a little of everything a model can ask for, to try it out.
    private static final Look PLACEHOLDER =
            Look.of("placeholder")
                    .stages(
                            Look.StageBones.from("growth_1_", 1),
                            Look.StageBones.from("growth_2_", 2),
                            Look.StageBones.until("clean_hair_", 1));

    /**
     * The sizes are those of the concepts. A model that turns out otherwise changes its line here.
     */
    private static final List<BossKind> KINDS =
            List.of(
                    new BossKind(
                                    "aveline",
                                    1,
                                    3.5F,
                                    3.25F,
                                    false,
                                    0,
                                    false,
                                    BossBarColor.RED,
                                    8,
                                    // In the last stage the banner stands this high over her.
                                    8.5F,
                                    // As she stands at first. AvelineBoxes takes them along.
                                    List.of(
                                            new PartSpec("head", 0, 2.68, 0, 0.5F, 0.92F),
                                            new PartSpec("torso", 0, 1.58, 0, 0.78F, 1.28F),
                                            new PartSpec("claw", 0, 1.58, 0, 0.78F, 1.28F)),
                                    Map.of("", AVELINE),
                                    1.5F,
                                    // Four ticks to blend and sixteen to kneel or stand.
                                    new WeakPose(List.of(), false, 20, 20, 2.8F),
                                    0,
                                    BossConfig.Numbers::aveline,
                                    AvelineBehavior::new)
                            // She ends kneeling: no puff covers her.
                            .withOwnDeath()
                            .withEgg(0x3c2c3c, 0xf08428),
                    new BossKind(
                                    "morwenna",
                                    2,
                                    6,
                                    5,
                                    false,
                                    0,
                                    true,
                                    BossBarColor.RED,
                                    10,
                                    9,
                                    List.of(new PartSpec("face", 0, 4.8, 0.4, 1.5F, 1.5F)),
                                    Map.of(
                                            "",
                                            Look.of("morwenna"),
                                            "bride",
                                            Look.of("morwenna_bride"),
                                            "refusal",
                                            Look.of("morwenna_refusal"),
                                            "hand",
                                            Look.of("morwenna_hand").textured("morwenna"),
                                            "pool",
                                            Look.of("morwenna_pool").textured("morwenna")),
                                    4,
                                    // Kneeling: her face down and forward, she herself lower.
                                    new WeakPose(
                                            List.of(new PartSpec("face", 0, 2.6, 0.65, 1.5F, 1.5F)),
                                            false,
                                            20,
                                            24,
                                            4.1F),
                                    0,
                                    BossConfig.Numbers::morwenna,
                                    MorwennaBehavior::new)
                            .withEgg(0x141018, 0xa01030),
                    // The beast of the eclipse that is left of her (#393). Only the command summons
                    // it: it has no egg, no gate and no bag.
                    new BossKind(
                                    "morwenna_beast",
                                    1.6F,
                                    4.5F,
                                    4.4F,
                                    false,
                                    0,
                                    true,
                                    BossBarColor.RED,
                                    14,
                                    10,
                                    // As she stands. Her attacks take the scythes along.
                                    List.of(
                                            new PartSpec("head", 0, 3.6, 0.5, 1.3F, 1.7F),
                                            new PartSpec("scythe_right", 1.7, 0.1, 1.9, 1.7F, 2.5F),
                                            new PartSpec("scythe_left", -2.3, 0.2, 1.5, 1.7F, 2.7F),
                                            new PartSpec("body", 0, 2.1, 0, 1.4F, 1.6F)),
                                    Map.of(
                                            "",
                                            Look.of("morwenna_beast")
                                                    .gaits(List.of(2.35), List.of(7.2))),
                                    2,
                                    // On one knee, her face low and ahead of her, the scythes flat
                                    // before it.
                                    new WeakPose(
                                            List.of(
                                                    new PartSpec("head", 0, 1.3, 1.8, 1.4F, 1.7F),
                                                    new PartSpec(
                                                            "scythe_right", 2.1, 0, 2.3, 2, 1.6F),
                                                    new PartSpec(
                                                            "scythe_left", -2.1, 0, 2.1, 2, 1.6F),
                                                    new PartSpec("body", 0, 0.9, 0.3, 1.4F, 1.6F)),
                                            false,
                                            16,
                                            20,
                                            2.5F),
                                    0,
                                    numbers -> BossConfig.MORWENNA_BEAST,
                                    BeastBehavior::new)
                            .withOwnDeath(),
                    new BossKind(
                                    "celophane",
                                    6,
                                    18,
                                    34,
                                    true,
                                    1.5F,
                                    true,
                                    BossBarColor.PURPLE,
                                    62,
                                    68,
                                    List.of(
                                            new PartSpec("torso", 0, 23, 0, 5, 6),
                                            new PartSpec("head", 0, 31.5, 1, 4.5F, 5.5F),
                                            new PartSpec("hand_right", 6.7, 17.8, 4.5, 3, 3),
                                            new PartSpec("hand_left", -7, 17.8, 2, 3, 3)),
                                    Map.of(
                                            "",
                                            Look.of("celophane"),
                                            "veil",
                                            Look.of("celophane_veil"),
                                            "cosmos",
                                            Look.of("celophane_cosmos"),
                                            "arm",
                                            Look.of("celophane_arm").textured("celophane"),
                                            "arm_veil",
                                            Look.of("celophane_veil_arm")
                                                    .textured("celophane_veil"),
                                            "arm_cosmos",
                                            Look.of("celophane_cosmos_arm")
                                                    .textured("celophane_cosmos")),
                                    5,
                                    // She bows onto her forearms, her face down where swords reach
                                    // it.
                                    new WeakPose(
                                                    List.of(
                                                            new PartSpec(
                                                                    "torso", 0, 0.5, 3.5, 5, 3),
                                                            new PartSpec(
                                                                    "head", 0, 1, 8.7, 4.5F, 5.5F),
                                                            new PartSpec(
                                                                    "hand_right", 6, 0, 8.2, 3, 3),
                                                            new PartSpec(
                                                                    "hand_left", -6, 0, 8.2, 3, 3)),
                                                    true,
                                                    50,
                                                    50)
                                            // Only her back and hips are still at her feet.
                                            .withHeight(4),
                                    100,
                                    BossConfig.Numbers::celophane,
                                    CelophaneFight::new)
                            .withEgg(0x2c1c5c, 0xdcc8f4)
                            // Beside the island, 16 times as large: a mesh of its own, not a look.
                            .withForms(
                                    Map.of(
                                            GiantBehavior.FORM,
                                            new BossForm(
                                                    "",
                                                    0.5F,
                                                    0.5F,
                                                    0.25F,
                                                    true,
                                                    1,
                                                    1,
                                                    List.of(),
                                                    WeakPose.NONE,
                                                    GiantBehavior::new))),
                    new BossKind(
                                    "ondine",
                                    1.2F,
                                    5.5F,
                                    5,
                                    false,
                                    0,
                                    false,
                                    BossBarColor.GREEN,
                                    12,
                                    9,
                                    // Her face, and the maw of her tail, which arches up past her
                                    // right
                                    // shoulder.
                                    List.of(
                                            new PartSpec("head", 0.1, 4, 0.1, 1.2F, 1.5F),
                                            new PartSpec("tail", 1.6, 5.6, 0.8, 1.8F, 1.8F)),
                                    Map.of("", ONDINE, "pale", ONDINE.textured("ondine_pale")),
                                    3,
                                    // On her knees her head comes down, and the maw lies beside
                                    // her.
                                    WeakPose.of(
                                                    new PartSpec("head", 0, 2.1, 0.8, 1.2F, 1.5F),
                                                    new PartSpec("tail", 3.4, 0, 0.6, 1.8F, 1.8F))
                                            .withHeight(3.7F),
                                    0,
                                    BossConfig.Numbers::ondine,
                                    BossBehavior::new)
                            .withEgg(0x6c4c6c, 0xb4cc3c),
                    new BossKind(
                                    "frater",
                                    0.9F,
                                    3.5F,
                                    3,
                                    false,
                                    0,
                                    false,
                                    BossBarColor.BLUE,
                                    6,
                                    5,
                                    List.of(),
                                    Map.of(
                                            "",
                                            Look.of("frater"),
                                            "brother",
                                            Frater.BROTHER,
                                            "mirror",
                                            Frater.MIRROR),
                                    2,
                                    WeakPose.NONE,
                                    0,
                                    BossConfig.Numbers::frater,
                                    Frater::new)
                            .withOwnDeath()
                            .withEgg(0x101014, 0x9ce4fc),
                    new BossKind(
                                    "bula",
                                    3,
                                    17,
                                    15.6F,
                                    false,
                                    0,
                                    true,
                                    BossBarColor.GREEN,
                                    22,
                                    22,
                                    // Where he hovers, only arrows reach them.
                                    List.of(
                                            new PartSpec("globe", 0, 7, 3, 2.4F, 2.4F),
                                            new PartSpec("torso", 0, 9.5, 0, 4, 5.5F),
                                            new PartSpec("head", 0, 14.8, 2.2, 3.2F, 3.8F),
                                            new PartSpec("seat", 0, 3, 1, 6, 4.5F),
                                            // His cloud, as broad as it looks.
                                            new PartSpec("cloud_right", 3.7, 0, 0.3, 7.2F, 2.5F),
                                            new PartSpec("cloud_left", -3.7, 0, 0.3, 7.2F, 2.5F),
                                            new PartSpec("foot_right", 4.2, 0.8, 4, 1.8F, 2.4F),
                                            new PartSpec("foot_left", -3.8, 0.8, 4.7, 1.8F, 2.4F),
                                            new PartSpec("hand_right", 4.4, 16, -1.2, 2, 3),
                                            new PartSpec("hand_left", -4.6, 14, 3, 2, 3)),
                                    Map.of("", BULA, "pristine", Look.of("bula").drawn(2)),
                                    0,
                                    // He sinks to the ground and bows: the globe, the feet, the
                                    // lap and a lower hand are within a sword's reach.
                                    new WeakPose(
                                                    List.of(
                                                            new PartSpec(
                                                                    "globe", 0, 0, -0.3, 2.5F,
                                                                    2.5F),
                                                            new PartSpec("torso", 0, 3, 1.5, 4, 4),
                                                            new PartSpec(
                                                                    "cloud_right",
                                                                    3.7,
                                                                    0,
                                                                    0.3,
                                                                    7.2F,
                                                                    1),
                                                            new PartSpec(
                                                                    "cloud_left",
                                                                    -3.7,
                                                                    0,
                                                                    0.3,
                                                                    7.2F,
                                                                    1),
                                                            new PartSpec(
                                                                    "head", 0, 4.3, 6, 3.2F, 4),
                                                            new PartSpec(
                                                                    "seat", 0, 0.4, -3.4, 5, 3),
                                                            new PartSpec(
                                                                    "foot_right",
                                                                    8.4,
                                                                    0,
                                                                    5.5,
                                                                    1.8F,
                                                                    2.4F),
                                                            new PartSpec(
                                                                    "foot_left",
                                                                    -7.5,
                                                                    0.3,
                                                                    5,
                                                                    1.8F,
                                                                    2.2F),
                                                            new PartSpec(
                                                                    "hand_right",
                                                                    1.4,
                                                                    0.1,
                                                                    1.6,
                                                                    2.2F,
                                                                    1.5F),
                                                            new PartSpec(
                                                                    "hand_left",
                                                                    -1.4,
                                                                    0.1,
                                                                    1.6,
                                                                    2.2F,
                                                                    1.5F)),
                                                    false,
                                                    50,
                                                    44)
                                            .withHeight(5),
                                    0,
                                    BossConfig.Numbers::bula,
                                    Bula::new)
                            .withOwnDeath()
                            .withEgg(0x1c1720, 0x2fa583),
                    // For tests, and for trying out what the bosses share.
                    // Its forms and the lives in boss_lives/trial.json are for the same.
                    new BossKind(
                                    "placeholder",
                                    0.9F,
                                    2,
                                    1.7F,
                                    false,
                                    0,
                                    false,
                                    BossBarColor.YELLOW,
                                    3,
                                    3,
                                    List.of(),
                                    Map.of(
                                            "",
                                            PLACEHOLDER,
                                            "mirror",
                                            Look.viewerSkin("placeholder_mirror"),
                                            "prop",
                                            Look.of("placeholder"),
                                            "grown",
                                            PLACEHOLDER.drawn(1.8F),
                                            "risen",
                                            Look.viewerSkin("placeholder_mirror").drawn(1.4F)),
                                    1,
                                    WeakPose.NONE,
                                    0,
                                    BossConfig.Numbers::placeholder,
                                    PlaceholderBehavior::new)
                            .withForms(
                                    Map.of(
                                            "grown",
                                            new BossForm(
                                                    "grown",
                                                    1.6F,
                                                    3.6F,
                                                    3.1F,
                                                    false,
                                                    5,
                                                    5,
                                                    List.of(
                                                            new PartSpec(
                                                                    "head", 0, 2.7, 0.3, 1, 1)),
                                                    WeakPose.NONE,
                                                    null),
                                            "risen",
                                            new BossForm(
                                                    "risen",
                                                    1.2F,
                                                    2.8F,
                                                    2.4F,
                                                    false,
                                                    4,
                                                    4,
                                                    List.of(
                                                            new PartSpec(
                                                                    "head", 0, 2.1, 0, 0.8F, 0.8F),
                                                            new PartSpec(
                                                                    "hand", -1, 1.2, 0.3, 0.6F,
                                                                    0.6F)),
                                                    WeakPose.NONE,
                                                    HoverBehavior::new))));

    private static final Map<String, EntityType<Boss>> TYPES = new LinkedHashMap<>();
    private static final Map<EntityType<?>, BossKind> BY_TYPE = new LinkedHashMap<>();
    private static EntityType<BossPart> part;
    private static EntityType<BossProp> prop;

    private Bosses() {}

    public static void register() {
        for (BossKind kind : KINDS) {
            EntityType.Builder<Boss> builder =
                    EntityType.Builder.<Boss>of(Boss::new, MobCategory.MONSTER)
                            .sized(kind.width(), kind.height())
                            .eyeHeight(kind.eyeHeight())
                            // In chunks. The server's view distance still limits it.
                            .clientTrackingRange(16)
                            .updateInterval(2);
            if (kind.fireImmune()) {
                builder.fireImmune();
            }
            EntityType<Boss> type =
                    Registry.register(
                            BuiltInRegistries.ENTITY_TYPE,
                            SlopBosses.id(kind.name()),
                            builder.build(kind.name()));
            TYPES.put(kind.name(), type);
            BY_TYPE.put(type, kind);
            FabricDefaultAttributeRegistry.register(type, Boss.attributes());
        }
        part =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("part"),
                        EntityType.Builder.<BossPart>of(BossPart::new, MobCategory.MISC)
                                .sized(1, 1)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(16)
                                .updateInterval(1)
                                .build("part"));
        prop =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("prop"),
                        EntityType.Builder.<BossProp>of(BossProp::new, MobCategory.MISC)
                                .sized(0.5F, 0.5F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(16)
                                .updateInterval(1)
                                .build("prop"));
    }

    public static List<BossKind> kinds() {
        return KINDS;
    }

    /** The type of the boss with this name, or null. */
    public static EntityType<Boss> type(String name) {
        return TYPES.get(name);
    }

    public static BossKind kind(EntityType<?> type) {
        return BY_TYPE.get(type);
    }

    /** The kind with this name, or null. */
    public static BossKind kind(String name) {
        return kind(TYPES.get(name));
    }

    public static EntityType<BossProp> propType() {
        return prop;
    }

    public static EntityType<BossPart> partType() {
        return part;
    }
}
