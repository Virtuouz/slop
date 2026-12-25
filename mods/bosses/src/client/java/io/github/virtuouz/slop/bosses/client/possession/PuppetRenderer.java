package io.github.virtuouz.slop.bosses.client.possession;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Draws a held body as its player: skin, armor and what is in the hands, with the marks. */
final class PuppetRenderer extends EntityRenderer<Puppet> {
    private final Body wide;
    private final Body slim;

    PuppetRenderer(EntityRendererProvider.Context context) {
        super(context);
        wide = new Body(context, false);
        slim = new Body(context, true);
    }

    private static PlayerSkin skin(Puppet puppet) {
        return puppet.owner()
                .map(id -> {
                    var connection = Minecraft.getInstance().getConnection();
                    PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
                    return info == null ? DefaultPlayerSkin.get(id) : info.getSkin();
                })
                .orElseGet(() -> DefaultPlayerSkin.get(puppet.getUUID()));
    }

    private Body body(Puppet puppet) {
        return skin(puppet).model() == PlayerSkin.Model.SLIM ? slim : wide;
    }

    @Override
    public void render(
            Puppet puppet,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        body(puppet).render(puppet, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Puppet puppet) {
        return skin(puppet).texture();
    }

    private static final class Body extends LivingEntityRenderer<Puppet, PuppetModel> {
        Body(EntityRendererProvider.Context context, boolean slim) {
            super(
                    context,
                    new PuppetModel(
                            context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER),
                            slim),
                    0.5F);
            addLayer(
                    new HumanoidArmorLayer<>(
                            this,
                            new HumanoidArmorModel<>(
                                    context.bakeLayer(
                                            slim
                                                    ? ModelLayers.PLAYER_SLIM_INNER_ARMOR
                                                    : ModelLayers.PLAYER_INNER_ARMOR)),
                            new HumanoidArmorModel<>(
                                    context.bakeLayer(
                                            slim
                                                    ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR
                                                    : ModelLayers.PLAYER_OUTER_ARMOR)),
                            context.getModelManager()));
            addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
            addLayer(
                    new CustomHeadLayer<>(
                            this, context.getModelSet(), context.getItemInHandRenderer()));
            addLayer(new ElytraLayer<>(this, context.getModelSet()));
            addLayer(new MarksLayer(this));
        }

        @Override
        public ResourceLocation getTextureLocation(Puppet puppet) {
            return skin(puppet).texture();
        }

        @Override
        public void render(
                Puppet puppet,
                float yaw,
                float partialTick,
                PoseStack pose,
                MultiBufferSource buffers,
                int light) {
            PuppetModel drawn = getModel();
            drawn.hat.visible = puppet.shows(PlayerModelPart.HAT);
            drawn.jacket.visible = puppet.shows(PlayerModelPart.JACKET);
            drawn.leftSleeve.visible = puppet.shows(PlayerModelPart.LEFT_SLEEVE);
            drawn.rightSleeve.visible = puppet.shows(PlayerModelPart.RIGHT_SLEEVE);
            drawn.leftPants.visible = puppet.shows(PlayerModelPart.LEFT_PANTS_LEG);
            drawn.rightPants.visible = puppet.shows(PlayerModelPart.RIGHT_PANTS_LEG);
            super.render(puppet, yaw, partialTick, pose, buffers, light);
        }

        /** As a player is drawn. */
        @Override
        protected void scale(Puppet puppet, PoseStack pose, float partialTick) {
            pose.scale(0.9375F, 0.9375F, 0.9375F);
        }

        @Override
        protected void renderNameTag(
                Puppet puppet,
                Component name,
                PoseStack pose,
                MultiBufferSource buffers,
                int light,
                float partialTick) {
            // Above the strings' cross. Only the word is in the caster's color: the name is what
            // tells friends who this is, so it is white and lit whatever the light around it.
            pose.pushPose();
            pose.translate(0, 1.05F * puppet.getScale(), 0);
            Component owner = Component.literal(puppet.ownerName()).withStyle(ChatFormatting.WHITE);
            super.renderNameTag(
                    puppet,
                    Component.translatableWithFallback(
                                    "entity.slop_bosses.puppet.named", "Possessed %s", owner)
                            .withColor(puppet.color()),
                    pose,
                    buffers,
                    LightTexture.FULL_BRIGHT,
                    partialTick);
            pose.popPose();
        }
    }
}
