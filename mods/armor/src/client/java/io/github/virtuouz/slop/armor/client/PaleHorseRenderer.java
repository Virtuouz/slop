package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.trim.PaleHorse;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.AbstractHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** The game's horse, in a skin of our own from {@code mods/armor/art/pale_horse.mjs}. */
final class PaleHorseRenderer extends AbstractHorseRenderer<PaleHorse, HorseModel<PaleHorse>> {
    private static final ResourceLocation SKIN = SlopArmor.id("textures/entity/pale_horse.png");

    PaleHorseRenderer(EntityRendererProvider.Context context) {
        super(context, new HorseModel<>(context.bakeLayer(ModelLayers.HORSE)), 1.1F);
    }

    @Override
    public ResourceLocation getTextureLocation(PaleHorse horse) {
        return SKIN;
    }
}
