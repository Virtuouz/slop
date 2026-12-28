package io.github.virtuouz.slop.mobaffixes.keyword;

import io.github.virtuouz.slop.mobaffixes.behavior.Abilities;
import io.github.virtuouz.slop.mobaffixes.config.Pick;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Kind;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Trait;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Every keyword and its default numbers. IDs are saved on mobs, so don't rename them. */
public final class Keywords {
    private static final Map<String, Keyword> ALL = new LinkedHashMap<>();

    // Universal prefixes
    public static final Keyword ARMORED =
            prefix("armored", "Armored")
                    .traits(Trait.ONLY_FIXED_STATS)
                    .value("armor", 8)
                    .value("toughness", 4)
                    .add();
    public static final Keyword SWIFT =
            prefix("swift", "Swift")
                    // These don't move by the speed attribute.
                    .notFor("shulker", "ghast", "phantom", "vex")
                    .value("speed_bonus", 0.25)
                    .add();
    public static final Keyword BRUTAL =
            prefix("brutal", "Brutal")
                    .traits(Trait.ONLY_FIXED_STATS)
                    .value("damage_bonus", 0.3)
                    .add();
    public static final Keyword STALWART =
            prefix("stalwart", "Stalwart")
                    .value("health_bonus", 0.5)
                    .value("knockback_resistance", 0.5)
                    .add();
    public static final Keyword VENOMOUS = prefix("venomous", "Venomous").effect(5, 1).add();
    public static final Keyword MOLTEN =
            prefix("molten", "Molten").value("ignite_seconds", 4).add();
    public static final Keyword FROSTBOUND = prefix("frostbound", "Frostbound").effect(4, 2).add();
    public static final Keyword PHANTOM =
            prefix("phantom", "Phantom")
                    .value("invisible_seconds", 3)
                    .value("interval_seconds", 15)
                    .add();
    public static final Keyword REGENERATING =
            prefix("regenerating", "Regenerating")
                    .value("heal", 1)
                    .value("interval_seconds", 2)
                    .add();
    public static final Keyword CORROSIVE =
            prefix("corrosive", "Corrosive")
                    .value("durability_damage", 4)
                    .value("player_cooldown_seconds", 2)
                    .add();

    // Universal suffixes
    public static final Keyword LEECH =
            suffix("leech", "the Leech")
                    .effect(6, 2)
                    .value("regeneration_seconds", 4)
                    .value("regeneration_level", 1)
                    .add();
    public static final Keyword BLINKING =
            suffix("blinking", "Blinking")
                    .notFor("enderman")
                    .value("chance", 0.3)
                    .value("range", 8)
                    .value("cooldown_seconds", 5)
                    .add();
    public static final Keyword STORM =
            suffix("storm", "the Storm")
                    .value("interval_seconds", 12)
                    .value("warning_seconds", 1.5)
                    .value("damage", 5)
                    .add();
    public static final Keyword DETONATION =
            suffix("detonation", "Detonation")
                    .notFor("creeper")
                    .traits(Trait.ON_DEATH)
                    .value("delay_seconds", 1.5)
                    .value("power", 2)
                    .add();
    public static final Keyword PACK =
            suffix("pack", "the Pack")
                    .value("range", 10)
                    .value("speed_level", 1)
                    .value("strength_level", 1)
                    .add();
    public static final Keyword ENFEEBLING = suffix("enfeebling", "Enfeebling").effect(6, 1).add();
    public static final Keyword LEVITATION =
            suffix("levitation", "Levitation").effect(2, 1).value("cooldown_seconds", 8).add();
    public static final Keyword WITHERING = suffix("withering", "Withering").effect(5, 1).add();
    public static final Keyword VENGEANCE =
            suffix("vengeance", "Vengeance")
                    .traits(Trait.ONLY_FIXED_STATS)
                    .value("strength_level", 2)
                    .value("below_health", 0.35)
                    .add();
    public static final Keyword FORTUNE =
            suffix("fortune", "Fortune")
                    .traits(Trait.ON_DEATH)
                    .value("extra_loot_rolls", 1)
                    .value("bonus_xp_multiplier", 2)
                    .add();
    public static final Keyword RUIN =
            suffix("ruin", "Ruin")
                    .value("durability_damage", 6)
                    .value("player_cooldown_seconds", 2)
                    .add();

