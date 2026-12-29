package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Optional;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * What a material does on armor: {@code data/<namespace>/slop_armor/material_family/<name>.json}.
 * Metal, bone and arcane are the families of {@link
 * io.github.virtuouz.slop.core.api.gear.MaterialFamily}, as on weapons. The numbers are armor's
 * own, as four pieces add up.
 *
 * @param repair what repairs a piece of it and pays for a new shell
 * @param found how often it comes up in loot, compared with other materials
 * @param level the crafted level if the material sets one, otherwise the piece keeps its own
 * @param trade what one piece gains and pays
 * @param onlyWithSpells whether the trade waits until there are spells for armor
 * @param trait how it changes the way one plays: the ID of a file in {@code
 *     data/<pack>/slop_core/trait}
 * @param color tints the picture of the cut, for a material without a look of its own
 * @param onlyUpgraded whether no workbench makes a shell of it, only an upgrade
 */
public record ShellMaterial(
        Ingredient repair,
        int found,
        Optional<Double> level,
        Trade trade,
        boolean onlyWithSpells,
        Optional<ResourceLocation> trait,
        Optional<TextColor> color,
        boolean onlyUpgraded) {
    /**
     * What pieces gain and pay. All of it adds up over the pieces, so 0.98 on each of four is 0.92.
     *
     * @param armor armor points, never more than 0: variety comes without more raw protection
     * @param durability factor on how long the piece lasts
     * @param knockbackResistance where 1 is all of it
     * @param blockLeak factor on the damage a weapon's block lets through
     * @param blockCost factor on the stamina a block costs
     * @param damage factor on the damage of the wearer's own hits
     * @param spellChance how often such a piece is found with a spell
     */
    public record Trade(
            double armor,
            double durability,
            double knockbackResistance,
            double blockLeak,
            double blockCost,
            double damage,
            double spellChance) {
        public static final Trade NONE = new Trade(0, 1, 0, 1, 1, 1, 0);

        private static final MapCodec<Trade> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("armor", -2, 0, NONE.armor).forGetter(Trade::armor),
                                        number("durability", 0.1, 10, NONE.durability)
                                                .forGetter(Trade::durability),
                                        number(
                                                        "knockback_resistance",
                                                        0,
                                                        0.25,
                                                        NONE.knockbackResistance)
                                                .forGetter(Trade::knockbackResistance),
                                        number("block_leak", 0.5, 1.5, NONE.blockLeak)
                                                .forGetter(Trade::blockLeak),
                                        number("block_cost", 0.5, 1.5, NONE.blockCost)
                                                .forGetter(Trade::blockCost),
                                        number("damage", 0.5, 1.5, NONE.damage)
                                                .forGetter(Trade::damage),
                                        number("spell_chance", 0, 1, NONE.spellChance)
                                                .forGetter(Trade::spellChance))
                                .apply(i, Trade::new));

        private static MapCodec<Double> number(
                String name, double min, double max, double otherwise) {
            return DataCodecs.number(name, min, max).optionalFieldOf(name, otherwise);
        }

        /** Of two pieces together. How long each lasts and its spell are its own. */
        public Trade and(Trade other) {
            return new Trade(
                    armor + other.armor,
                    1,
                    knockbackResistance + other.knockbackResistance,
                    Math.max(0, blockLeak + other.blockLeak - 1),
                    Math.max(0, blockCost + other.blockCost - 1),
                    Math.max(0, damage + other.damage - 1),
                    0);
        }
    }

    static final Codec<ShellMaterial> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Ingredient.CODEC_NONEMPTY
                                                    .fieldOf("repair")
                                                    .forGetter(ShellMaterial::repair),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("found", 10)
                                                    .forGetter(ShellMaterial::found),
                                            DataCodecs.number("level", 1, 3)
                                                    .optionalFieldOf("level")
                                                    .forGetter(ShellMaterial::level),
                                            Trade.CODEC.forGetter(ShellMaterial::trade),
                                            Codec.BOOL
                                                    .optionalFieldOf("only_with_spells", false)
                                                    .forGetter(ShellMaterial::onlyWithSpells),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("trait")
                                                    .forGetter(ShellMaterial::trait),
                                            TextColor.CODEC
                                                    .optionalFieldOf("color")
                                                    .forGetter(ShellMaterial::color),
                                            Codec.BOOL
                                                    .optionalFieldOf("only_upgraded", false)
                                                    .forGetter(ShellMaterial::onlyUpgraded))
                                    .apply(i, ShellMaterial::new)),
                    "repair",
                    "found",
                    "level",
                    "armor",
                    "durability",
                    "knockback_resistance",
                    "block_leak",
                    "block_cost",
                    "damage",
                    "spell_chance",
                    "only_with_spells",
                    "trait",
                    "color",
                    "only_upgraded");

    /**
     * What acts now.
     *
     * @param spells whether there are spells for armor
     */
    public Trade trade(boolean spells) {
        return onlyWithSpells && !spells ? Trade.NONE : trade;
    }

    /** How often it is found now. What waits for spells isn't. */
    int foundNow() {
        return onlyWithSpells && !ArmorSpells.exist() ? 0 : found;
    }

    static String key(ResourceLocation id) {
        return id.toLanguageKey("armor_material");
    }
}
