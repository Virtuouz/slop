package io.github.virtuouz.slop.combat.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.client.camera.MoveCamera;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.Map;

/**
 * Each player's own choices, in {@code config/slop_combat_client.json}.
 *
 * @param drawnAnimations players move with their weapons as drawn. Otherwise by the simpler poses
 *     worked out from an attack's numbers
 * @param turnLook a move that turns to an enemy it passed turns the view with it. Off, the view
 *     stays and the move does the same
 */
public record ClientSettings(
        boolean drawnAnimations,
        double trail,
        double stop,
        double sparks,
        double shake,
        double reactions,
        boolean combatCamera,
        boolean turnLook,
        int abilitySize,
        boolean showAbilities,
        double wristDegrees,
        Map<String, MoveCamera.View> moveCameras,
        boolean otherEffects,
        boolean showOpen) {
    private static final ClientSettings DEFAULT =
            new ClientSettings(
                    true, 1, 1, 1, .55, 1, false, true, 18, true, 28, Map.of(), true, true);

    static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "drawn_animations",
                                                    Codec.BOOL,
                                                    DEFAULT.drawnAnimations)
                                            .forGetter(ClientSettings::drawnAnimations),
                                    Settings.setting(
                                                    "trail", Codec.doubleRange(0, 1), DEFAULT.trail)
                                            .forGetter(ClientSettings::trail),
                                    Settings.setting("stop", Codec.doubleRange(0, 1), DEFAULT.stop)
                                            .forGetter(ClientSettings::stop),
                                    Settings.setting(
                                                    "sparks",
                                                    Codec.doubleRange(0, 1),
                                                    DEFAULT.sparks)
                                            .forGetter(ClientSettings::sparks),
                                    Settings.setting(
                                                    "shake", Codec.doubleRange(0, 1), DEFAULT.shake)
                                            .forGetter(ClientSettings::shake),
                                    Settings.setting(
                                                    "reactions",
                                                    Codec.doubleRange(0, 1),
                                                    DEFAULT.reactions)
                                            .forGetter(ClientSettings::reactions),
                                    Settings.setting(
                                                    "combat_camera",
                                                    Codec.BOOL,
                                                    DEFAULT.combatCamera)
                                            .forGetter(ClientSettings::combatCamera),
                                    Settings.setting("turn_look", Codec.BOOL, DEFAULT.turnLook)
                                            .forGetter(ClientSettings::turnLook),
                                    Settings.setting(
                                                    "ability_size",
                                                    Codec.intRange(14, 20),
                                                    DEFAULT.abilitySize)
                                            .forGetter(ClientSettings::abilitySize),
                                    Settings.setting(
                                                    "show_abilities",
                                                    Codec.BOOL,
                                                    DEFAULT.showAbilities)
                                            .forGetter(ClientSettings::showAbilities),
                                    Settings.setting(
                                                    "wrist_degrees",
                                                    Codec.doubleRange(0, 90),
                                                    DEFAULT.wristDegrees)
                                            .forGetter(ClientSettings::wristDegrees),
                                    Settings.setting(
                                                    "move_cameras",
                                                    Codec.unboundedMap(
                                                            Codec.STRING, MoveCamera.View.CODEC),
                                                    DEFAULT.moveCameras)
                                            .forGetter(ClientSettings::moveCameras),
                                    Settings.setting("other_effects", Codec.BOOL, true)
                                            .forGetter(ClientSettings::otherEffects),
                                    Settings.setting("show_open", Codec.BOOL, true)
                                            .forGetter(ClientSettings::showOpen))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopCombat.MOD_ID + "_client", CODEC, DEFAULT);
        OwnHold.wristLimit(() -> get().wristDegrees());
    }

    public static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }
}