    // Mob-specific
    public static final Keyword ROTTING =
            prefix("rotting", "Rotting").only("zombie").effect(6, 1).add();
    public static final Keyword HORDE =
            suffix("horde", "the Horde").only("zombie").summons(2, 20).value("max", 6).add();
    public static final Keyword HEXED =
            prefix("hexed", "Hexed").only("skeleton").effect(6, 1).add();
    public static final Keyword FROST =
            suffix("frost", "Frost").only("skeleton").effect(4, 2).add();
    public static final Keyword UNSTABLE =
            prefix("unstable", "Unstable").only("creeper").value("fuse_reduction", 0.4).add();
    public static final Keyword MIASMA =
            suffix("miasma", "Miasma")
                    .only("creeper")
                    .traits(Trait.ON_DEATH)
                    .value("cloud_seconds", 8)
                    .value("level", 1)
                    .value("radius", 3)
                    .add();
    public static final Keyword BROODMOTHER =
            prefix("broodmother", "Broodmother")
                    .only("spider")
                    .summons(2, 20)
                    .value("max", 6)
                    .add();
    public static final Keyword WEBS =
            suffix("webs", "Webs")
                    .only("spider")
                    .value("web_seconds", 5)
                    .value("cooldown_seconds", 10)
                    .add();
    public static final Keyword WARPED =
            prefix("warped", "Warped").only("enderman").value("range", 6).add();
    public static final Keyword DREAD =
            suffix("dread", "Dread").only("enderman").effect(5, 1).add();
    public static final Keyword PLAGUED =
            prefix("plagued", "Plagued").only("witch").value("range", 4).value("level", 1).add();
    public static final Keyword COVEN =
            suffix("coven", "the Coven")
                    .only("witch")
                    .value("heal", 4)
                    .value("interval_seconds", 8)
                    .value("range", 10)
                    .add();
    public static final Keyword ACIDIC =
            prefix("acidic", "Acidic").only("slime", "magma_cube").effect(5, 1).add();
    public static final Keyword OOZE =
            suffix("ooze", "Ooze").only("slime", "magma_cube").effect(4, 2).add();
    public static final Keyword WHITEFLAME =
            prefix("whiteflame", "Whiteflame").only("blaze").effect(6, 1).add();
    public static final Keyword SMOKE = suffix("smoke", "Smoke").only("blaze").effect(3, 1).add();
    public static final Keyword GILDED =
            prefix("gilded", "Gilded")
                    .only("piglin")
                    .value("armor", 8)
                    .value("gold_ingots_min", 1)
                    .value("gold_ingots_max", 3)
                    .add();
    public static final Keyword WARBAND =
            suffix("warband", "the Warband")
                    .only("piglin")
                    .value("range", 10)
                    .value("strength_level", 1)
                    .add();
    public static final Keyword UMBRAL =
            prefix("umbral", "Umbral").only("phantom").effect(4, 1).add();
    public static final Keyword TALONS =
            suffix("talons", "Talons").only("phantom").effect(1, 2).add();
    public static final Keyword HEXBOUND =
            prefix("hexbound", "Hexbound").only("evoker").value("range", 6).value("level", 1).add();
    public static final Keyword LEGION =
            suffix("legion", "the Legion").only("evoker").summons(2, 30).value("max", 4).add();

    // Miniboss prefixes
    public static final Keyword ANCIENT =
            minibossPrefix("ancient", "Ancient")
                    .value("knockback_resistance", 0.8)
                    .value("resistance_level", 1)
                    .add();
    public static final Keyword INFERNAL =
            minibossPrefix("infernal", "Infernal")
                    .value("range", 4)
                    .value("ignite_seconds", 3)
                    .add();
    public static final Keyword ABYSSAL =
            minibossPrefix("abyssal", "Abyssal")
                    .value("range", 6)
                    .value("blindness_seconds", 3)
                    .value("interval_seconds", 15)
                    .add();
    public static final Keyword TITANIC =
            minibossPrefix("titanic", "Titanic").value("launch_strength", 0.8).add();
    public static final Keyword ASCENDED =
            minibossPrefix("ascended", "Ascended")
                    .value("speed_bonus", 0.3)
                    .value("jump_boost_level", 2)
                    .value("leap_min_distance", 6)
                    .value("leap_max_distance", 16)
                    .value("leap_cooldown_seconds", 6)
                    .add();

    // Miniboss suffixes
    public static final Keyword UNDYING =
            ending("undying", "the Undying").value("revive_health", 0.5).add();
    public static final Keyword WARLORD =
            ending("warlord", "the Warlord").summons(3, 30).value("max", 6).add();
    public static final Keyword DEVOURER =
            ending("devourer", "the Devourer").value("heal", 0.1).add();
    public static final Keyword SHIELDBREAKER =
            ending("shieldbreaker", "the Shieldbreaker")
                    .value("shield_disabled_seconds", 5)
                    .value("weakness_seconds", 5)
                    .value("weakness_level", 1)
                    .add();
    public static final Keyword STORMCALLER =
            ending("stormcaller", "the Stormcaller")
                    .value("strikes", 3)
                    .value("interval_seconds", 15)
                    .value("warning_seconds", 1.5)
                    .value("damage", 5)
                    .add();

