package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;

/**
 * Notes what is known before a world is loaded, when no mob has used anything yet. Saved data of a
 * kind that isn't known by then is dropped.
 */
public final class SavedDataAtStart implements ModInitializer {
    static boolean knowsTheSkull;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                knowsTheSkull =
                        AttachmentRegistryImpl.get(SlopMobAffixes.id("unstrung_safe")) != null);
    }
}
