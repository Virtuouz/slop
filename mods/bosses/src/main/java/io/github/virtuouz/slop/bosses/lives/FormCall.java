package io.github.virtuouz.slop.bosses.lives;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.LandmarkCall;
import io.github.virtuouz.slop.bosses.attack.LandmarkCalls;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code slop_bosses:form}: a boss changes its form at a landmark of its fight.
 *
 * @param form of its kind, or empty text for the usual one
 * @param fight the file of its attacks from then on, or empty to keep those it has
 */
record FormCall(String form, Optional<ResourceLocation> fight) {
    private static final Codec<FormCall> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.STRING.fieldOf("form").forGetter(FormCall::form),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("fight")
                                            .forGetter(FormCall::fight))
                            .apply(i, FormCall::new));

    static void register() {
        LandmarkCalls.register(
                new LandmarkCall<>(SlopBosses.id("form"), CODEC, FormCall::change));
    }

    private static boolean change(Attacks attacks, FormCall to) {
        Boss boss = attacks.boss();
        if (!boss.changeForm(to.form, to.fight.orElse(null))) {
            SlopBosses.LOGGER.error("{} has no form {}", boss.kind().name(), to.form);
        }
        // It wouldn't have one the next time either.
        return true;
    }
}
