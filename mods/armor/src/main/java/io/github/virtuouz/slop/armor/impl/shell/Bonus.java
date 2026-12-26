package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** What wearing several pieces of one family does. The doing is in {@link Families}. */
public sealed interface Bonus {
    Codec<Bonus> CODEC =
            ResourceLocation.CODEC
                    .validate(id ->
                            Types.ALL.containsKey(id)
                                    ? DataResult.success(id)
                                    : DataResult.error(() -> "type: no such bonus: " + id))
                    .dispatch(Bonus::type, id -> Types.ALL.get(id));

    ResourceLocation type();

    /** The numbers its text names. */
    Object[] numbers();

    default Component title() {
        return Component.translatable(type().toLanguageKey("bonus"));
    }

    default Component about() {
        return Component.translatable(type().toLanguageKey("bonus") + ".about", numbers());
    }

    /**
     * A hard hit knocks a rib off you. Step on it, and your next blow pins what it hits.
     *
     * @param hit the part of the health a hit has to take
     * @param lies how long the rib lies there, in seconds
     * @param pins how long the blow pins, in seconds
     */
    record LooseRib(double hit, double lies, double pins) implements Bonus {
        static final ResourceLocation ID = SlopArmor.id("loose_rib");
        static final MapCodec<LooseRib> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("hit", 0, 1).forGetter(LooseRib::hit),
                                        number("lies", 0.5, 60).forGetter(LooseRib::lies),
                                        number("pins", 0.05, 10).forGetter(LooseRib::pins))
                                .apply(i, LooseRib::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Object[] numbers() {
            return new Object[] {text(hit * 100), text(lies), text(pins)};
        }
    }

    /**
     * After some ribs, the arms on your back seize the next enemy that hits you up close.
     *
     * @param ribs how many have to be picked up
     * @param holds how long they hold it, in seconds
     */
    record Embrace(int ribs, double holds) implements Bonus {
        static final ResourceLocation ID = SlopArmor.id("embrace");
        static final MapCodec<Embrace> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.intRange(1, 100)
                                                .fieldOf("ribs")
                                                .forGetter(Embrace::ribs),
                                        number("holds", 0.05, 10).forGetter(Embrace::holds))
                                .apply(i, Embrace::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Object[] numbers() {
            return new Object[] {ribs, text(holds)};
        }
    }

    /**
     * Sneak and jump to come out a little further on.
     *
     * @param rests seconds until the next step
     */
    record ThinPlace(double blocks, double rests) implements Bonus {
        static final ResourceLocation ID = SlopArmor.id("thin_place");
        static final MapCodec<ThinPlace> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("blocks", 1, 16).forGetter(ThinPlace::blocks),
                                        number("rests", 0.5, 600).forGetter(ThinPlace::rests))
                                .apply(i, ThinPlace::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Object[] numbers() {
            return new Object[] {text(blocks), text(rests)};
        }
    }

    /**
     * The place you stepped out of stays open, and sends shots back.
     *
     * @param open for how many seconds
     */
    record OpenRift(double open, double radius) implements Bonus {
        static final ResourceLocation ID = SlopArmor.id("open_rift");
        static final MapCodec<OpenRift> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("open", 0.5, 60).forGetter(OpenRift::open),
                                        number("radius", 0.25, 5).forGetter(OpenRift::radius))
                                .apply(i, OpenRift::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Object[] numbers() {
            return new Object[] {text(open)};
        }
    }

    private static MapCodec<Double> number(String name, double min, double max) {
        return DataCodecs.number(name, min, max).fieldOf(name);
    }

    private static String text(double value) {
        return ArmorTooltip.number(value);
    }

    /** Apart, as an interface can't hide its fields. */
    final class Types {
        private static final Map<ResourceLocation, MapCodec<? extends Bonus>> ALL =
                Map.of(
                        LooseRib.ID, LooseRib.CODEC,
                        Embrace.ID, Embrace.CODEC,
                        ThinPlace.ID, ThinPlace.CODEC,
                        OpenRift.ID, OpenRift.CODEC);

        private Types() {}
    }
}
