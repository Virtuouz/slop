package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The inside of a piece, which does one small thing whatever the shell is.
 *
 * @param amount how much, see {@link Does}. A second piece with the same lining adds half of it, a
 *     third a quarter
 * @param material what it is made of, which pays for sewing it in
 * @param cost how much of it that takes
 * @param found how often it comes up in loot, compared with other linings
 * @param materials what it usually comes with in free pieces, see {@link Usual}
 */
public record Lining(
        Does does,
        double amount,
        Ingredient material,
        int cost,
        int found,
        Map<ResourceLocation, Integer> materials) {
    static final Codec<Lining> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Does.CODEC.fieldOf("does").forGetter(Lining::does),
                                            DataCodecs.number("amount", 0, 1000)
                                                    .optionalFieldOf("amount", 1.0)
                                                    .forGetter(Lining::amount),
                                            Ingredient.CODEC_NONEMPTY
                                                    .fieldOf("material")
                                                    .forGetter(Lining::material),
                                            Codec.intRange(1, 64)
                                                    .fieldOf("cost")
                                                    .forGetter(Lining::cost),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("found", 10)
                                                    .forGetter(Lining::found),
                                            Usual.FIELD.forGetter(Lining::materials))
                                    .apply(i, Lining::new)),
                    "does",
                    "amount",
                    "material",
                    "cost",
                    "found",
                    "materials");

    /** What linings can do. The doing is in {@link Linings}. */
    public enum Does implements StringRepresentable {
        /** Arrows you shoot, and those that hit you, come to you. The part of them, 0 to 1. */
        SPARE_ARROWS("spare_arrows", true),
        /** Food beyond full is kept for later. How many points of hunger, two to a drumstick. */
        STORE_FOOD("store_food", false),
        /** Webs, soul sand, honey and the like slow you less. The part that is gone, 0 to 1. */
        FREE_FEET("free_feet", true),
        /** The piece stays on you when you die, and the lining burns up. */
        STAY_IN_DEATH("stay_in_death", false),
        /** Ender pearls don't hurt, and some come back. The part of them, 0 to 1. */
        SPARE_PEARLS("spare_pearls", true),
        /** No phantoms, and faster mining at night. The part that is added. */
        NIGHT_WORK("night_work", true),
        /** Sneak in the air to hang there. For how many seconds. */
        HANG("hang", false),
        /** Sneak while gliding to brake, and walls don't hurt. How hard, 0 to 1. */
        BRAKE("brake", true);

        static final Codec<Does> CODEC = StringRepresentable.fromEnum(Does::values);

        private final String name;
        private final boolean percent;

        Does(String name, boolean percent) {
            this.name = name;
            this.percent = percent;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static String key(ResourceLocation id) {
        return id.toLanguageKey("lining");
    }

    /** What it does with this much of it. */
    public Component about(double amount) {
        return Component.translatable(
                "lining_does.slop_armor." + does.name,
                ArmorTooltip.number(does.percent ? Math.min(1, amount) * 100 : amount));
    }
}