    // Miniboss titles
    public static final Keyword GRAVELORD =
            ending("gravelord", "the Charnel Titan")
                    .only("zombie")
                    .traits(Trait.SUMMONS)
                    .moves()
                    .value("cleave_windup_seconds", 1.1)
                    .value("cleave_cooldown_seconds", 1.5)
                    .picks("cleave", Pick.MAIN)
                    .value("cleave_reach", 1.5)
                    .value("cleave_damage", 1)
                    // The longer swings cost 12 to 15 ticks. These keep the old damage per second
                    // against Protection IV netherite, including armour penetration.
                    .value("cleave_netherite_multiplier", 1.18588)
                    .value("cleave_nether_star_multiplier", 1.17186)
                    .value("enraged_cleave_netherite_multiplier", 1.20137)
                    .value("enraged_cleave_nether_star_multiplier", 1.18614)
                    .value("unburdened_cleave_netherite_multiplier", 1.16667)
                    .value("unburdened_cleave_nether_star_multiplier", 1.15413)
                    .value("unburdened_enraged_cleave_netherite_multiplier", 1.21244)
                    .value("unburdened_enraged_cleave_nether_star_multiplier", 1.19634)
                    .value("enraged_cleave_windup_seconds", 0.8)
                    .value("enraged_cleave_cooldown_seconds", 0.8)
                    .value("raise_dead_windup_seconds", 2)
                    .value("raise_dead_cooldown_seconds", 30)
                    .picks("raise_dead", Pick.ALL)
                    .value("raise_dead_range", 24)
                    .value("raise_dead_count", 4)
                    .value("raise_dead_max", 8)
                    .value("grave_seconds", 20)
                    .value("grave_max", 8)
                    .value("seal_seconds", 1)
                    .value("seal_radius", 0.9)
                    .value("grasping_dead_windup_seconds", 1.5)
                    .value("grasping_dead_cooldown_seconds", 14)
                    .value("grasping_dead_range", 24)
                    .value("grasping_dead_radius", 2)
                    .value("grasping_dead_enraged_radius", 2.6)
                    .value("grasping_dead_damage", 10)
                    .value("grasping_dead_hold_seconds", 2)
                    .value("grasping_dead_slow_level", 5)
                    .value("chain_drag_windup_seconds", 1.5)
                    .value("chain_drag_cooldown_seconds", 9)
                    .picks("chain_drag", Pick.FARTHEST)
                    .value("chain_drag_min_range", 5)
                    .value("chain_drag_range", 16)
                    .value("chain_drag_width", 1)
                    .value("chain_drag_damage", 8)
                    .value("chain_drag_pull_speed", 0.9)
                    .value("chain_drag_pull_seconds", 0.8)
                    .value("gravestone_damage", 0.3)
                    .value("gravestone_arc_degrees", 140)
                    .value("knockback_resistance", 0.8)
                    .value("vulnerable_after_moves", 3)
                    .value("vulnerable_enraged_after_moves", 3)
                    .value("vulnerable_seconds", 8)
                    .value("vulnerable_damage_multiplier", 1)
                    .value("unburdened_max_seconds", 14)
                    .value("combat_vulnerable_seconds", 5)
                    .value("combat_unburdened_max_seconds", 11)
                    .value("unburdened_turn_seconds", 4)
                    .value("unburdened_back_multiplier", 3)
                    .value("unburdened_cleave_speed", 1.25)
                    .value("unburdened_fall_windup_seconds", 1.25)
                    .value("unburdened_fall_damage", 4)
                    .value("unburdened_fall_radius", 2)
                    .value("unburdened_return_speed", 1.2)
                    .value("unburdened_give_up_seconds", 3)
                    .value("unburdened_lift_seconds", 1.5)
                    .value("unburdened_lift_delay_seconds", 0.5)
                    .add();
    public static final Keyword BONE_SOVEREIGN =
            ending("bone_sovereign", "the Marrow King")
                    .only("skeleton")
                    .traits(Trait.SUMMONS)
                    .moves()
                    .value("sight_range", 32)
                    .value("ward_projectile_multiplier", 0)
                    .value("guard_leash", 6)
                    .value("vulnerable_seconds", 8)
                    .value("vulnerable_damage_multiplier", 2)
                    .value("unstrung_collapse_seconds", 1)
                    .value("unstrung_height", 0.29)
                    .value("unstrung_speed", 0.42)
                    .value("unstrung_leash", 14)
                    .value("unstrung_run_seconds", 1.6)
                    .value("unstrung_rest_seconds", 0.8)
                    .value("unstrung_crack_percent", 5)
                    .value("unstrung_rebuild_seconds", 1.5)
                    .value("unstrung_cracked_rebuild_seconds", 4)
                    .value("aimed_arrow_windup_seconds", 1)
                    .value("aimed_arrow_cooldown_seconds", 2)
                    .picks("aimed_arrow", Pick.OTHER)
                    .value("aimed_arrow_range", 32)
                    .value("aimed_arrow_damage", 7)
                    .value("aimed_arrow_speed", 2.4)
                    .value("aimed_arrow_enraged_count", 3)
                    .value("aimed_arrow_spread_degrees", 12)
                    .value("royal_guard_windup_seconds", 2)
                    .value("royal_guard_cooldown_seconds", 30)
                    .picks("royal_guard", Pick.ALL)
                    .value("royal_guard_count", 3)
                    .value("royal_guard_max", 6)
                    .value("arrow_rain_windup_seconds", 1.5)
                    .value("arrow_rain_cooldown_seconds", 14)
                    .picks("arrow_rain", Pick.CLUSTER)
                    .value("arrow_rain_min_range", 6)
                    .value("arrow_rain_range", 32)
                    .value("arrow_rain_radius", 3.5)
                    .value("arrow_rain_damage", 4.5)
                    .value("arrow_rain_waves", 3)
                    .value("soul_lance_windup_seconds", 1.5)
                    .value("soul_lance_cooldown_seconds", 9)
                    .picks("soul_lance", Pick.FARTHEST)
                    .value("soul_lance_min_range", 6)
                    .value("soul_lance_range", 32)
                    .value("soul_lance_lock_seconds", 0.5)
                    .value("soul_lance_damage", 14)
                    .value("soul_lance_width", 0.4)
                    .value("soul_lance_slow_seconds", 3)
                    .value("soul_lance_slow_level", 2)
                    .value("bone_prison_windup_seconds", 1.5)
                    .value("bone_prison_cooldown_seconds", 10)
                    .picks("bone_prison", Pick.MAIN)
                    .value("bone_prison_trigger_range", 5)
                    .value("bone_prison_radius", 3)
                    .value("bone_prison_gap_degrees", 80)
                    .value("bone_prison_enraged_gap_degrees", 55)
                    .value("bone_prison_damage", 8)
                    .value("bone_prison_collapse_damage", 10)
                    .value("bone_prison_seconds", 2.5)
                    .value("bone_prison_slow_level", 2)
                    .value("bone_prison_step_back", 7)
                    .add();
    public static final Keyword WALKING_CATACLYSM =
            ending("walking_cataclysm", "the Bloodfire Behemoth")
                    .only("creeper")
                    .moves()
                    .value("headbutt_windup_seconds", 0.5)
                    .value("headbutt_cooldown_seconds", 1.5)
                    .picks("headbutt", Pick.MAIN)
                    .value("headbutt_reach", 1)
                    .value("headbutt_damage", 1)
                    // The longer gaps between hits cost 19 and 27 ticks. Keep the old damage
                    // per second against Protection IV netherite, including armour penetration.
                    .value("headbutt_netherite_multiplier", 1.2863)
                    .value("headbutt_nether_star_multiplier", 1.36275)
                    .value("cataclysm_windup_seconds", 2)
                    .value("cataclysm_cooldown_seconds", 25)
                    .value("cataclysm_range", 5)
                    .value("cataclysm_power", 6)
                    .value("pulse_windup_seconds", 1.5)
                    .value("pulse_power", 3)
                    .value("pulse_damage", 0.35)
                    .value("vulnerable_seconds", 7)
                    .value("vulnerable_damage_multiplier", 1.5)
                    .value("heat", 5)
                    .value("smoulder_seconds", 8)
                    .value("burnt_out_snuff_radius", 5)
                    .value("burnt_out_snuff_max_radius", 8)
                    .value("burnt_out_grace_seconds", 3)
                    .value("burnout_crawl_speed", 0.6)
                    .value("burnout_search_range", 16)
                    .value("burnout_search_max_range", 24)
                    .value("burnout_guard_radius", 4)
                    .value("burnout_search_seconds", 0.5)
                    .value("burnout_nether_star_search_seconds", 1)
                    .value("burnout_relight_radius", 3)
                    .value("burnout_relight_warning_seconds", 1.25)
                    .value("burnout_relight_damage", 4)
                    .value("burnout_douse_seconds", 2)
                    .value("burnout_douse_limit", 2)
                    .value("lunge_windup_seconds", 1.5)
                    .value("lunge_cooldown_seconds", 10)
                    .picks("lunge", Pick.FARTHEST)
                    .value("lunge_min_range", 5)
                    .value("lunge_max_range", 12)
                    .value("lunge_damage", 1)
                    .value("lunge_fire_seconds", 3)
                    .value("magma_breath_windup_seconds", 1.5)
                    .value("magma_breath_cooldown_seconds", 14)
                    .picks("magma_breath", Pick.MAIN)
                    .value("magma_breath_range", 6)
                    .value("magma_breath_angle_degrees", 70)
                    .value("magma_breath_seconds", 2)
                    .value("magma_breath_damage", 4)
                    .value("magma_breath_fire_seconds", 3)
                    .value("ember_spit_windup_seconds", 1)
                    .value("ember_spit_cooldown_seconds", 11)
                    .picks("ember_spit", Pick.ALL)
                    .value("ember_spit_min_range", 4)
                    .value("ember_spit_range", 14)
                    .value("ember_spit_count", 3)
                    .value("ember_spit_spread", 3.5)
                    .value("ember_spit_flight_seconds", 1.2)
                    .value("ember_spit_damage", 6)
                    .value("ember_spit_zone_radius", 1.7)
                    .value("ember_spit_zone_seconds", 8)
                    .value("ember_spit_zone_damage", 2)
                    .value("ember_spit_fire_seconds", 2)
                    .value("fissure_windup_seconds", 1.5)
                    .value("fissure_cooldown_seconds", 13)
                    .picks("fissure", Pick.CLUSTER)
                    .value("fissure_min_range", 3)
                    .value("fissure_range", 12)
                    .value("fissure_radius", 1.1)
                    .value("fissure_damage", 11)
                    .value("fissure_lift", 0.7)
                    .value("fissure_enraged_cracks", 3)
                    .value("fissure_fork_degrees", 30)
                    .add();
    public static final Keyword SILK_TYRANT =
            ending("silk_tyrant", "the Crimson Matriarch")
                    .only("spider")
                    .moves()
                    .value("vulnerable_seconds", 6)
                    .value("vulnerable_damage_multiplier", 2)
                    .value("cocoon_spin_seconds", 1.5)
                    .value("cocoon_back_blocks", 4)
                    .value("cocoon_heal_percent", 1.5)
                    .value("cocoon_break_percent", 4)
                    .value("cocoon_heal_cap_percent", 15)
                    .value("cocoon_hit_pause_seconds", 1)
                    .value("cocoon_fire_hit_factor", 2)
                    .value("cocoon_stun_seconds", 3)
                    .value("cocoon_stun_damage_multiplier", 1.75)
                    .value("cocoon_burst_webs", 6)
                    .value("cocoon_burst_radius", 4)
                    .value("cocoon_web_seconds", 5)
                    .value("prey_damage_multiplier", 1.6)
                    .value("prey_range", 24)
                    .value("slash_windup_seconds", 0.9)
                    .value("slash_maw_windup_seconds", 1.1)
                    .value("slash_cooldown_seconds", 1.2)
                    .picks("slash", Pick.MAIN)
                    .value("slash_reach", 1.2)
                    .value("slash_damage", 0.89)
                    .value("slash_maw_damage", 0.96)
                    .value("slash_maw_prey_damage_multiplier", 1.2)
                    .value("web_pounce_windup_seconds", 1.5)
                    .value("web_pounce_cooldown_seconds", 14)
                    .picks("web_pounce", Pick.FARTHEST)
                    .value("web_pounce_enraged_cooldown_seconds", 8)
                    .value("web_pounce_min_range", 4)
                    .value("web_pounce_max_range", 12)
                    .value("web_pounce_radius", 2.5)
                    .value("web_pounce_damage", 10.9)
                    .value("web_pounce_webs", 5)
                    .value("web_pounce_web_seconds", 5)
                    .value("silk_spit_windup_seconds", 1)
                    .value("silk_spit_cooldown_seconds", 8)
                    .picks("silk_spit", Pick.OTHER)
                    .value("silk_spit_min_range", 4)
                    .value("silk_spit_range", 20)
                    .value("silk_spit_speed", 1.1)
                    .value("silk_spit_damage", 7.8)
                    .value("silk_spit_slow_seconds", 4)
                    .value("silk_spit_slow_level", 3)
                    .value("silk_lash_windup_seconds", 1.5)
                    .value("silk_lash_cooldown_seconds", 11)
                    .picks("silk_lash", Pick.MARKED)
                    .value("silk_lash_min_range", 0)
                    .value("silk_lash_range", 10)
                    .value("silk_lash_seconds", 1.5)
                    .value("silk_lash_sweep_degrees", 120)
                    .value("silk_lash_damage", 7.4)
                    .value("silk_lash_jump_height", 0.6)
                    .value("ambush_windup_seconds", 1.4)
                    .value("ambush_cooldown_seconds", 22)
                    .picks("ambush", Pick.FARTHEST)
                    .value("ambush_range", 20)
                    .value("ambush_hidden_seconds", 1.5)
                    .value("ambush_enraged_hidden_seconds", 0.75)
                    .value("ambush_drop_windup_seconds", 1.5)
                    .value("ambush_drop_lock_seconds", 0.6)
                    .value("ambush_drop_radius", 2.5)
                    .value("ambush_drop_damage", 12)
                    .add();
    public static final Keyword VOID_HERALD =
            ending("void_herald", "the Rift Colossus")
                    .only("enderman")
                    .moves()
                    // Sightless: how far it hears running and fighting, and walking.
                    .value("vulnerable_seconds", 9)
                    .value("sightless_loud_range", 16)
                    .value("sightless_quiet_range", 5)
                    .value("sightless_speed", 1.2)
                    .value("sightless_swipe_windup", 1.1)
                    .value("swipe_windup_seconds", 0.5)
                    .value("swipe_cooldown_seconds", 1.5)
                    .picks("swipe", Pick.MAIN)
                    .value("swipe_reach", 2)
                    .value("swipe_arc_degrees", 120)
                    .value("swipe_damage", 1)
                    // Their longer blows come after 58 and 71 ticks instead of 43. This keeps the
                    // damage per second through Protection IV netherite as it was.
                    .value("swipe_netherite_multiplier", 1.21)
                    .value("swipe_nether_star_multiplier", 1.3435)
                    .value("veil_windup_seconds", 1.5)
                    .value("veil_cooldown_seconds", 12)
                    .picks("veil", Pick.OTHER)
                    .value("veil_range", 24)
                    .value("veil_radius", 1.8)
                    .value("veil_damage", 1)
                    .value("veil_blindness_seconds", 3)
                    .value("veil_feint_seconds", 0.9)
                    .value("void_pull_windup_seconds", 1.5)
                    .value("void_pull_cooldown_seconds", 14)
                    .picks("void_pull", Pick.ALL)
                    .value("void_pull_range", 20)
                    .value("void_pull_offset", 4)
                    .value("void_pull_radius", 2.5)
                    .value("void_pull_reach", 8)
                    .value("void_pull_seconds", 3)
                    .value("void_pull_strength", 0.25)
                    .value("void_pull_interval_seconds", 0.2)
                    .value("void_pull_damage", 12)
                    .value("void_gaze_windup_seconds", 1.5)
                    .value("void_gaze_cooldown_seconds", 15)
                    .picks("void_gaze", Pick.ALL)
                    .value("void_gaze_range", 20)
                    .value("void_gaze_seconds", 2)
                    .value("void_gaze_look_degrees", 30)
                    .value("void_gaze_damage", 4.5)
                    .value("void_gaze_darkness_seconds", 2)
                    .value("rift_orbs_windup_seconds", 1)
                    .value("rift_orbs_cooldown_seconds", 11)
                    .picks("rift_orbs", Pick.ALL)
                    .value("rift_orbs_min_range", 5)
                    .value("rift_orbs_range", 24)
                    .value("rift_orbs_count", 3)
                    .value("rift_orbs_enraged_count", 5)
                    .value("rift_orbs_interval_seconds", 0.6)
                    .value("rift_orbs_speed", 0.22)
                    .value("rift_orbs_turn_degrees", 5)
                    .value("rift_orbs_seconds", 10)
                    .value("rift_orbs_damage", 6)
                    .value("rift_orbs_levitation_seconds", 1)
                    .add();
    public static final Keyword HEXMOTHER =
            ending("hexmother", "the Blight Matron")
                    .only("witch")
                    .moves()
                    .value("curse_max", 5)
                    .value("curse_mark_seconds", 8)
                    .value("curse_damage_per_mark", 0.15)
                    .value("curse_heal_per_mark", 0.1)
                    .value("curse_heal_cap_percent", 10)
                    .value("curse_heal_range", 20)
                    .value("potion_bolt_windup_seconds", 1)
                    .value("potion_bolt_cooldown_seconds", 2.5)
                    .picks("potion_bolt", Pick.MAIN)
                    .value("potion_bolt_range", 16)
                    .value("potion_bolt_radius", 1.8)
                    .value("potion_bolt_damage", 7)
                    .value("potion_bolt_poison_seconds", 3)
                    .value("triple_hex_windup_seconds", 2)
                    .value("triple_hex_cooldown_seconds", 18)
                    .picks("triple_hex", Pick.ALL)
                    .value("triple_hex_range", 20)
                    .value("triple_hex_radius", 4)
                    .value("triple_hex_damage", 8)
                    .value("triple_hex_effect_seconds", 6)
                    .value("smoke_step_windup_seconds", 0.5)
                    .value("smoke_step_cooldown_seconds", 9)
                    .value("smoke_step_range", 5)
                    .value("smoke_step_distance", 10)
                    .value("smoke_step_radius", 2.5)
                    .value("smoke_step_seconds", 3)
                    .value("smoke_step_damage", 2)
                    .value("smoke_step_blindness_seconds", 1.5)
                    .value("lantern_ray_windup_seconds", 1.5)
                    .value("lantern_ray_cooldown_seconds", 16)
                    .picks("lantern_ray", Pick.MARKED)
                    .value("lantern_ray_range", 14)
                    .value("lantern_ray_seconds", 4)
                    .value("lantern_ray_interval_seconds", 1)
                    .value("lantern_ray_damage", 4)
                    .value("lantern_ray_heal_share", 0.5)
                    .value("crow_swarm_windup_seconds", 1)
                    .value("crow_swarm_cooldown_seconds", 13)
                    .picks("crow_swarm", Pick.OTHER)
                    .value("crow_swarm_range", 22)
                    .value("crow_swarm_count", 5)
                    .value("crow_swarm_enraged_count", 7)
                    .value("crow_swarm_circle_seconds", 0.6)
                    .value("crow_swarm_interval_seconds", 0.9)
                    .value("crow_swarm_speed", 0.6)
                    .value("crow_swarm_damage", 4)
                    .value("vulnerable_seconds", 7)
                    .value("vulnerable_damage_multiplier", 1.25)
                    .value("reckoning_range", 24)
                    .value("reckoning_per_curse", 0.15)
                    .value("reckoning_max_multiplier", 2.5)
                    .value("reckoning_step_seconds", 2)
                    .value("reckoning_step_range", 6)
                    .value("reckoning_breath_seconds", 0.8)
                    .value("reckoning_relight_seconds", 1.5)
                    .value("reckoning_health_step", 0.05)
                    .value("reckoning_cloud_radius", 2.5)
                    .value("reckoning_cloud_seconds", 3)
                    .value("reckoning_cloud_damage", 2)
                    .add();
    public static final Keyword ARCHSUMMONER =
            ending("archsummoner", "the Crimson Pontiff")
                    .only("evoker")
                    .traits(Trait.SUMMONS)
                    .moves()
                    .value("approach_range", 10)
                    .value("fang_line_windup_seconds", 1)
                    .value("fang_line_cooldown_seconds", 3)
                    .picks("fang_line", Pick.MAIN)
                    .value("fang_line_range", 16)
                    .value("fang_line_rows", 3)
                    .value("fang_line_row_degrees", 25)
                    .value("fang_line_rings", 3)
                    .value("fang_line_ring_gap", 3)
                    .value("dark_congregation_windup_seconds", 2.5)
                    .value("dark_congregation_cooldown_seconds", 35)
                    .picks("dark_congregation", Pick.ALL)
                    .value("dark_congregation_range", 24)
                    .value("dark_congregation_vindicators", 2)
                    .value("dark_congregation_vexes", 2)
                    .value("dark_congregation_max", 8)
                    .value("dark_congregation_per_extra_player", 1)
                    .value("dark_congregation_resistance_level", 2)
                    .value("iron_halo_windup_seconds", 1)
                    .value("iron_halo_cooldown_seconds", 10)
                    .value("iron_halo_radius", 4.5)
                    .value("iron_halo_damage", 6)
                    .value("iron_halo_push", 1.4)
                    .value("iron_halo_lift", 0.4)
                    .value("crimson_verdict_windup_seconds", 1.5)
                    .value("crimson_verdict_cooldown_seconds", 18)
                    .picks("crimson_verdict", Pick.CLUSTER)
                    .value("crimson_verdict_range", 14)
                    .value("crimson_verdict_seconds", 4)
                    .value("crimson_verdict_turn_degrees", 1)
                    .value("crimson_verdict_start_degrees", 60)
                    .value("crimson_verdict_damage", 7)
                    .value("crimson_verdict_width", 0.8)
                    .value("grimoire_pages_windup_seconds", 1)
                    .value("grimoire_pages_cooldown_seconds", 8)
                    .picks("grimoire_pages", Pick.ALL)
                    .value("grimoire_pages_min_range", 4)
                    .value("grimoire_pages_range", 18)
                    .value("grimoire_pages_pages", 9)
                    .value("grimoire_pages_waves", 2)
                    .value("grimoire_pages_enraged_waves", 3)
                    .value("grimoire_pages_damage", 6)
                    .value("grimoire_pages_speed", 0.7)
                    .value("grimoire_pages_spread_degrees", 16)
                    .value("blood_sigil_windup_seconds", 2)
                    .value("blood_sigil_cooldown_seconds", 18)
                    .picks("blood_sigil", Pick.OTHER)
                    .value("blood_sigil_radius", 7)
                    .value("blood_sigil_width", 1.2)
                    .value("blood_sigil_damage", 12)
                    .value("vulnerable_seconds", 9)
                    .value("vulnerable_damage_multiplier", 1.5)
                    .value("price_heal_percent", 2)
                    .value("price_heal_cap_percent", 12)
                    .value("price_shorten_seconds", 1.5)
                    .value("price_own_blood_percent", 0.5)
                    .value("price_walk_speed", 0.8)
                    .value("price_throw_blocks", 8)
                    .value("price_ring_radius", 2.5)
                    .value("price_call_range", 24)
                    .value("price_first_seconds", 2.5)
                    .value("price_gap_seconds", 1)
                    .add();

