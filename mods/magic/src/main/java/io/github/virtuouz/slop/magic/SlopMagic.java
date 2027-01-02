package io.github.virtuouz.slop.magic;

import io.github.virtuouz.slop.magic.impl.BookPages;
import io.github.virtuouz.slop.magic.impl.JoinCheck;
import io.github.virtuouz.slop.magic.impl.MagicCommand;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.spell.BuiltIn;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopMagic implements ModInitializer {
    public static final String MOD_ID = "slop_magic";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        MagicConfig.register();
        io.github.virtuouz.slop.magic.impl.cast.Ember.register();
        // Before the data that names them is read.
        BuiltIn.register();
        MagicData.register();
        MagicItems.register();
        BookPages.register();
        JoinCheck.register();
        Messages.register();
        Casting.register();
        Runs.register();
        MagicCommand.register();
    }
}
