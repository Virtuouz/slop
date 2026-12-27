package io.github.virtuouz.slop.events;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

final class DirectorSave {
    private DirectorSave() {}

    static CompoundTag write(Director clock) {
        var data = new CompoundTag();
        data.putInt("version", 1);
        data.putLong("seed", clock.seed);
        data.putLong("seconds", clock.now);
        for (var kind : Director.Kind.values()) {
            data.putLong(kind.name(), clock.dates.getOrDefault(kind, 0L));
            data.putString("last_" + kind, clock.last.getOrDefault(kind, ""));
        }
        data.put("pauses", times(clock.pauses));
        data.put("groups", times(clock.resting));
        data.put("players", times(clock.protectedUntil));
        return data;
    }

    private static CompoundTag times(Map<?, Long> times) {
        var tag = new CompoundTag();
        times.forEach((key, end) -> tag.putLong(key.toString(), end));
        return tag;
    }

    static Director read(CompoundTag data) {
        require(data.contains("version", Tag.TAG_INT) && data.getInt("version") == 1);
        require(data.contains("seed", Tag.TAG_LONG) && data.contains("seconds", Tag.TAG_LONG));
        var clock = new Director(data.getLong("seed"));
        clock.now = data.getLong("seconds");
        require(clock.now >= 0 && clock.now < Long.MAX_VALUE / 2);
        for (var kind : Director.Kind.values()) {
            require(
                    data.contains(kind.name(), Tag.TAG_LONG)
                            && data.contains("last_" + kind, Tag.TAG_STRING));
            if (clock.now > 0) clock.dates.put(kind, deadline(data, kind.name(), clock.now));
            else require(data.getLong(kind.name()) == 0);
            var last = data.getString("last_" + kind);
            if (!last.isEmpty()) clock.last.put(kind, eventId(last));
        }
        readTimes(data, "pauses", clock.pauses, clock.now, DirectorSave::eventId);
        readTimes(data, "groups", clock.resting, clock.now, UUID::fromString);
        readTimes(data, "players", clock.protectedUntil, clock.now, UUID::fromString);
        return clock;
    }

    private static String eventId(String id) {
        require(ResourceLocation.parse(id).toString().equals(id));
        return id;
    }

    private static <T> void readTimes(
            CompoundTag data, String name, Map<T, Long> into, long now, Function<String, T> key) {
        require(data.contains(name, Tag.TAG_COMPOUND));
        var times = data.getCompound(name);
        for (String id : times.getAllKeys()) into.put(key.apply(id), deadline(times, id, now));
    }

    private static long deadline(CompoundTag data, String key, long now) {
        long end = data.getLong(key);
        require(data.contains(key, Tag.TAG_LONG) && end > now && end <= now + 2400000);
        return end;
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid director data");
    }
}