    static {
        // Each mob lists its own lesser abilities in its own file.
        Abilities.keywords().forEach(Keywords::register);
    }

    // Taken before tests can add any.
    private static final List<Keyword> BUILT_IN = List.copyOf(ALL.values());

    /** Keywords that may not share a mob. */
    private static final List<Set<Keyword>> CONFLICTS = List.of(Set.of(REGENERATING, UNDYING));

    private Keywords() {}

    public static Collection<Keyword> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    /** Those the mod itself has, which the config file lists. */
    public static List<Keyword> builtIn() {
        return BUILT_IN;
    }

    public static Optional<Keyword> get(String id) {
        return Optional.ofNullable(ALL.get(id));
    }

    public static boolean conflict(Keyword a, Keyword b) {
        return a.equals(b)
                || a.clashes().contains(b.id())
                || b.clashes().contains(a.id())
                || CONFLICTS.stream().anyMatch(s -> s.contains(a) && s.contains(b));
    }

    /** Adds a keyword. Other than from here, only tests do: the config file doesn't list theirs. */
    public static void register(Keyword keyword) {
        if (ALL.put(keyword.id(), keyword) != null) {
            throw new IllegalStateException("Duplicate keyword " + keyword.id());
        }
    }

    private static Builder prefix(String id, String text) {
        return new Builder(id, Kind.PREFIX, text);
    }

