package io.github.virtuouz.slop.bosses.pillar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import net.minecraft.resources.ResourceLocation;

/**
 * A pillar that rises out of the ground where a circle warned of it. Sizes are in blocks.
 *
 * @param look its textures, {@code textures/effect/<look>_ring.png} and so on, and the damage type
 *     {@code slop_bosses:<look>}, which names the death
 * @param width across, of the circle and the pillar
 * @param warnSeconds how long the circle is there before the pillar rises
 * @param damage each time it hits
 * @param hitSeconds how soon it hits the same one again
 * @param fireSeconds for how long it sets on fire
 * @param fireResistantShare of the damage left for one with fire resistance
 */
public record PillarSpec(
        String look,
        double width,
        double height,
        double warnSeconds,
        double riseSeconds,
        double burnSeconds,
        double fadeSeconds,
        double damage,
        double hitSeconds,
        double fireSeconds,
        double fireResistantShare) {

    public PillarSpec warned(double seconds) {
        return new PillarSpec(
                look,
                width,
                height,
                seconds,
                riseSeconds,
                burnSeconds,
                fadeSeconds,
                damage,
                hitSeconds,
                fireSeconds,
                fireResistantShare);
    }

    public static Codec<PillarSpec> codec(PillarSpec d) {
        Codec<Double> seconds = Codec.doubleRange(0, 30);
        Codec<Double> size = Codec.doubleRange(0.25, 16);
        // It becomes part of ids, which would throw later on anything else.
        Codec<String> look =
                Codec.STRING.validate(name ->
                        !name.isEmpty() && ResourceLocation.isValidPath(name)
                                ? DataResult.success(name)
                                : DataResult.error(() -> "Not a pillar look: " + name));
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("look", look, d.look).forGetter(PillarSpec::look),
                                Settings.setting("width", size, d.width)
                                        .forGetter(PillarSpec::width),
                                Settings.setting("height", size, d.height)
                                        .forGetter(PillarSpec::height),
                                Settings.setting("warn_seconds", seconds, d.warnSeconds)
                                        .forGetter(PillarSpec::warnSeconds),
                                Settings.setting("rise_seconds", seconds, d.riseSeconds)
                                        .forGetter(PillarSpec::riseSeconds),
                                Settings.setting("burn_seconds", seconds, d.burnSeconds)
                                        .forGetter(PillarSpec::burnSeconds),
                                Settings.setting("fade_seconds", seconds, d.fadeSeconds)
                                        .forGetter(PillarSpec::fadeSeconds),
                                Settings.setting("damage", Codec.doubleRange(0, 1000), d.damage)
                                        .forGetter(PillarSpec::damage),
                                Settings.setting("hit_seconds", seconds, d.hitSeconds)
                                        .forGetter(PillarSpec::hitSeconds),
                                Settings.setting("fire_seconds", seconds, d.fireSeconds)
                                        .forGetter(PillarSpec::fireSeconds),
                                Settings.setting(
                                                "fire_resistant_share",
                                                Codec.doubleRange(0, 1),
                                                d.fireResistantShare)
                                        .forGetter(PillarSpec::fireResistantShare))
                        .apply(i, PillarSpec::new));
    }
}
