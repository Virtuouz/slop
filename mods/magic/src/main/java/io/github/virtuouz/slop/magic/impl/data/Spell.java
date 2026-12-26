package io.github.virtuouz.slop.magic.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.impl.spell.SpellAction;
import io.github.virtuouz.slop.magic.impl.spell.SpellActions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * A spell, from {@code data/<namespace>/slop_magic/spell}.
 *
 * @param color of everything that belongs to it, without transparency
 * @param cooldown in seconds
 */
public record Spell(
        ResourceLocation sigil, Kind kind, int color, double cooldown, SpellAction action) {
    public enum Kind implements StringRepresentable {
        DAMAGE("damage"),
        UTILITY("utility"),
        BUFF("buff");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final Codec<Spell> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("sigil")
                                                    .forGetter(Spell::sigil),
                                            Kind.CODEC.fieldOf("kind").forGetter(Spell::kind),
                                            TextColor.CODEC
                                                    .xmap(TextColor::getValue, TextColor::fromRgb)
                                                    .fieldOf("color")
                                                    .forGetter(Spell::color),
                                            DataCodecs.number("cooldown", 0, 3600)
                                                    .fieldOf("cooldown")
                                                    .forGetter(Spell::cooldown),
                                            SpellActions.CODEC
                                                    .fieldOf("action")
                                                    .forGetter(Spell::action))
                                    .apply(i, Spell::new)),
                    "sigil",
                    "kind",
                    "color",
                    "cooldown",
                    "action");

    public static Component name(ResourceLocation id) {
        return Component.translatable(id.toLanguageKey("spell"));
    }
}
