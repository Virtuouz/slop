package io.github.virtuouz.slop.weapons.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.CastingWeapon;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.arrow.Arrows;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Seed;
import io.github.virtuouz.slop.weapons.impl.look.MaterialColors;
import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The model of each weapon, built the first time it is seen and kept. */
public final class WeaponModels {
    // A material a data pack no longer has.
    private static final int UNKNOWN_COLOR = 0x9A8F9E;

    // Parts, materials and sizes make more of them than anyone looks at. The one that wasn't
    // seen for the longest goes first.
    private static final int MOST = 512;
    private static final Map<Key, WeaponModel> MODELS =
            new LinkedHashMap<>(16, 0.75F, true) {
                private static final long serialVersionUID = 1;

                @Override
                protected boolean removeEldestEntry(Map.Entry<Key, WeaponModel> eldest) {
                    return size() > MOST;
                }
            };

    /**
     * @param color the one in the material's data, or null if there is none
     * @param light the color of its magic in the data, or null
     * @param family the folder of its family's pictures, or empty
     */
    private record Stuff(
            Optional<ResourceLocation> material, Integer color, Integer light, String family) {}

    /**
     * @param size how large it is held in the third person, or empty for normal
     * @param first the same in the first person
     */
    private record Key(
            WeaponLook.Request request,
            Stuff blade,
            Stuff handle,
            OptionalDouble length,
            OptionalDouble size,
            float first,
            int draw,
            List<Integer> gems,
            boolean casting,
            boolean bow) {}

    private static final Map<ResourceLocation, MaterialColors> HEAD_COLORS =
            new java.util.HashMap<>();

    private WeaponModels() {}

    private static void arrows() {
        for (Item item : List.of(Arrows.BUNDLE, Arrows.ARROW)) {
            ItemProperties.register(
                    item,
                    Arrows.id("hook"),
                    (stack, level, user, seed) -> {
                        var parts = stack.get(Arrows.PARTS);
                        return parts != null && parts.head().equals(Arrows.id("hook")) ? 1 : 0;
                    });
        }
        ItemProperties.register(
                Arrows.ARROW,
                Arrows.id("bamboo"),
                (stack, level, user, seed) -> {
                    var parts = stack.get(Arrows.PARTS);
                    return parts != null && parts.shaft().equals(Optional.of(Arrows.id("bamboo")))
                            ? 1
                            : 0;
                });
        ItemProperties.register(
                Arrows.QUIVER,
                Arrows.id("form"),
                (stack, level, user, seed) -> {
                    var world = level == null ? Minecraft.getInstance().level : level;
                    return world == null
                            ? 0
                            : Rarity.form(
                                            world.registryAccess(),
                                            WeaponRegistries.RARITIES,
                                            Optional.ofNullable(stack.get(Arrows.RARITY)))
                                    / 10F;
                });
        // Layer zero is the cord or shaft. The three white masks take steps 2, 3 and 4.
        ColorProviderRegistry.ITEM.register(
                (stack, layer) -> {
                    var parts = stack.get(Arrows.PARTS);
                    var client = Minecraft.getInstance();
                    if (parts == null || layer < 1 || layer > 3 || client.level == null) return -1;
                    var palette =
                            HEAD_COLORS.computeIfAbsent(
                                    parts.material(),
                                    id ->
                                            colors(
                                                    new ResourceFiles(client.getResourceManager()),
                                                    stuff(client.level, Optional.of(id))));
                    // Keep the one-pixel return of a dark hook visible on a dark slot.
                    if (layer == 3 && parts.head().equals(Arrows.id("hook")))
                        return 0xFF000000 | palette.hookEdge();
                    return 0xFF000000 | palette.ramp()[layer + 1];
                },
                Arrows.BUNDLE,
                Arrows.ARROW);
    }