    private static Builder suffix(String id, String text) {
        return new Builder(id, Kind.SUFFIX, text);
    }

    private static Builder minibossPrefix(String id, String text) {
        return new Builder(id, Kind.MINIBOSS_PREFIX, text);
    }

    private static Builder ending(String id, String text) {
        return new Builder(id, Kind.MINIBOSS_ENDING, text);
    }

    private static final class Builder {
        private final String id;
        private final Kind kind;
        private final String text;
        private final Set<ResourceLocation> mobs = new LinkedHashSet<>();
        private final Set<ResourceLocation> unusableBy = new LinkedHashSet<>();
        private final Set<Trait> traits = new LinkedHashSet<>();
        private final Map<String, Double> values = new LinkedHashMap<>();

        private Builder(String id, Kind kind, String text) {
            this.id = id;
            this.kind = kind;
            this.text = text;
        }

        private Builder only(String... vanillaMobs) {
            for (String mob : vanillaMobs) {
                mobs.add(ResourceLocation.withDefaultNamespace(mob));
            }
            return this;
        }

        private Builder notFor(String... vanillaMobs) {
            for (String mob : vanillaMobs) {
                unusableBy.add(ResourceLocation.withDefaultNamespace(mob));
            }
            return this;
        }

        private Builder traits(Trait... added) {
            traits.addAll(List.of(added));
            return this;
        }

