package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;

/**
 * A fire that stands somewhere. One that is taken along and placed again is another one.
 *
 * @param owner who placed it, or nobody ({@link Util#NIL_UUID}) if it wasn't a player
 * @param ownerName as they were called then
 * @param name as its owner calls it, or empty
 * @param open whether it is there for everybody
 * @param guests who else may use it while it isn't. Only the list of all fires knows them, as they
 *     are invited from afar
 */
public record Fire(
        UUID id,
        UUID owner,
        String ownerName,
        String name,
        GlobalPos at,
        boolean open,
        Guests guests) {
    public static final int LONGEST_NAME = 32;

    static final Codec<Fire> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    UUIDUtil.CODEC.fieldOf("id").forGetter(Fire::id),
                                    UUIDUtil.CODEC.fieldOf("owner").forGetter(Fire::owner),
                                    Codec.STRING.fieldOf("owner_name").forGetter(Fire::ownerName),
                                    Codec.STRING.fieldOf("name").forGetter(Fire::name),
                                    GlobalPos.CODEC.fieldOf("at").forGetter(Fire::at),
                                    Codec.BOOL.fieldOf("open").forGetter(Fire::open),
                                    Guests.CODEC
                                            .optionalFieldOf("guests", Guests.NONE)
                                            .forGetter(Fire::guests))
                            .apply(i, Fire::new));

    public boolean belongsTo(ServerPlayer player) {
        return owner.equals(player.getUUID());
    }

    /** Whether they may rest here and travel here and from here. */
    public boolean letsIn(ServerPlayer player) {
        return open || belongsTo(player) || guests.has(player.getUUID());
    }

    Fire with(Guests others) {
        return new Fire(id, owner, ownerName, name, at, open, others);
    }

    public Component title() {
        return title(name, ownerName);
    }

    /** What a fire is called, also if nobody gave it a name. */
    public static Component title(String name, String ownerName) {
        if (!name.isEmpty()) {
            return Component.literal(name);
        }
        return ownerName.isEmpty()
                ? Component.translatable("block.slop_vigils.campfire")
                : Component.translatable("slop_vigils.fire.of", ownerName);
    }

    /** What a player typed, without anything that isn't a name. */
    public static String clean(String typed) {
        String name = StringUtil.filterText(typed).strip();
        if (name.length() <= LONGEST_NAME) {
            return name;
        }
        // Not through the middle of a character that takes two places.
        boolean pair = Character.isHighSurrogate(name.charAt(LONGEST_NAME - 1));
        return name.substring(0, pair ? LONGEST_NAME - 1 : LONGEST_NAME).strip();
    }
}
