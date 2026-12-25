package io.github.virtuouz.slop.core.api.gear.gem;

import io.github.virtuouz.slop.core.api.gear.GemData;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * One gem in a piece of gear.
 *
 * @param data empty if no file describes it
 * @param asleep why it does nothing, if so
 */
public record GemSocket(ResourceLocation id, Optional<GemData> data, Optional<Component> asleep) {}