    static void register() {
        arrows();
        ColorProviderRegistry.ITEM.register(
                (stack, color) -> 0xFF000000 | color,
                Stream.concat(WeaponItems.all().stream(), Stream.of(LooseBlade.ITEM))
                        .toArray(Item[]::new));
        // Another world may have other materials, other resource packs other pictures.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            MODELS.clear();
            WeaponBoxes.clear();
            HEAD_COLORS.clear();
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return ResourceLocation.fromNamespaceAndPath(
                                        SlopWeapons.MOD_ID, "weapon_looks");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager manager) {
                                MODELS.clear();
                                WeaponBoxes.clear();
                                ResourceFiles.STRIPS.clear();
                                HEAD_COLORS.clear();
                            }
                        });
    }

    /** {@code base} is the item's model file. */
    public static BakedModel of(ItemStack stack, BakedModel base, LivingEntity user) {
        ClientLevel level = Minecraft.getInstance().level;
        WeaponData data = Weapons.data(stack);
        boolean loose = stack.getItem() instanceof LooseBlade;
        // A blade has the picture that it has on the weapon it makes.
        Item item =
                loose && level != null
                        ? LooseBlade.kind(level.registryAccess(), stack)
                                .map(Kinds.Kind::item)
                                .orElse(WeaponItems.SWORD)
                        : stack.getItem();
        WeaponLook.Request request =
                new WeaponLook.Request(
                        BuiltInRegistries.ITEM.getKey(item).getPath(),
                        data.blade(),
                        data.handle(),
                        !loose && level != null && data.gems().contains(Seed.ID)
                                ? java.util.Optional.of(
                                        Seed.ID.withSuffix(
                                                Integer.toString(
                                                        Seed.stage(level.registryAccess(), stack))))
                                : data.named()
                                        .map(id ->
                                                id.equals(Zergit.ID)
                                                        ? BiterView.fill(id, user)
                                                        : id),
                        level == null
                                ? Rarity.PLAINEST
                                : Weapons.form(stack, level.registryAccess()),
                        loose);
        // Without a world there are no materials.
        Stuff blade = stuff(level, data.material());
        Stuff handle = stuff(level, data.material(Part.Slot.HANDLE));
        OptionalDouble size =
                level == null
                        ? OptionalDouble.empty()
                        : Sizes.factor(stack, level.registryAccess());
        float first = level == null ? 1 : Sizes.firstPerson(stack, level.registryAccess());
        int draw = 0;
        if (user != null
                && user.isUsingItem()
                && user.getTicksUsingItem() >= 4
                && user.getUseItem().getItem() == stack.getItem()
                && stack.getItem() instanceof DrawnBow bow) {
            float ticks =
                    user.getTicksUsingItem()
                            + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            draw =
                    1
                            + Math.round(
                                    64
                                            * bow.shape(stack, user.registryAccess()).travel()
                                            * DrawnBow.pull(
                                                    ticks,
                                                    bow.drawTicks(stack, user.registryAccess())));
        }
        List<Integer> gems =
                level != null
                                && (stack.getItem() instanceof DrawnBow
                                        || stack.getItem() instanceof CastingWeapon)
                        ? data.gems().stream()
                                .limit(2)
                                .map(id ->
                                        Gear.gem(level.registryAccess(), id)
                                                .map(gem -> gem.color().getValue())
                                                .orElse(UNKNOWN_COLOR))
                                .toList()
                        : List.of();
        var cached =
                MODELS.computeIfAbsent(
                        new Key(
                                request,
                                blade,
                                handle,
                                level == null || loose
                                        ? OptionalDouble.empty()
                                        : Sizes.length(stack, level.registryAccess(), user),
                                size,
                                first,
                                draw,
                                gems,
                                stack.getItem() instanceof CastingWeapon,
                                stack.getItem() instanceof DrawnBow),
                        key -> build(key, base));
        var curve =
                io.github.virtuouz.slop.core.client.look.HeldCurve.Registry.resolve(stack, user);
        return curve == null ? cached : cached.bent(curve);
    }

    private static Stuff stuff(ClientLevel level, Optional<ResourceLocation> material) {
        Optional<Material> found =
                material.filter(id -> level != null)
                        .flatMap(id ->
                                WeaponRegistries.get(
                                        level.registryAccess(), WeaponRegistries.MATERIALS, id));
        return new Stuff(
                material,
                found.map(known -> known.color().getValue()).orElse(null),
                found.flatMap(Material::light).map(TextColor::getValue).orElse(null),
                found.map(known -> known.family().getPath()).orElse(""));
    }

    private static WeaponModel build(Key key, BakedModel base) {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        WeaponLook.Files files = new ResourceFiles(resources);
        var blade = made(files, key.blade());
        var handle = made(files, key.handle());
        WeaponLook.Result look =
                WeaponLook.compose(files, key.request(), blade, handle, key.draw());
        BowGems.set(look, key.gems(), key.casting());
        var boxes =
                key.casting() || key.bow()
                        ? Optional.<WeaponBoxes>empty()
                        : WeaponGeometry.compose(
                                        files, key.request(), blade.family(), handle.family())
                                .map(whole ->
                                        WeaponBoxes.of(
                                                whole.calibrated(look),
                                                modelColors(
                                                        files, key.request(), key.blade(), blade),
                                                modelColors(
                                                        files,
                                                        key.request(),
                                                        key.handle(),
                                                        handle)));
        var outline = boxes.map(b -> b.whole().outline()).or(look::outline);
        OptionalDouble size = key.size();
        float first = key.first();
        if (key.length().isPresent()) {
            var shape = outline.or(() -> Sizes.measure(look));
            if (shape.isPresent()) {
                outline = shape;
                double scale = key.length().getAsDouble() / shape.get().length();
                var transforms = base.getTransforms();
                size = OptionalDouble.of(scale / transforms.thirdPersonRightHand.scale.x);
                float calibrated = (float) (scale / transforms.firstPersonRightHand.scale.x);
                first =
                        boxes.isPresent()
                                ? usesModelPalette(key.request().item())
                                        ? boxes.get().whole().firstPerson(look, first, calibrated)
                                        : Math.min(first, calibrated)
                                : look.firstPerson(first, calibrated);
            }
        }
        return WeaponModel.of(
                look,
                boxes,
                key.blade().family(),
                key.request().form(),
                outline,
                size,
                first,
                base,
                Minecraft.getInstance()
                        .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                        .apply(
                                ResourceLocation.fromNamespaceAndPath(
                                        SlopWeapons.MOD_ID, "item/weapon_pixel")));
    }

    private static boolean usesModelPalette(String item) {
        return item.equals("great_hammer")
                || io.github.virtuouz.slop.weapons.impl.WeaponEntries.ITEMS.containsKey(item);
    }

    // A five-swatch row overrides only the metal planes of this kind's box texture.
    private static MaterialColors modelColors(
            WeaponLook.Files files, WeaponLook.Request request, Stuff stuff, WeaponLook.Made made) {
        if (!usesModelPalette(request.item())) return made.colors();
        var id =
                stuff.material()
                        .orElse(ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "iron"));
        var file =
                id.withPath(
                        "weapon_models/" + request.item() + "/material/" + id.getPath() + ".png");
        var colors = made.colors();
        return files.image(file)
                .filter(row -> row.width() == 5 && row.argb().length == 5)
                .map(row -> new MaterialColors(row.argb(), colors.fleck(), colors.light()))
                .orElse(colors);
    }

    private static WeaponLook.Made made(WeaponLook.Files files, Stuff stuff) {
        return new WeaponLook.Made(colors(files, stuff), stuff.family());
    }

    /** A resource pack's colors for the material, else ones made from the color in its data. */
    private static MaterialColors colors(WeaponLook.Files files, Stuff stuff) {
        // A weapon without a material looks like iron.
        ResourceLocation id =
                stuff.material()
                        .orElse(ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "iron"));
        int color = stuff.color() == null ? UNKNOWN_COLOR : stuff.color();
        ResourceLocation file = id.withPath("weapon_looks/material/" + id.getPath() + ".json");
        try {
            Optional<JsonObject> look =
                    files.text(file).map(text -> JsonParser.parseString(text).getAsJsonObject());
            if (look.isPresent()) {
                MaterialColors colors =
                        lit(MaterialColors.of(hex(look.get(), "color", color)), stuff);
                if (look.get().has("fleck")) {
                    colors = colors.withFleck(hex(look.get(), "fleck", color));
                }
                return look.get().has("light")
                        ? colors.withLight(hex(look.get(), "light", color))
                        : colors;
            }
        } catch (JsonParseException | IllegalStateException | NumberFormatException e) {
            SlopWeapons.LOGGER.warn("{} is skipped: {}", file, e.getMessage());
        }
        return lit(MaterialColors.of(color), stuff);
    }

    private static MaterialColors lit(MaterialColors colors, Stuff stuff) {
        return stuff.light() == null ? colors : colors.withLight(stuff.light());
    }

    private static int hex(JsonObject json, String name, int otherwise) {
        return json.has(name)
                ? Integer.parseInt(json.get(name).getAsString().substring(1), 16)
                : otherwise;
    }

    private record ResourceFiles(ResourceManager resources) implements WeaponLook.Files {
        // Don't unpack the entire strip again on each frame of a draw.
        private static final Map<ResourceLocation, WeaponLook.Image> STRIPS =
                new java.util.HashMap<>();

        @Override
        public Optional<WeaponLook.Image> image(ResourceLocation file) {
            var strip = STRIPS.get(file);
            if (strip != null) return Optional.of(strip);
            return resources
                    .getResource(file)
                    .flatMap(resource -> {
                        try (InputStream in = resource.open();
                                NativeImage image = NativeImage.read(in)) {
                            int[] pixels = new int[image.getWidth() * image.getHeight()];
                            for (int i = 0; i < pixels.length; i++) {
                                // NativeImage keeps blue where ARGB has red.
                                int abgr =
                                        image.getPixelRGBA(
                                                i % image.getWidth(), i / image.getWidth());
                                pixels[i] =
                                        abgr & 0xFF00FF00 | (abgr & 255) << 16 | abgr >> 16 & 255;
                            }
                            var result = new WeaponLook.Image(image.getWidth(), pixels);
                            if (image.getHeight() > 128) STRIPS.put(file, result);
                            return Optional.of(result);
                        } catch (IOException e) {
                            SlopWeapons.LOGGER.warn("Can't read {}: {}", file, e.getMessage());
                            return Optional.empty();
                        }
                    });
        }

        @Override
        public Optional<String> text(ResourceLocation file) {
            return resources
                    .getResource(file)
                    .flatMap(resource -> {
                        try (Reader reader = resource.openAsReader()) {
                            StringBuilder text = new StringBuilder();
                            char[] buffer = new char[256];
                            for (int n = reader.read(buffer); n >= 0; n = reader.read(buffer)) {
                                text.append(buffer, 0, n);
                            }
                            return Optional.of(text.toString());
                        } catch (IOException e) {
                            SlopWeapons.LOGGER.warn("Can't read {}: {}", file, e.getMessage());
                            return Optional.empty();
                        }
                    });
        }
    }
}
