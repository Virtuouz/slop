package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * What a larger boss changes about its moves, in one place: which distances grow with it, and how
 * long a warning has to be so that a player at walking speed can leave the marked area.
 */
final class Reach {
    /** Distances that grow. How far away a boss notices or uses a move from doesn't. */
    private static final Set<String> GROWN =
            Set.of(
                    "gravelord.cleave_reach",
                    "gravelord.chain_drag_width",
                    "gravelord.grasping_dead_radius",
                    "gravelord.grasping_dead_enraged_radius",
                    "walking_cataclysm.headbutt_reach",
                    "walking_cataclysm.magma_breath_range",
                    "walking_cataclysm.ember_spit_zone_radius",
                    "walking_cataclysm.ember_spit_spread",
                    "walking_cataclysm.fissure_radius",
                    "walking_cataclysm.fissure_range",
                    "bone_sovereign.guard_leash",
                    "bone_sovereign.arrow_rain_radius",
                    "bone_sovereign.soul_lance_width",
                    "bone_sovereign.bone_prison_radius",
                    "bone_sovereign.bone_prison_trigger_range",
                    "bone_sovereign.bone_prison_step_back",
                    "silk_tyrant.slash_reach",
                    "silk_tyrant.web_pounce_radius",
                    "silk_tyrant.ambush_drop_radius",
                    "void_herald.swipe_reach",
                    "void_herald.veil_radius",
                    "void_herald.void_pull_offset",
                    "void_herald.void_pull_radius",
                    "void_herald.void_pull_reach",
                    "hexmother.potion_bolt_radius",
                    "hexmother.triple_hex_radius",
                    "hexmother.smoke_step_radius",
                    "hexmother.smoke_step_range",
                    "hexmother.smoke_step_distance",
                    "archsummoner.iron_halo_radius",
                    "archsummoner.crimson_verdict_width",
                    "archsummoner.blood_sigil_radius",
                    "archsummoner.blood_sigil_width");

    // A player walks 4.317 blocks a second.
    private static final double WALK = 4.317 / 20;
    // 0.3 s to notice.
    private static final int NOTICE = 6;
    // How long a mark still follows before it commits.
    private static final int FOLLOWS = 5;
    private static final double PLAYER_HALF_WIDTH = 0.3;

    /**
     * A move that marks an area.
     *
     * @param walk blocks from its middle to safety
     * @param delay ticks after the strike until it hurts
     * @param follows whether the mark follows its target during the warning
     */
    private record Area(
            ToDoubleFunction<Values> walk, ToIntFunction<Values> delay, boolean follows) {
        /** Ticks a player needs between the mark holding still and the hurt. */
        private int warning(Values values) {
            int ticks = (int) Math.ceil(walk.applyAsDouble(values) / WALK) + NOTICE;
            return Math.max(0, ticks - delay.applyAsInt(values));
        }
    }

    private static final Map<String, Area> AREAS = areas();

    private Reach() {}

    static boolean grows(Keyword keyword, String name) {
        return GROWN.contains(keyword.id() + "." + name);
    }

    /** The least a value in seconds may be, in ticks, or 0 if it is no warning. */
    static int leastTicks(Values values, String name) {
        String title = values.keyword().id();
        if (name.equals("ambush_drop_lock_seconds")) {
            // She shows the mark, then commits, and only then lands.
            return area(title, "ambush_drop").warning(values);
        }
        if (!name.endsWith("_windup_seconds")) {
            return 0;
        }
        String move = name.substring(0, name.length() - "_windup_seconds".length());
        if (move.equals("ambush_drop")) {
            return area(title, move).warning(values) + FOLLOWS;
        }
        Area area = AREAS.get(title + "." + move);
        return area == null ? 0 : area.warning(values) + (area.follows ? FOLLOWS : 0);
    }

