package io.github.virtuouz.slop.combat.impl;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Round seven is already on the played clock, including the rush and wall retiming. */
public final class KnightClock {
    private KnightClock() {}

    private static final Map<String, double[]> contacts = new HashMap<>();

    static {
        var marks = new Properties();
        try (var in = KnightClock.class.getResourceAsStream("/knight.properties")) {
            marks.load(in);
            for (var name : marks.stringPropertyNames())
                contacts.put(
                        name,
                        Arrays.stream(marks.getProperty(name).split(","))
                                .mapToDouble(Double::parseDouble)
                                .toArray());
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Optional server trace for comparing accepted inputs and contact checks with the drawing. */
    public static volatile java.util.function.BiConsumer<Integer, String> observer;

    public static void mark(net.minecraft.server.level.ServerPlayer player, String event) {
        var sink = observer;
        if (sink != null) sink.accept(player.server.getTickCount(), event);
    }

    public static double at(String name, int index) {
        return contacts.get(name)[index];
    }

    public static double rate(double tempo) {
        return tempo / .8;
    }

    static int delay(String name, int index) {
        return (int) Math.ceil(at(name, index) / rate(ShieldRules.tempo()));
    }
}
