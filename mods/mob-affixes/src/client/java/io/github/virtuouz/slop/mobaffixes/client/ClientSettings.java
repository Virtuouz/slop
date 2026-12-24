package io.github.virtuouz.slop.mobaffixes.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;

/**
 * Each player's own choices, in {@code config/slop_mob_affixes_client.json}.
 *
 * @param tierLooks draw mobs of a tier with their own models, which are not finished yet. Bosses
 *     keep theirs either way. A finished Netherite or Nether Star look replaces a boss's model with
 *     the setting on or off
 * @param glowDistance glowing parts aren't drawn further away than this, in blocks
 * @param detailDistance small detail of the tier looks isn't drawn further away than this
 * @param lookDistance further away than this, mobs from Leather to Diamond look as vanilla ones
 * @param cameraShake the view shakes with the steps of a large boss close by
 */
public record ClientSettings(
        boolean tierLooks,
        int glowDistance,
        int detailDistance,
        int lookDistance,
        boolean cameraShake) {
    private static final ClientSettings DEFAULT = new ClientSettings(false, 32, 16, 48, true);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("tier_looks", Codec.BOOL, DEFAULT.tierLooks)
                                            .forGetter(ClientSettings::tierLooks),
                                    Settings.setting(
                                                    "glow_distance",
                                                    Codec.intRange(0, 512),
                                                    DEFAULT.glowDistance)
                                            .forGetter(ClientSettings::glowDistance),
                                    Settings.setting(
                                                    "detail_distance",
                                                    Codec.intRange(0, 512),
                                                    DEFAULT.detailDistance)
                                            .forGetter(ClientSettings::detailDistance),
                                    Settings.setting(
                                                    "look_distance",
                                                    Codec.intRange(0, 512),
                                                    DEFAULT.lookDistance)
                                            .forGetter(ClientSettings::lookDistance),
                                    Settings.setting(
                                                    "camera_shake", Codec.BOOL, DEFAULT.cameraShake)
                                            .forGetter(ClientSettings::cameraShake))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopMobAffixes.MOD_ID + "_client", CODEC, DEFAULT);
    }

    public static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }
}