    /** The least a charged creeper's blast warns, as it reaches twice as far. 0 for the rest. */
    static int chargedTicks(Mob mob, Values values, String move) {
        if (!(mob instanceof Creeper creeper && creeper.isPowered())
                || !(move.equals("cataclysm") || move.equals("pulse"))) {
            return 0;
        }
        return (int) Math.ceil(values.get(move + "_power") * 4 / WALK) + NOTICE;
    }

    /** Ticks before the strike at which a move's mark stops following. */
    static int commitTicks(Values values, String move) {
        Area area = AREAS.get(values.keyword().id() + "." + move);
        return area != null && area.follows ? area.warning(values) : 0;
    }

    private static Area area(String title, String move) {
        return AREAS.get(title + "." + move);
    }

    private static Map<String, Area> areas() {
        Map<String, Area> areas = new HashMap<>();
        // Around the boss. A blast reaches twice its power.
        areas.put("walking_cataclysm.cataclysm", around(v -> v.get("cataclysm_power") * 2));
        areas.put("walking_cataclysm.pulse", around(v -> v.get("pulse_power") * 2));
        areas.put("archsummoner.iron_halo", around(radius("iron_halo_radius")));
        // Around a place that doesn't move.
        areas.put("gravelord.grasping_dead", around(radius("grasping_dead_enraged_radius")));
        areas.put(
                "archsummoner.blood_sigil",
                around(v -> v.get("blood_sigil_width") / 2 + PLAYER_HALF_WIDTH));
        areas.put("hexmother.smoke_step", new Area(radius("smoke_step_radius"), v -> 15, false));
        // Around the target, or along a line to it.
        areas.put("walking_cataclysm.fissure", following(radius("fissure_radius")));
        areas.put(
                "walking_cataclysm.ember_spit",
                new Area(
                        radius("ember_spit_zone_radius"),
                        v -> v.ticks("ember_spit_flight_seconds"),
                        true));
        // Sideways out of the middle of the cone.
        areas.put(
                "walking_cataclysm.magma_breath",
                following(v ->
                        v.get("magma_breath_range")
                                        / 2
                                        * sin(v.get("magma_breath_angle_degrees") / 2)
                                + PLAYER_HALF_WIDTH));
        areas.put(
                "gravelord.chain_drag",
                following(v -> v.get("chain_drag_width") / 2 + PLAYER_HALF_WIDTH));
        areas.put("bone_sovereign.arrow_rain", following(radius("arrow_rain_radius")));
        // The cage holds for a while after it rises, and slows whoever is in it by 30%.
        areas.put(
                "bone_sovereign.bone_prison",
                new Area(
                        radius("bone_prison_radius"),
                        v -> (int) (v.ticks("bone_prison_seconds") * 0.7),
                        true));
        areas.put("silk_tyrant.web_pounce", new Area(radius("web_pounce_radius"), v -> 12, true));
        areas.put("silk_tyrant.ambush_drop", following(radius("ambush_drop_radius")));
        // Out of the middle of the arc, before the strand is halfway.
        areas.put(
                "silk_tyrant.silk_lash",
                new Area(
                        v ->
                                v.get("silk_lash_range")
                                        / 2
                                        * sin(Math.min(90, v.get("silk_lash_sweep_degrees") / 2)),
                        v -> v.ticks("silk_lash_seconds") / 2,
                        true));
        areas.put("void_herald.veil", following(radius("veil_radius")));
        areas.put("hexmother.potion_bolt", following(radius("potion_bolt_radius")));
        areas.put("hexmother.triple_hex", following(radius("triple_hex_radius")));
        return areas;
    }

    private static ToDoubleFunction<Values> radius(String name) {
        return values -> values.get(name);
    }

    private static Area around(ToDoubleFunction<Values> walk) {
        return new Area(walk, values -> 0, false);
    }

    private static Area following(ToDoubleFunction<Values> walk) {
        return new Area(walk, values -> 0, true);
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }
}
