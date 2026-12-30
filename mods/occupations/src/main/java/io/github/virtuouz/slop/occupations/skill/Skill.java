package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Mob;

/**
 * Something a mob can do because of its occupation, with its settings from the file. It is added to
 * what the mob does by itself, and when it ends everything must be as before.
 */
public interface Skill {
    Codec<Skill> CODEC = Type.CODEC.dispatch(Skill::type, Type::codec);

    /** The names in the files. A new skill is one more line here. */
    enum Type implements StringRepresentable {
        MELEE("melee", Melee.CODEC),
        DUTY("duty", Duty.CODEC),
        ALARM("alarm", Alarm.CODEC),
        DIG("dig", Dig.CODEC),
        GLIDE("glide", Glide.CODEC),
        BREW("brew", Brew.CODEC),
        FIREWORKS("fireworks", Rockets.CODEC),
        RANGED("ranged", Ranged.CODEC),
        DEFEND("defend", Defend.CODEC);

        static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        private final String id;
        private final MapCodec<? extends Skill> codec;

        Type(String name, MapCodec<? extends Skill> codec) {
            this.id = "slop_occupations:" + name;
            this.codec = codec;
        }

        MapCodec<? extends Skill> codec() {
            return codec;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    Type type();

    /**
     * For a mob that is in the world.
     *
     * @return ends it
     */
    Runnable start(Mob mob);
}
