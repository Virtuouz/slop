package io.github.virtuouz.slop.core.impl.perf;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.function.BiConsumer;

/** The parts for mods without the core, by {@code "mod_id/part"}: true enters, false leaves. */
public final class SharedParts implements BiConsumer<String, Boolean> {
    @Override
    public void accept(String key, Boolean entering) {
        if (!Recorder.on) {
            return;
        }
        int slash = key.indexOf('/');
        Perf.Part part = Perf.part(key.substring(0, slash), key.substring(slash + 1));
        if (entering) {
            part.enter();
        } else {
            part.exit();
        }
    }
}
