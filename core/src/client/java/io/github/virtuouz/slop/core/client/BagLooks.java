package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The models of loot bags: every {@code models/item/loot_bag/*.json} of any mod or pack. */
public final class BagLooks {
    private static final String FOLDER = "item/loot_bag/";
    private static final ResourceLocation PLAIN =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, FOLDER + "plain");

    private BagLooks() {}

    static void register() {
        FileToIdConverter files = FileToIdConverter.json("models/item/loot_bag");
        PreparableModelLoadingPlugin.<Collection<ResourceLocation>>register(
                (manager, executor) ->
                        CompletableFuture.supplyAsync(
                                () ->
                                        files.listMatchingResources(manager).keySet().stream()
                                                .map(files::fileToId)
                                                .map(id -> id.withPrefix(FOLDER))
                                                .toList(),
                                executor),
                (models, context) -> context.addModels(List.copyOf(models)));
    }

    /** A bag's model, or nothing for any other item. */
    public static Optional<BakedModel> model(ItemStack stack) {
        return Bags.look(stack)
                .map(look -> {
                    ModelManager models = Minecraft.getInstance().getModelManager();
                    BakedModel own = models.getModel(look.withPrefix(FOLDER));
                    return own == null || own == models.getMissingModel()
                            ? models.getModel(PLAIN)
                            : own;
                });
    }
}