        private Builder value(String name, double defaultValue) {
            values.put(name, defaultValue);
            return this;
        }

        /** Whom a move of a title is aimed at. */
        private Builder picks(String move, Pick pick) {
            return value(move + "_picks", pick.ordinal());
        }

        /** Levels are as players see them, so 1 is level I. */
        private Builder effect(double seconds, int level) {
            return value("seconds", seconds).value("level", level);
        }

        /** What every title with its own moves has. */
        private Builder moves() {
            return value("pause_seconds", 1)
                    .value("enrage_health", 0.35)
                    .value("enrage_windup_seconds", 1)
                    .value("enrage_cooldown_seconds", 60)
                    .value("vulnerable_after_moves", 5)
                    .value("vulnerable_enraged_after_moves", 4)
                    .value("vulnerable_min_gap_seconds", 25)
                    .value("vulnerable_seconds", 7)
                    .value("vulnerable_damage_multiplier", 1.75);
        }

        private Builder summons(int count, double cooldownSeconds) {
            return traits(Trait.SUMMONS)
                    .value("count", count)
                    .value("cooldown_seconds", cooldownSeconds);
        }

        private Keyword add() {
            Keyword keyword =
                    new Keyword(
                            id,
                            kind,
                            text,
                            Set.copyOf(mobs),
                            Set.copyOf(unusableBy),
                            Set.copyOf(traits),
                            values,
                            null,
                            Set.of());
            register(keyword);
            return keyword;
        }
    }
}
