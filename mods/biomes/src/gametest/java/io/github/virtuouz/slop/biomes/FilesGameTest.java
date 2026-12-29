package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.data.Location;
import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.biomes.life.SpawnTables;
import io.github.virtuouz.slop.biomes.review.BiomeCommands;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.GenerationStep;

/** From files in a data pack to biomes of the game. */
public final class FilesGameTest implements FabricGameTest {
    private static final String WOOD = "slop_biomes_example:grey_wood";
    private static final String MOOR = "slop_biomes_example:grey_moor";
    private static final String TEST = "slop_biomes_test:";

    @GameTest(template = EMPTY_STRUCTURE)
    public void everydayNetherBiomes(GameTestHelper helper) {
        for (String id : List.of("slop_biomes:red_steppe", "slop_biomes:lamplight_grove")) {
            Holder<Biome> land =
                    helper.getLevel()
                            .registryAccess()
                            .registryOrThrow(Registries.BIOME)
                            .getHolder(ResourceLocation.parse(id))
                            .orElseThrow();
            helper.assertTrue(land.is(BiomeTags.IS_NETHER), id);
            for (String ore : List.of("ore_gold_nether", "ore_quartz_nether", "ore_debris_small")) {
                helper.assertTrue(
                        grows(helper, land.value(), "minecraft:" + ore), id + " lacks " + ore);
            }
            var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            var monsters =
                    SpawnTables.current(land.value().getMobSettings(), nether)
                            .getMobs(MobCategory.MONSTER)
                            .unwrap()
                            .stream()
                            .map(entry -> entry.type)
                            .collect(Collectors.toSet());
            boolean steppe = id.endsWith("red_steppe");
            equal(helper, "Ghasts in " + id, monsters.contains(EntityType.GHAST), steppe);
            helper.assertTrue(
                    monsters.contains(steppe ? EntityType.HOGLIN : EntityType.PIGLIN), id);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void openLandsHaveVillages(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var plains =
                TagKey.create(Registries.BIOME, ResourceLocation.parse(TEST + "village_plains"));
        var savanna =
                TagKey.create(Registries.BIOME, ResourceLocation.parse(TEST + "village_savanna"));
        for (String id : List.of("straight_orchard", "greybeard_wood", "barrel_plain")) {
            var land =
                    registry.getHolder(ResourceLocation.parse("slop_biomes:" + id)).orElseThrow();
            helper.assertTrue(land.is(BiomeTags.IS_OVERWORLD), id);
            equal(helper, id + " plains villages", land.is(plains), id.equals("straight_orchard"));
            equal(helper, id + " savanna villages", land.is(savanna), id.equals("barrel_plain"));
            helper.assertTrue(
                    grows(helper, land.value(), "minecraft:ore_diamond"), id + " diamonds");
            helper.assertTrue(
                    mobs(land.value(), MobCategory.MONSTER).containsKey(EntityType.ZOMBIE), id);
            var animals = mobs(land.value(), MobCategory.CREATURE);
            helper.assertTrue(
                    animals.containsKey(
                            switch (id) {
                                case "straight_orchard" -> EntityType.CHICKEN;
                                case "barrel_plain" -> EntityType.ARMADILLO;
                                default -> EntityType.WOLF;
                            }),
                    id + " animals");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everydayOverworldBiomes(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        TagKey<Biome> villages =
                TagKey.create(Registries.BIOME, ResourceLocation.parse(TEST + "village_plains"));
        for (String id :
                List.of(
                        "slop_biomes:rustwood",
                        "slop_biomes:sleepers_heath",
                        "slop_biomes:wingwood")) {
            Holder<Biome> land = registry.getHolder(ResourceLocation.parse(id)).orElseThrow();
            boolean heath = id.equals("slop_biomes:sleepers_heath");
            helper.assertTrue(land.is(BiomeTags.IS_OVERWORLD), id);
            equal(helper, "Plains villages in " + id, land.is(villages), heath);
            Biome biome = land.value();
            helper.assertTrue(
                    grows(helper, biome, "minecraft:ore_diamond"), id + " has no diamonds");
            helper.assertTrue(mobs(biome, MobCategory.MONSTER).containsKey(EntityType.ZOMBIE), id);
            var animals = mobs(biome, MobCategory.CREATURE).keySet();
            helper.assertTrue(
                    animals.containsAll(
                            heath
                                    ? List.of(EntityType.SHEEP, EntityType.HORSE)
                                    : List.of(EntityType.WOLF, EntityType.FOX)),
                    id + " animals " + animals);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lifeAroundThePools(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> thaw =
                registry.getHolder(ResourceLocation.parse("slop_biomes:thawline")).orElseThrow();
        Holder<Biome> fen =
                registry.getHolder(ResourceLocation.parse("slop_biomes:blackwater_fen"))
                        .orElseThrow();
        for (Holder<Biome> land : List.of(thaw, fen)) {
            helper.assertTrue(land.is(BiomeTags.IS_OVERWORLD), "Missing Overworld tag");
            equal(helper, "Taiga villages", land.is(BiomeTags.HAS_VILLAGE_TAIGA), land == thaw);
            helper.assertTrue(grows(helper, land.value(), "minecraft:ore_diamond"), "Missing ores");
            helper.assertTrue(
                    !grows(helper, land.value(), "minecraft:lake_lava_surface"), "Surface lava");
        }
        helper.assertTrue(
                mobs(thaw.value(), MobCategory.CREATURE)
                        .keySet()
                        .containsAll(List.of(EntityType.RABBIT, EntityType.FOX, EntityType.GOAT)),
                "Missing Thawline animals");
        helper.assertTrue(fen.is(BiomeTags.ALLOWS_SURFACE_SLIME_SPAWNS), "No surface slimes");
        helper.assertTrue(fen.is(BiomeTags.SPAWNS_COLD_VARIANT_FROGS), "No cold frogs");
        helper.assertTrue(
                mobs(fen.value(), MobCategory.CREATURE).containsKey(EntityType.FROG), "No frogs");
        helper.assertTrue(
                mobs(fen.value(), MobCategory.MONSTER)
                        .keySet()
                        .containsAll(List.of(EntityType.SLIME, EntityType.BOGGED)),
                "Missing Fen monsters");
        helper.assertTrue(
                grows(helper, fen.value(), "minecraft:patch_sugar_cane_swamp"), "No cane");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void filesBecomeBiomes(GameTestHelper helper) {
        Biome wood = biome(helper, WOOD);
        equal(helper, "sky", wood.getSkyColor(), 0x7D8791);
        equal(helper, "leaves", wood.getFoliageColor(), 0x5A5F4A);
        equal(helper, "temperature", wood.getBaseTemperature(), 0.6F);
        helper.assertTrue(wood.getAmbientParticle().isPresent(), "No particles");
        equal(
                helper,
                "zombies",
                mobs(wood, MobCategory.MONSTER).get(EntityType.ZOMBIE).getWeight().asInt(),
                95);
        helper.assertTrue(grows(helper, wood, "minecraft:dark_forest_vegetation"), "No trees");
        helper.assertTrue(grows(helper, wood, "minecraft:ore_diamond"), "No diamonds");
        long caves = 0;
        for (Object cave : wood.getGenerationSettings().getCarvers(GenerationStep.Carving.AIR)) {
            caves++;
        }
        equal(helper, "caves", caves, 3L);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBiomeChangesSinglePointsOfAPart(GameTestHelper helper) {
        Biome moor = biome(helper, MOOR);
        equal(helper, "its own fog", moor.getFogColor(), 0x6F7468);
        equal(helper, "the part's sky", moor.getSkyColor(), 0x7D8791);
        Map<EntityType<?>, MobSpawnSettings.SpawnerData> monsters = mobs(moor, MobCategory.MONSTER);
        helper.assertTrue(!monsters.containsKey(EntityType.CREEPER), "Creepers were taken out");
        MobSpawnSettings.SpawnerData skeletons = monsters.get(EntityType.SKELETON);
        equal(helper, "its own weight", skeletons.getWeight().asInt(), 200);
        equal(helper, "the part's group", skeletons.minCount, 4);
        helper.assertTrue(!grows(helper, moor, "minecraft:dark_forest_vegetation"), "Trees");
        helper.assertTrue(grows(helper, moor, "minecraft:patch_large_fern"), "No ferns");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mistakesAreNamed(GameTestHelper helper) {
        List<String> found = BiomeCommands.check(helper.getLevel().getServer());
        Set<String> expected =
                new HashSet<>(
                        Set.of(
                                "biome/broken_field.json is left out: unknown field: groud",
                                "biome/broken_part.json is left out: ground: there is no usable"
                                        + " ground file slop_biomes_test:broken_syntax; life:",
                                "ground/broken_syntax.json is left out: not valid JSON",
                                "mood/broken_color.json is left out: sky: not a color",
                                "life/built_on_itself.json is left out: built on itself:"
                                        + " slop_biomes_test:built_on_itself >"
                                        + " slop_biomes_test:built_on_the_other >"
                                        + " slop_biomes_test:built_on_itself",
                                "life/built_on_the_other.json is left out: built on itself",
                                "biome/ordinary.json is left out: there is an ordinary biome",
                                "biome/missing_things.json: ground.top: ",
                                "biome/missing_things.json: growth.features: there is no placed"
                                        + " feature minecraft:no_such_feature",
                                "biome/missing_things.json: growth.caves: there is no carver",
                                "biome/missing_things.json: mood.particles: ",
                                "biome/missing_things.json: mood.sounds.loop: there is no sound"));
        expected.add("biome/missing_things.json: life.mobs: there is no mob minecraft:no_such_mob");
        expected.add(
                "biome/missing_things.json: life.mobs: minecraft:armor_stand never appears by"
                        + " itself");
        expected.add("biome/missing_things.json: life: null takes nothing out");
        String things = "biome/missing_things.json: growth.things: ";
        expected.add("thing/broken_shape.json is left out: trunk: shape: not one of straight,");
        expected.add(things + "there is no usable thing file slop_biomes_test:no_such_thing");
        expected.add(things + "slop_biomes:roots/flare: it is only a part");
        expected.add(things + "slop_biomes_test:missing_block: crown: ");
        expected.add(things + "slop_biomes_test:fern never appears, as the biome doesn't have");
        for (String line :
                List.of(
                        "ground/broken_shares.json is left out: patches: the shares on top add up to"
                                + " 1.40, more than 1",
                        "ground/broken_layers.json is left out: below: minecraft:dirt: not a whole"
                                + " number from 1 to 48: 2.5",
                        "ground/broken_height.json is left out: above: not a height, such as"
                                + " \"120\": high",
                        "ground/broken_patch.json is left out: patches: shape: not one of spots,"
                                + " veins: round",
                        "ground/broken_tiers.json is left out: above: unknown field: above",
                        "biome/odd_ground.json: ground.top: minecraft:poppy can't be ground",
                        "biome/odd_ground.json: ground.below: minecraft:grass_block only lives",
                        "biome/odd_ground.json: ground.shore: minecraft:water can only be a patch",
                        "biome/odd_ground.json: ground.patches: minecraft:lava can only be on top",
                        "biome/odd_ground.json: ground.patches: 20 % of the land hurts",
                        "biome/odd_ground.json: ground.above.90.top: minecraft:oak_slab can't be",
                        "biome/odd_ground.json: ground.rock: most of it can't hold ores",
                        "biome/odd_ground.json: mood.particles: ")) {
            expected.add(line);
        }
        for (String line : expected) {
            helper.assertTrue(
                    found.stream()
                            .anyMatch(
                                    l -> l.startsWith("data/slop_biomes_test/slop_biomes/" + line)),
                    "Not reported: " + line + " in " + found);
        }
        helper.assertTrue(
                biome(helper, TEST + "odd_ground").getAmbientParticle().isEmpty(),
                "Particles whose color has four numbers");
        // And two lines at the end about all of them.
        equal(helper, "lines in " + found, found.size(), expected.size() + 2);
        helper.succeed();
    }

    /** A world preset of the tests names one of them: without a stand-in no world would start. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenBiomeKeepsItsIdButGetsNoLand(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().registryAccess();
        for (String id : List.of("broken_field", "broken_part")) {
            OwnBiome own = OwnBiome.of(biome(helper, TEST + id)).orElseThrow();
            helper.assertTrue(!own.whole(), id + " is no stand-in");
        }
        Set<String> placeable =
                SlopBiomes.placeable(access).stream()
                        .map(own -> own.id().toString())
                        .collect(Collectors.toSet());
        equal(
                helper,
                "biomes for new land",
                placeable,
                Set.of(
                        WOOD,
                        MOOR,
                        "slop_biomes:red_steppe",
                        "slop_biomes:lamplight_grove",
                        "slop_biomes:straight_orchard",
                        "slop_biomes:greybeard_wood",
                        "slop_biomes:barrel_plain",
                        "slop_biomes:rustwood",
                        "slop_biomes:sleepers_heath",
                        "slop_biomes:wingwood",
                        "slop_biomes:thawline",
                        "slop_biomes:blackwater_fen",
                        TEST + "ash",
                        TEST + "giants",
                        TEST + "grey_wood",
                        TEST + "isles",
                        TEST + "mire",
                        TEST + "missing_things",
                        TEST + "odd_ground",
                        TEST + "rust_wood"));
        helper.assertTrue(
                OwnBiome.of(biome(helper, TEST + "ordinary")).isEmpty(),
                "The ordinary biome was replaced");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldPlaceListsDoNotChangeGeneration(GameTestHelper helper) {
        OwnBiome ash = OwnBiome.of(biome(helper, TEST + "ash")).orElseThrow();
        helper.assertTrue(ash.whole(), "The old list broke the biome");
        equal(helper, "places", ash.places(), Places.NONE);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBiomeSaysWhereItIs(GameTestHelper helper) {
        OwnBiome ash = OwnBiome.of(biome(helper, TEST + "ash")).orElseThrow();
        Location.Spot spot = ash.location().dimensions().get("minecraft:the_nether");
        equal(helper, "instead of", spot.insteadOf(), Map.of("#minecraft:is_nether", true));
        equal(helper, "every", spot.every().orElseThrow(), 2500);
        helper.assertTrue(spot.rare() && spot.size() == Location.Size.LARGE, "Not as written");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theyCanBeInTags(GameTestHelper helper) {
        Holder<Biome> wood =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolder(ResourceLocation.parse(WOOD))
                        .orElseThrow();
        helper.assertTrue(wood.is(BiomeTags.IS_OVERWORLD), "The tag is missing");
        helper.succeed();
    }

    /**
     * What the server sends at login, read with nothing but the game's own registries, as a player
     * without the mod reads it.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void playersWithoutTheModGetTheBiomes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Set<KnownPack> packs =
                server.getResourceManager()
                        .listPacks()
                        .flatMap(pack -> pack.knownPackInfo().stream())
                        .collect(Collectors.toSet());
        // Even a player with the same packs has to get them whole, as no pack has them as biomes.
        sent(server, packs).get(Registries.BIOME).stream()
                .filter(entry -> entry.id().getNamespace().startsWith("slop_biomes_example"))
                .forEach(entry ->
                        helper.assertTrue(entry.data().isPresent(), "Not sent: " + entry.id()));

        RegistryAccess.Frozen got =
                RegistryDataLoader.load(
                        sent(server, Set.of()),
                        ResourceProvider.EMPTY,
                        RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                        RegistryDataLoader.SYNCHRONIZED_REGISTRIES);
        Registry<Biome> biomes = got.registryOrThrow(Registries.BIOME);
        Biome wood = biomes.get(ResourceLocation.parse(WOOD));
        helper.assertTrue(wood != null, "The biome is missing");
        equal(helper, "sky", wood.getSkyColor(), 0x7D8791);
        equal(helper, "water", wood.getWaterColor(), 0x4B5A52);
        helper.assertTrue(wood.getAmbientParticle().isPresent(), "No particles");
        equal(helper, "fog", wood.getFogColor(), 0x8F969C);
        equal(helper, "water fog", wood.getWaterFogColor(), 0x1A211D);
        equal(helper, "grass", wood.getGrassColor(0, 0), 0x6B7059);
        equal(helper, "leaves", wood.getFoliageColor(), 0x5A5F4A);
        equal(
                helper,
                "ash",
                wood.getAmbientParticle().orElseThrow().getOptions().getType(),
                ParticleTypes.WHITE_ASH);
        equal(
                helper,
                "loop",
                wood.getAmbientLoop().orElseThrow(),
                SoundEvents.AMBIENT_SOUL_SAND_VALLEY_LOOP);
        equal(
                helper,
                "mood",
                wood.getAmbientMood().orElseThrow().getSoundEvent(),
                SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD);
        equal(
                helper,
                "extra",
                wood.getAmbientAdditions().orElseThrow().getSoundEvent(),
                SoundEvents.AMBIENT_SOUL_SAND_VALLEY_ADDITIONS);
        equal(
                helper,
                "extra chance",
                wood.getAmbientAdditions().orElseThrow().getTickChance(),
                0.001);
        equal(
                helper,
                "music",
                wood.getBackgroundMusic().orElseThrow().getEvent(),
                SoundEvents.MUSIC_BIOME_OLD_GROWTH_TAIGA);
        helper.assertTrue(OwnBiome.of(wood).isEmpty(), "The biome needed more than the game sends");
        // Chunks name biomes by number.
        Registry<Biome> ours = server.registryAccess().registryOrThrow(Registries.BIOME);
        equal(
                helper,
                "order",
                biomes.holders().map(holder -> holder.key()).toList(),
                ours.holders().map(holder -> holder.key()).toList());
        helper.succeed();
    }

    private static Map<
                    ResourceKey<? extends Registry<?>>,
                    List<RegistrySynchronization.PackedRegistryEntry>>
            sent(MinecraftServer server, Set<KnownPack> packs) {
        Map<ResourceKey<? extends Registry<?>>, List<RegistrySynchronization.PackedRegistryEntry>>
                sent = new HashMap<>();
        RegistrySynchronization.packRegistries(
                server.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                server.registryAccess(),
                packs,
                sent::put);
        return sent;
    }

    private static Biome biome(GameTestHelper helper, String id) {
        Biome biome =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .get(ResourceLocation.parse(id));
        helper.assertTrue(biome != null, "There is no biome " + id);
        return biome;
    }

    private static Map<EntityType<?>, MobSpawnSettings.SpawnerData> mobs(
            Biome biome, MobCategory category) {
        return biome.getMobSettings().getMobs(category).unwrap().stream()
                .collect(Collectors.toMap(mob -> mob.type, mob -> mob));
    }

    private static boolean grows(GameTestHelper helper, Biome biome, String feature) {
        return biome.getGenerationSettings()
                .hasFeature(
                        helper.getLevel()
                                .registryAccess()
                                .registryOrThrow(Registries.PLACED_FEATURE)
                                .get(ResourceLocation.parse(feature)));
    }

    private static void equal(GameTestHelper helper, String what, Object is, Object should) {
        helper.assertTrue(should.equals(is), what + ": " + is + ", not " + should);
    }
}
