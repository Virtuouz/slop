package io.github.virtuouz.slop.core.impl.jobs;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Catches the mistake of handing the world to another thread. Only while developing: it can't see
 * everything, and a player's server shouldn't fail over it.
 */
public final class CaptureCheck {
    private static final Class<?>[] WORLD = {
        LevelReader.class,
        ChunkAccess.class,
        Entity.class,
        BlockEntity.class,
        MinecraftServer.class,
        CommandSourceStack.class
    };

    /** How deep records inside records are looked into. */
    private static final int DEPTH = 4;

    private CaptureCheck() {}

    /** A mistake in the calling code, which is thrown to it rather than logged. */
    public static final class Mistake extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;

        Mistake(String message) {
            super(message);
        }
    }

    /**
     * @param holder a record, or a lambda with what it captured
     * @throws Mistake if a part of the world is among its fields
     */
    public static void inDevelopment(Object holder, String what) {
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            fields(holder, what, 0);
        }
    }

    private static void fields(Object holder, String what, int depth) {
        for (Field field : holder.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Object value;
            try {
                field.setAccessible(true);
                value = field.get(holder);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // What can't be read can't be checked.
                continue;
            }
            if (value == null) {
                continue;
            }
            for (Class<?> type : WORLD) {
                if (type.isInstance(value)) {
                    throw new Mistake("A " + type.getSimpleName() + " is in " + what);
                }
            }
            if (value instanceof Record && depth < DEPTH) {
                fields(value, what, depth + 1);
            }
        }
    }
}
