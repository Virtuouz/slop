package io.github.virtuouz.slop.events.client;

import io.github.virtuouz.slop.events.Figure;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Husk;
import org.jetbrains.annotations.Nullable;

/** What the server has said about the figures in sight. */
public final class Figures {
    /** One of them, with what it did before, as one movement flows into the next. */
    static final class Seen {
        Figure.Look now;
        int age;
        String before = "";
        int beforeAge;

        float age(float partial) {
            return age + partial;
        }
    }

    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    @Nullable private static FigureRenderer renderer;
    private static WandererRenderer wanderer;

    private Figures() {}

    static void put(Figure.Look look) {
        var seen = SEEN.computeIfAbsent(look.entity(), id -> new Seen());
        if (seen.now != null && !seen.now.state().equals(look.state())) {
            seen.before = seen.now.state();
            seen.beforeAge = seen.age;
        }
        seen.now = look;
        seen.age = look.age();
    }

    static void tick() {
        SEEN.values().forEach(seen -> seen.age++);
    }

    static void remove(int entity) {
        SEEN.remove(entity);
    }

    static void clear() {
        SEEN.clear();
    }

    static Seen of(Entity entity) {
        return entity instanceof Husk ? SEEN.get(entity.getId()) : null;
    }

    public static void reload(EntityRendererProvider.Context context) {
        renderer = new FigureRenderer(context);
        wanderer = new WandererRenderer(context);
    }

    @Nullable
    public static net.minecraft.client.renderer.entity.EntityRenderer<?> renderer(Entity entity) {
        Seen seen = of(entity);
        if (seen == null) return null;
        return seen.now.look().equals("wanderer") ? wanderer : renderer;
    }
}
