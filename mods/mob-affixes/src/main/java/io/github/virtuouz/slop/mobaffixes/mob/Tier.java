package io.github.virtuouz.slop.mobaffixes.mob;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/** Lowest to highest. Names are for config, saves and commands, and never shown on a mob. */
public enum Tier implements StringRepresentable {
    NONE(ChatFormatting.WHITE),
    LEATHER(ChatFormatting.GREEN),
    GOLD(ChatFormatting.YELLOW),
    IRON(ChatFormatting.GRAY),
    DIAMOND(ChatFormatting.AQUA),
    NETHERITE(ChatFormatting.DARK_RED),
    NETHER_STAR(ChatFormatting.LIGHT_PURPLE);

    public static final Codec<Tier> CODEC = StringRepresentable.fromEnum(Tier::values);

    private final ChatFormatting color;

    Tier(ChatFormatting color) {
        this.color = color;
    }

    public ChatFormatting color() {
        return color;
    }

    public boolean isMiniboss() {
        return this == NETHERITE || this == NETHER_STAR;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
