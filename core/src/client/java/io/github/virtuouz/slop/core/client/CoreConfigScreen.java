package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.CoreConfig;
import io.github.virtuouz.slop.core.SlopCore;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class CoreConfigScreen {
    private CoreConfigScreen() {}

    static Screen create(Screen parent) {
        CoreConfig current = SlopCore.CONFIG.get();
        boolean[] debugLogging = {current.debugLogging()};
        boolean[] gates = {current.gates()};
        int[] armorGems = {current.armorGems()};
        int[] effectPackets = {current.vanillaEffectPackets()};

        ConfigBuilder builder =
                ConfigBuilder.create()
                        .setParentScreen(parent)
                        .setTitle(Component.translatable("config.slop_core.title"))
                        .setSavingRunnable(() ->
                                SlopCore.CONFIG.save(
                                        new CoreConfig(
                                                debugLogging[0],
                                                gates[0],
                                                armorGems[0],
                                                effectPackets[0])));
        var general =
                builder.getOrCreateCategory(Component.translatable("config.slop_core.general"));
        general.addEntry(
                builder.entryBuilder()
                        .startBooleanToggle(
                                Component.translatable("config.slop_core.debug_logging"),
                                current.debugLogging())
                        .setDefaultValue(CoreConfig.DEFAULT.debugLogging())
                        .setSaveConsumer(value -> debugLogging[0] = value)
                        .build());
        general.addEntry(
                builder.entryBuilder()
                        .startBooleanToggle(
                                Component.translatable("config.slop_core.gates"), current.gates())
                        .setDefaultValue(CoreConfig.DEFAULT.gates())
                        .setSaveConsumer(value -> gates[0] = value)
                        .build());
        general.addEntry(
                builder.entryBuilder()
                        .startIntSlider(
                                Component.translatable("config.slop_core.armor_gems"),
                                current.armorGems(),
                                0,
                                16)
                        .setDefaultValue(CoreConfig.DEFAULT.armorGems())
                        .setSaveConsumer(value -> armorGems[0] = value)
                        .build());
        general.addEntry(
                builder.entryBuilder()
                        .startIntField(
                                Component.translatable("config.slop_core.vanilla_effect_packets"),
                                current.vanillaEffectPackets())
                        .setDefaultValue(CoreConfig.DEFAULT.vanillaEffectPackets())
                        .setMin(0)
                        .setMax(512)
                        .setSaveConsumer(value -> effectPackets[0] = value)
                        .build());
        return builder.build();
    }
}
